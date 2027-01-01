package app.guftagu

import kotlin.js.Date

actual fun deviceDay(): Long = Date().let { CalendarDay(it.getFullYear(), it.getMonth() + 1, it.getDate()).epoch }
actual fun deviceMinute(): Int = Date().let { it.getHours() * 60 + it.getMinutes() }
