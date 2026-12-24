package app.guftagu

/**
 * Why the iPhone app asks for each permission. iOS shows the reason in its own prompt, so it can't come from [tr]:
 * it has to be in the app's Info.plist (English) and in its ur and hi InfoPlist.strings, under these keys.
 */
object Prompts {
    /** Info.plist key to the English reason, which is also the key in urdu.txt. */
    val reasons = mapOf(
        "NSMicrophoneUsageDescription" to "Guftagu listens only when you tap a button, so that you can hear yourself or have your words checked.",
        "NSSpeechRecognitionUsageDescription" to "Your voice is turned into text to check what you said or to write it down. It may be sent to Apple for this.",
    )
}
