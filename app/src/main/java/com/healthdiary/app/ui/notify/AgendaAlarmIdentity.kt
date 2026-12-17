package com.healthdiary.app.ui.notify

/** Each date needs its own PendingIntent; extras do not distinguish alarms. */
internal data class AgendaAlarmIdentity(val key: String, val date: String) {
    val stored: String get() = "$date\u0001$key"

    companion object {
        fun parse(stored: String): AgendaAlarmIdentity? {
            val separator = stored.indexOf('\u0001')
            if (separator <= 0 || separator == stored.lastIndex) return null
            return AgendaAlarmIdentity(stored.substring(separator + 1), stored.substring(0, separator))
        }
    }
}
