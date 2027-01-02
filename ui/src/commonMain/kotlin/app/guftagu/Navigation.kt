package app.guftagu

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalLibrary
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

/**
 * The whole app: the questions at the start, the home tabs and every page opened from them. [make] is called once, with what goes back a page.
 * [asked] is a page to open from outside, as from a tapped notification, until [arrived] is called. [nudges] is the phone's page for reminders;
 * without one, nothing in the app mentions them.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable fun Practice(
    words: Words,
    fonts: Fonts,
    asked: String?,
    arrived: () -> Unit,
    nudges: (@Composable (Env) -> Unit)?,
    dark: Boolean = isSystemInDarkTheme(),
    incomingImport: AudioImport? = null,
    onConsumedImport: () -> Unit = {},
    make: (back: () -> Unit) -> Env,
) {
    // The pages open now, one on top of the other; none is the home tabs.
    var trail by rememberSaveable { mutableStateOf("") }
    val held = rememberSaveableStateHolder()
    val route = trail.substringAfterLast('\n')
    val go = { to: String -> trail = if (trail.isEmpty()) to else "$trail\n$to" }
    val env = remember {
        lateinit var env: Env
        env = make {
            env.speaker.stop(); env.clips.stop()
            // A page starts afresh next time; the one beneath is as it was left.
            held.removeState(trail); trail = trail.substringBeforeLast('\n', "")
        }
        env.reminders = nudges != null && env.course
        env
    }
    val set = env.settings
    val urduScript = set.urduOnly && !set.appInHi
    DisposableEffect(env.peerTransport) {
        env.attachLiveTransport()
        onDispose { env.peerTransport.setLiveListener(null, null) }
    }
    Measured { CompositionLocalProvider(
        LocalSpeaker provides env.speaker,
        LocalClips provides env.clips,
        LocalTongue provides Tongue(words, set.urduOnly, set.appInHi, set.hindiFirst),
        LocalLayoutDirection provides if (urduScript) LayoutDirection.Rtl else LayoutDirection.Ltr,
        LocalAsk provides env::ask,
        LocalFeedbackTarget provides FeedbackNote.targetForRoute(route, env.tab),
        LocalActivity provides if (route.isEmpty() || !env.course) null else Road.at(route)?.id,
    ) { GuftaguTheme(fonts, dark) {
        LaunchedEffect(asked) {
            val to = asked ?: return@LaunchedEffect
            env.asked.clear()
            env.speaker.stop(); env.clips.stop(); env.phone.sayFirst?.let { env.listener.cancel(); it.drop() }
            held.removeState(trail)
            if (to == "progress" || to == "profile") { env.tab = 3; trail = "" } else trail = to
            arrived()
        }
        LaunchedEffect(incomingImport) {
            val imp = incomingImport ?: return@LaunchedEffect
            env.pendingImport = imp
            env.asked.clear()
            env.speaker.stop(); env.clips.stop()
            held.removeState(trail)
            trail = "studio:import"
            onConsumedImport()
        }
        env.asked.lastOrNull()?.let { WordPage(env, it) { env.asked.clear(); env.tab = 2; env.part = MINE; held.removeState(trail); trail = "" } }
        if (!set.welcomed && env.course && route != "nurturer" && !route.startsWith("pair") && !route.startsWith("studio") && !route.startsWith("paired")) {
            Welcome(env, onNurturer = { env.store.update { it.copy(welcomed = true) }; go("nurturer") }) { env.store.update { it.copy(welcomed = true) } }
        }
        else if (route.isEmpty()) held.SaveableStateProvider("") { Home(env, go) }
        else {
            BackHandler { env.back() }
            val arg = route.substringAfter(':', "")
            // What has been opened and not finished is marked as started in the lists.
            LaunchedEffect(route) { if (route.substringBefore(':') in BEGINNABLE) env.store.begin(route) }
            held.SaveableStateProvider(trail) {
                when (route.substringBefore(':')) {
                    "review" -> ReviewScreen(env)
                    "day" -> DayScreen(env, go)
                    "about" -> if (env.course) Welcome(env, first = false, done = env.back) else LevelScreen(env)
                    "nudges" -> nudges?.invoke(env)
                    "talk" -> DialogueScreen(env, env.content.dialogues.first { it.id == arg })
                    "story" -> StoryScreen(env, env.content.allStories.first { it.id == arg }, go)
                    "book" -> BookScreen(env, env.content.books.first { it.id == arg }, go)
                    "watching" -> WatchingScreen(env, go)
                    "watch" -> WatchScreen(env, env.content.watch.first { it.video == arg })
                    "clip" -> env.clip(arg)?.let { ClipScreen(env, it, go) } ?: Page("Real voices", env) { Quiet("One moment…") }
                    "show" -> ShowScreen(env, env.content.shows.first { it.id == arg })
                    "videos" -> VideosScreen(env, go)
                    "video" -> VideoScreen(env, arg.substringBefore('@'), arg.substringAfter('@').toInt())
                    "scene" -> SceneScreen(env, arg)
                    "word" -> WordScreen(env, arg)
                    "phrases" -> env.content.course.first { it.id == arg }.let { u -> DeckScreen(env, Deck(u.id, u.title, "", u.goal, u.phrases.map { env.content.phrases.getValue(it) })) }
                    "library", "all" -> LibraryScreen(env, arg, go)
                    "look" -> FindScreen(env, go)
                    "places" -> PlacesScreen(env)
                    "deva", "script" -> LessonScreen(env, Script.entries.first { it.id == route.substringBefore(':') }, arg.toInt())
                    "letters" -> LettersScreen(env, Script.valueOf(arg))
                    "lines" -> LinesScreen(env, Script.valueOf(arg))
                    "topic" -> TopicScreen(env, arg.toInt(), go)
                    "subject" -> SubjectScreen(env, env.content.subjects.first { it.id == arg }, go)
                    "tell" -> TellScreen(env, env.store.told[arg.toIntOrNull()], go)
                    "told" -> ToldScreen(env, arg.toInt(), go)
                    Sentences.PAGE -> arg.toIntOrNull()?.let { SentencesScreen(env, it, go) } ?: SentencesListScreen(env, go)
                    "shelf" -> ShelfScreen(env)
                    "flow" -> FlowScreen(env, go)
                    "track" -> TrackScreen(env)
                    "stories3" -> LifeScreen(env, go)
                    "life" -> Life.STORIES.first { it.id == arg }.let { p -> TellScreen(env, remember { Life.last(env.store.told.values, p) }, go, p) }
                    TOGETHER -> TogetherScreen(env, open = go)
                    LookBack.PAGE -> LookBackScreen(env, arg == LookBack.TWO, go)
                    LookBack.MINUTES -> MinutesScreen(env, go)
                    Sessions.PAGE -> if (arg == "all") SessionListScreen(env, go) else SessionScreen(env, null, go)
                    Sessions.ONE -> arg.substringBefore(':').toIntOrNull()?.takeIf { it in 1..Sessions.COUNT }.let { n -> val part = arg.substringAfter(':', "")
                        if (n == null || part.isEmpty()) SessionScreen(env, n, go) else if (part == CHOOSE) SessionChoiceScreen(env, n) else SessionPartScreen(env, n, part, go) }
                    "asking" -> AskingScreen(env, go)
                    "ask" -> AskScreen(env, arg.substringBefore(':'), arg.substringAfter(':', "").toIntOrNull() ?: 0, go)
                    "lifetalk" -> LifeTalkScreen(env, arg.toIntOrNull() ?: 0, go)
                    AskMore.PAGE -> AskMoreScreen(env, go)
                    AskMore.ONE -> AskLineScreen(env, arg, go)
                    Discussions.PAGE -> DiscussScreen(env, arg, go)
                    Discussions.ONE -> DiscussedScreen(env, arg, go)
                    "keep" -> if (arg.isEmpty()) KeepScreen(env, go) else PhrasesScreen(env, arg)
                    "listen" -> ListeningScreen(env, arg)
                    "acts" -> ActsScreen(env, go)
                    "act" -> PhrasesScreen(env, arg, act = true)
                    "forms" -> FormsScreen(env, go)
                    "form" -> FormScreen(env, arg, go)
                    "sayings" -> SayingsScreen(env)
                    "chai" -> if (arg.isEmpty()) MakeScreen(env, env.content.make("chai"), go) else MakePart(env, env.content.make("chai"), arg)
                    "make" -> {
                        val id = arg.substringBefore(':')
                        val part = arg.substringAfter(':', "")
                        val m = env.content.make(id)
                        if (part.isEmpty()) MakeScreen(env, m, go) else MakePart(env, m, part)
                    }
                    "strips" -> StripsListScreen(env, go)
                    "strip" -> env.content.strips.find { it.id == arg }?.let { StripScreen(env, it) } ?: StripsListScreen(env, go)
                    "phonemes" -> if (arg.isEmpty()) PhonemesListScreen(env, go) else env.content.phonemes.find { it.id == arg }?.let { PhonemesScreen(env, it) } ?: PhonemesListScreen(env, go)
                    PointPack.KIND -> env.content.pointing.find { it.id == arg }?.let { PointScreen(env, it) } ?: PointListScreen(env, go)
                    Routine.KIND -> env.content.routines.find { it.id == arg }?.let { CommandScreen(env, it) } ?: CommandListScreen(env, go)
                    Board.KIND -> env.content.boards.find { it.id == arg }?.let { PlacesScreen(env, it) } ?: PlacesListScreen(env, go)
                    TownMap.KIND -> env.content.maps.find { it.id == arg }?.let { WayScreen(env, it) } ?: WayListScreen(env, go)
                    YesNo.KEY -> YesNoScreen(env, go)
                    When.KIND -> if (arg == When.TODAY) TodayScreen(env) else When.find(arg)?.let { WhenScreen(env, it) } ?: WhenListScreen(env, go)
                    Unseen.KIND, Unseen.FIRST -> Unseen.find(arg)?.let { UnseenScreen(env, it, go) } ?: UnseenListScreen(env, go)
                    Plots.PAGE -> PlotsScreen(env, go)
                    // Today asks for one part, and its number comes after the story.
                    Plots.KIND -> arg.substringBefore(':').let { id -> env.content.allStories.find { it.id == id }?.let { st -> Plots.find(id)?.let { if (Plots.on(set)) PlotScreen(env, st, it, go) else StoryScreen(env, st, go) } } } ?: PlotsScreen(env, go)
                    Questions.KEY -> QuestionsScreen(env, go)
                    Questions.GAME -> AskGameScreen(env)
                    Snags.KEY -> SnagsScreen(env, go)
                    Refresh.KEY -> RefreshScreen(env, arg == Refresh.TWO, go)
                    PointPack.BOOK -> PictureBookScreen(env, go)
                    Sayable.PAGE -> SayScreen(env, go)
                    "si" -> if (arg.isEmpty()) StructuredInputListScreen(env, go) else env.content.structuredInput.find { it.id == arg }?.let { StructuredInputScreen(env, it) } ?: StructuredInputListScreen(env, go)
                    "round" -> RoundScreen(env, arg, go)
                    "rounds" -> RoundsScreen(env, go)
                    "tellings" -> TellingsScreen(env, go)
                    "routines" -> Page("Routines", env) { MakeEntry(env, go) }
                    "things" -> ThingsScreen(env, go)
                    "tell-prompt" -> Telling.PROMPTS.first { it.id == arg }.let { p -> TellScreen(env, null, go, p) }
                    "phase" -> arg.toIntOrNull()?.let { PathScreen(env, Phase.of(it), go) } ?: PhaseScreen(env, go)
                    "placement" -> PlacementScreen(env)
                    Comeback.PAGE -> ComebackScreen(env, go)
                    "check" -> LevelCheckScreen(env, arg.toInt())
                    RECORDINGS -> RecordingsScreen(env, go)
                    "nurturer" -> NurturerScreen(env, go)
                    "pair" -> PairScreen(env, arg.ifEmpty { "learner" }, go)
                    "partner" -> BarrierScreen(env, arg)
                    "silents" -> SilentVideosListScreen(env, go)
                    "silent" -> env.content.silentVideos.find { it.id == arg }?.let { SilentVideoScreen(env, it) } ?: SilentVideosListScreen(env, go)
                    "paired" -> PairedTogetherScreen(env, arg.ifEmpty { "learner" }, go)
                    "studio" -> StoryStudioScreen(env, arg.ifEmpty { "record" }, go)
                    NewWords.PAGE -> NewWordsScreen(env, arg)
                    Retellings.PAGE -> RetoldScreen(env, arg, go)
                    Retellings.TELL -> Retellings.prompt(arg).let { p -> TellScreen(env, remember { Retellings.last(env.store.told.values, arg) }, go, p) }
                    GuideStories.PAGE -> if (arg.isEmpty()) GuideStoriesScreen(env, go) else GuideStoryScreen(env, arg, go)
                    GuideStories.TELL -> TellScreen(env, remember { GuideStories.last(env.store.told.values, arg) }, go, GuideStories.prompt(arg))
                    ToFriend.PAGE -> arg.split(':').let { a -> if (arg.isEmpty()) ToFriendScreen(env, go) else if (a.size == 1) BothScreen(env, a[0], go) else ToFriendRecord(env, a[0], a[1] == ToFriend.AWAY) }
                    TenSteps.PAGE -> if (arg.isEmpty()) TenStepsScreen(env, go) else key(arg) { TenStepScreen(env, arg, go) }
                    TenSteps.SPEAK -> TenSteps.asked(arg)?.let { p -> TellScreen(env, null, go, p) } ?: TenStepsScreen(env, go)
                    TenSteps.REPLY -> TenStepsReply(env, arg)
                    "sketch" -> SketchScreen(env, arg, go)
                    "roles" -> RolePlaysScreen(env, go)
                    Bingo.KEY -> BingoScreen(env)
                    Acting.KEY -> ActingScreen(env, go)
                    Market.KEY -> MarketScreen(env, arg, go)
                    RolePlay.KIND -> env.content.rolePlays.find { it.id == arg }?.let { RolePlayScreen(env, it) } ?: RolePlaysScreen(env, go)
                    Swaps.PAGE -> SwapsScreen(env, go)
                    Swaps.ONE -> arg.split(':').let { a -> Weeks.play(a[0], env.store, env.content)?.let { r -> if (a.size == 3) SwapStepScreen(env, r, a[1].toInt(), EventStep.entries[a[2].toInt()], go) else SwapScreen(env, r, go) } } ?: SwapsScreen(env, go)
                    Films.PAGE -> arg.split(':').let { a -> Films.find(a[0])?.let { f -> a.getOrNull(1)?.toIntOrNull().let { n -> if (n == null) FilmScreen(env, f, go) else if (n in f.scenes.indices) FilmSceneScreen(env, f, n, go) else FilmWholeScreen(env, f, go) } } } ?: FilmsScreen(env, go)
                    Reads.PAGE -> Reads.find(arg)?.let { key(arg) { ReadScreen(env, it, go) } } ?: ReadsScreen(env, go)
                    "interviews" -> InterviewsListScreen(env, go)
                    "interview" -> env.content.interviews.find { it.id == arg }?.let { if (it.stepped) EventScreen(env, it, go) else InterviewScreen(env, it, go) } ?: InterviewsListScreen(env, go)
                    Events.PAGE -> EventsScreen(env, go)
                    Shared.PAGE -> RememberScreen(env, go)
                    Shared.ALBUM -> Lists.guide(arg, env.store, env.content)?.takeIf(Shared::day)?.let { PhotosScreen(env, it) } ?: RememberScreen(env, go)
                    Shared.HEAR -> Lists.guide(arg, env.store, env.content)?.takeIf(Shared::day)?.let { RememberedScreen(env, it, go) } ?: RememberScreen(env, go)
                    Noticing.PAGE -> arg.toIntOrNull()?.let(env.sights::of)?.let { SightScreen(env, it.id, go) } ?: NoticingScreen(env, go)
                    Noticing.ASK -> arg.toIntOrNull()?.let(env.sights::of)?.let { SightAskScreen(env, it.id) } ?: NoticingScreen(env, go)
                    Familiar.PAGE -> FamiliarScreen(env, go)
                    Tales.STRETCH_PAGE -> StretchScreen(env, go)
                    Ways.PAGE -> WaysScreen(env, go)
                    Ways.ONE -> Ways.find(arg)?.let { WayScreen(env, it, go) } ?: WaysScreen(env, go)
                    Ways.SETTING -> SettingScreen(env, Ways.setting(arg) ?: TalkSetting.SHOP, go)
                    Tales.PAGE -> TaleKind.entries.find { it.wire == arg }?.let { TaleKindScreen(env, it, go) } ?: TalesScreen(env, go)
                    Tales.ONE -> if (arg.endsWith(":${Tales.SELF}")) env.store.tales[arg.substringBefore(':')]?.let { Tales.prompt(it, env.content) }?.let { TellScreen(env, null, go, it) } ?: TalesScreen(env, go) else TaleScreen(env, arg.substringBefore(':'), TaleStep.entries.getOrNull(arg.substringAfter(':', "").toIntOrNull() ?: -1), go)
                    PassOn.PAGE -> if (arg.isEmpty()) PassOnScreen(env, go) else PassOneScreen(env, arg, go)
                    SmallTalk.PAGE -> SmallNotesScreen(env)
                    Meeting.PAGE -> MeetingScreen(env, go)
                    Alone.PAGE -> AloneScreen(env, go)
                    "part" -> PartScreen(env, arg, go, env.back)
                    Meeting.ONE -> MetScreen(env, arg.toIntOrNull() ?: 0)
                    Week.PAGE -> WeekPart.entries.find { it.wire == arg }?.let { WeekPartScreen(env, it, go) } ?: WeekScreen(env, go)
                    Week.ROOM -> RoomScreen(env, go)
                    Week.ONE -> env.week.changes.find { it.id == arg.toIntOrNull() }?.let { WeekChangeScreen(env, it) } ?: WeekScreen(env, go)
                    Writing.PAGE -> if (arg.isEmpty()) WritingScreen(env, go) else WriteScreen(env, arg.toIntOrNull()?.takeIf { env.journal.of(it) != null }, go)
                    Writing.ONE -> arg.substringBefore(':').toIntOrNull()?.takeIf { env.journal.of(it) != null }?.let { if (arg.endsWith(":${Writing.READ}")) ReadPennedScreen(env, it) else PennedScreen(env, it, go) } ?: WritingScreen(env, go)
                    Groups.PAGE -> Groups.kind(arg)?.let { FindGroupScreen(env, it, go) } ?: GroupsScreen(env, go)
                    Groups.ONE -> env.groups.all.find { it.id == arg.toIntOrNull() }?.let { GroupScreen(env, it.id, go) } ?: GroupsScreen(env, go)
                    LifeLists.PAGE -> LifeListsScreen(env, arg, go)
                    LifeLists.ONE -> arg.toLongOrNull()?.takeIf { it in env.store.lifeLists }?.let { LifeListScreen(env, it, go) } ?: LifeListsScreen(env, "", go)
                    Newer.PAGE -> if (arg == Newer.ASK) AskSpeakerScreen(env, go) else arg.toIntOrNull()?.takeIf { it in Newer.LEVELS }?.let { NewerLevelScreen(env, it, go) } ?: NewerScreen(env, go)
                    Lists.PAGE -> ListKind.entries.find { it.wire == arg }?.let { ListScreen(env, it, go) } ?: ListsScreen(env, go)
                    Behind.PAGE -> if (arg.isEmpty()) BehindScreen(env, go) else key(arg) { BehindTalkScreen(env, arg, go) }
                    Behind.ASK -> arg.toIntOrNull()?.let { key(it) { AskFriendScreen(env, it) } } ?: AskFriendsScreen(env, go)
                    News.PAGE -> env.store.news[arg]?.let { key(arg) { NewsStoryScreen(env, it, go) } } ?: NewsScreen(env, go)
                    Events.STEP -> Lists.guide(arg.substringBefore(':'), env.store, env.content)?.let { g -> arg.substringAfter(':', "").toIntOrNull()?.let { EventStepScreen(env, g, EventStep.entries[it], go) } ?: EventScreen(env, g, go) } ?: ListsScreen(env, go)
                    Ratings.PAGE -> RateScreen(env)
                    "sprints" -> SprintScreen(env, go)
                    Weeks.PAGE -> if (arg in env.store.weeks) WeeksPlanScreen(env, arg, go) else WeeksScreen(env, go)
                    Weeks.TELL -> Weeks.asked(Weeks.round(arg), env.store, env.content)?.let { TellScreen(env, remember { Weeks.last(env.store, arg) }, go, it) } ?: WeeksScreen(env, go)
                    Growing.PAGE -> GrowingScreen(env, go)
                    "deck" -> DeckScreen(env, env.content.decks.first { it.id == arg })
                }
            }
        }
        // Over whatever asked, which stays as it was. Going back means they won't go on, so nothing is asked.
        env.phone.sayFirst?.let { a -> a.why?.let { why -> WhyScreen(why, a::go) { env.listener.cancel(); a.drop() } } }
    } } }
}

private val BEGINNABLE = setOf("talk", "story", "book", "strip", "show", "watch", "silent")

@Composable fun Home(env: Env, open: (String) -> Unit) {
    Scaffold(bottomBar = {
        NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
            listOf("Today" to Icons.Filled.WbSunny, "Library" to Icons.Filled.LocalLibrary, "Practise" to Icons.Filled.RecordVoiceOver, "You" to Icons.Filled.Person).forEachIndexed { i, (label, icon) ->
                NavigationBarItem(env.tab == i, { env.tab = i; env.part = null }, { Icon(icon, null) }, label = { Text(tr(label)) })
            }
        }
    }) { pad ->
        val m = Modifier.padding(pad).consumeWindowInsets(pad)
        val tabState = rememberSaveableStateHolder()
        tabState.SaveableStateProvider(env.tab) {
            when (env.tab) { 0 -> Today(env, m, open); 1 -> Library(env, m, open); 2 -> Practise(env, m, open); else -> ProgressTab(env, m, open) }
        }
    }
}
