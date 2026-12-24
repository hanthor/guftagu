@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package app.guftagu

import platform.AVFAudio.*
import platform.Foundation.*
import kotlin.test.*

class LockScreenTest {
    private val heard = mutableListOf<Signal>()
    private val outside = PhoneOutside()
    @AfterTest fun close() = outside.close()

    private fun post(name: String?, vararg news: Pair<String?, ULong>) = NSNotificationCenter.defaultCenter.postNotificationName(
        name, null, news.associate<Pair<String?, ULong>, Any?, Any?> { it.first to NSNumber(unsignedLong = it.second) })
    private fun call(type: ULong, options: ULong = 0u) = post(AVAudioSessionInterruptionNotification, AVAudioSessionInterruptionTypeKey to type, AVAudioSessionInterruptionOptionKey to options)
    private fun route(reason: ULong) = post(AVAudioSessionRouteChangeNotification, AVAudioSessionRouteChangeReasonKey to reason)

    @Test fun itSaysWhatThePhoneDoesUntilItIsClosed() {
        outside.open { heard += it }
        call(AVAudioSessionInterruptionTypeBegan)
        call(AVAudioSessionInterruptionTypeEnded)
        call(AVAudioSessionInterruptionTypeEnded, AVAudioSessionInterruptionOptionShouldResume)
        route(AVAudioSessionRouteChangeReasonCategoryChange)
        route(AVAudioSessionRouteChangeReasonOldDeviceUnavailable)
        assertEquals(listOf(Signal.CALL, Signal.CALL_OVER, Signal.CALL_OVER_CARRY_ON, Signal.UNPLUGGED), heard)
        outside.show(Showing("چائے", "शेल्फ़", 60f, 2f, true))
        outside.close(); heard.clear()
        call(AVAudioSessionInterruptionTypeBegan); route(AVAudioSessionRouteChangeReasonOldDeviceUnavailable)
        assertEquals(emptyList<Signal>(), heard)
    }
}
