package app.guftagu

/**
 * What only the iPhone app says. First, why it asks for each permission. iOS shows the reason in its own prompt, so it can't come from [tr]:
 * it has to be in the app's Info.plist (English) and in its ur and hi InfoPlist.strings, under these keys.
 */
object Prompts {
    /** Info.plist key to the English reason, which is also the key in urdu.txt. */
    val reasons = mapOf(
        "NSMicrophoneUsageDescription" to "Guftagu listens only when you tap a button, so that you can hear yourself or have your words checked.",
        "NSSpeechRecognitionUsageDescription" to "Your voice is turned into text to check what you said or to write it down. It may be sent to Apple for this.",
    )
    /** How to get a voice. The page is called Spoken Content or Read & Speak, depending on the version of iOS, so it isn't named. */
    const val VOICE = "Listening needs a Hindi or Urdu voice. To add a Hindi one, go to the phone's Settings, then Accessibility, then the page for having text read aloud, then Voices. Then come back. Until then, cards show text."
    /** The same, for a language read by a Bengali voice. */
    const val VOICE_BENGALI = "Listening needs a Bengali voice. To add one, go to the phone's Settings, then Accessibility, then the page for having text read aloud, then Voices. Then come back. Until then, cards show text."
    /** On the button beside it. An app may only open its own page in the phone's settings. */
    const val SETTINGS = "Open phone settings"
}
