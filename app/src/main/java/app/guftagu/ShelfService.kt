package app.guftagu

import android.app.*
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager

/**
 * Keeps the listening shelf playing while the phone is locked, with the phone's usual controls for sound on the lock screen.
 * It only looks after a [ShelfRun], which does the playing. It gives way to calls and to other sound, and stops when headphones come out.
 */
class ShelfService : Service() {
    private val app get() = application as GuftaguApp
    private var run: ShelfRun? = null
    private lateinit var session: MediaSession
    private val sound by lazy { getSystemService(AudioManager::class.java) }
    private val main = Handler(Looper.getMainLooper())
    private val rest = Runnable { stopSelf() }
    /** Whether the phone took the sound away for a moment, as for a call, and will give it back. */
    private var waiting = false
    private var mine = false
    /** Keeps a locked phone from falling asleep between the lines its own voice reads. The player of recordings sees to that itself. */
    private val awake by lazy { getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "guftagu:shelf").apply { setReferenceCounted(false) } }
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
        // Speech played softly under something else can't be followed.
        .setWillPauseWhenDucked(true).setOnAudioFocusChangeListener(::focus).build()
    private val unplugged = object : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) { waiting = false; run?.pause() } }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        session = MediaSession(this, "shelf").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() = act(PLAY)
                override fun onPause() = act(PAUSE)
                override fun onStop() = act(PAUSE)
                override fun onSkipToNext() = act(NEXT)
                override fun onSkipToPrevious() = act(BACK)
            })
            isActive = true
        }
        registerReceiver(unplugged, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, id: Int): Int {
        val r = app.shelf
        if (r !== run) { run?.changed = {}; run = r; r?.changed = ::changed }
        // The phone wants a notification within seconds of any start, even one that comes too late to be of use.
        show()
        if (r?.clip == null) stopSelf() else intent?.action?.let(::act) ?: changed()
        return START_NOT_STICKY
    }

    private fun act(what: String) { waiting = false; when (what) { PLAY -> run?.play(); PAUSE -> run?.pause(); NEXT -> run?.next(); BACK -> run?.back() } }

    private fun focus(change: Int) { when (change) {
        AudioManager.AUDIOFOCUS_LOSS -> { mine = false; waiting = false; run?.pause() }
        AudioManager.AUDIOFOCUS_LOSS_TRANSIENT, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> if (run?.on == true) { waiting = true; run?.pause() }
        AudioManager.AUDIOFOCUS_GAIN -> if (waiting) { waiting = false; run?.play() }
    } }

    private fun changed() {
        val r = run ?: return
        if (r.clip == null || r.over) { stopSelf(); return }
        if (r.on && !mine) {
            mine = sound.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            if (!mine) { r.pause(); return }
        }
        // For longer than it should take, in case the end never comes.
        val c = r.clip
        if (r.on && c?.spoken == true) awake.acquire((c.seconds * 3000).toLong() + 60_000L) else if (awake.isHeld) awake.release()
        // Paused and forgotten, it goes away by itself.
        main.removeCallbacks(rest); if (!r.on) main.postDelayed(rest, 10 * 60_000L)
        show()
    }

    private fun show() {
        val r = run; val c = r?.clip; val set = app.store.settings; val t = Tongue(app.words, set.urduOnly, set.appInHi, set.hindiFirst)
        val heading = t.say(r?.name ?: Shelf.NAME)
        val title = c?.let(t::name) ?: heading
        session.setMetadata(MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, title).putString(MediaMetadata.METADATA_KEY_ARTIST, heading)
            .putLong(MediaMetadata.METADATA_KEY_DURATION, ((c?.seconds ?: 0f) * 1000).toLong()).build())
        session.setPlaybackState(PlaybackState.Builder()
            .setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS)
            .setState(if (r?.on == true) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED, ((r?.position ?: 0f) * 1000).toLong(), if (r?.on == true) 1f else 0f).build())
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(CHANNEL, t.say("Your listening shelf"), NotificationManager.IMPORTANCE_LOW))
        fun button(icon: Int, label: String, what: String) = Notification.Action.Builder(Icon.createWithResource(this, icon), t.say(label),
            PendingIntent.getService(this, 0, Intent(this, ShelfService::class.java).setAction(what), PendingIntent.FLAG_IMMUTABLE)).build()
        val n = Notification.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_notify).setColor(0xFF1F3A4D.toInt()).setContentTitle(title).setContentText(heading)
            .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE))
            .setVisibility(Notification.VISIBILITY_PUBLIC).setOnlyAlertOnce(true).setCategory(Notification.CATEGORY_TRANSPORT)
            .addAction(button(android.R.drawable.ic_media_previous, "Go back", BACK))
            .addAction(if (r?.on == true) button(android.R.drawable.ic_media_pause, "Pause", PAUSE) else button(android.R.drawable.ic_media_play, "Carry on", PLAY))
            .addAction(button(android.R.drawable.ic_media_next, "Skip", NEXT))
            .setStyle(Notification.MediaStyle().setMediaSession(session.sessionToken).setShowActionsInCompactView(0, 1, 2)).build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK) else startForeground(ID, n)
    }

    /** The app was swiped away. */
    override fun onTaskRemoved(intent: Intent?) { run?.stop(); stopSelf() }

    override fun onDestroy() {
        run?.changed = {}; run?.pause(); run = null
        main.removeCallbacks(rest); unregisterReceiver(unplugged); if (mine) sound.abandonAudioFocusRequest(focus); if (awake.isHeld) awake.release()
        session.release(); stopForeground(STOP_FOREGROUND_REMOVE); super.onDestroy()
    }

    companion object { const val PLAY = "play"; const val PAUSE = "pause"; const val NEXT = "next"; const val BACK = "back"; const val ID = 90; const val CHANNEL = "SHELF" }
}
