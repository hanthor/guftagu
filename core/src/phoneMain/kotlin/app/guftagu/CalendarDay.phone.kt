package app.guftagu

import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalTime::class) actual fun deviceDay(): Long = Clock.System.todayIn(TimeZone.currentSystemDefault()).toEpochDays()
@OptIn(ExperimentalTime::class) actual fun deviceMinute(): Int = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).let { it.hour * 60 + it.minute }
