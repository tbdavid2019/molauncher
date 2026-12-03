// molauncher contributors: added or modified for the reading dashboard, 2026-12-03. SPDX-License-Identifier: Apache-2.0
package com.saranomy.nolauncher

import android.content.ContentResolver
import android.content.ContentUris
import android.provider.CalendarContract
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

data class DeskCalendar(val id: Long, val name: String, val google: Boolean)
data class AgendaEvent(
    val id: Long, val title: String, val location: String,
    val begin: Long, val end: Long, val allDay: Boolean, val calendarId: Long
)
data class AgendaSnapshot(
    val calendars: List<DeskCalendar> = emptyList(),
    val events: List<AgendaEvent> = emptyList(),
    val checkedAt: Long = 0,
    val error: String? = null
)

/** Calendar all-day dates are UTC dates, not midnight instants in the user's zone. */
object AgendaRules {
    fun onDay(event: AgendaEvent, day: LocalDate, zone: ZoneId): Boolean {
        if (event.allDay) {
            val start = Instant.ofEpochMilli(event.begin).atZone(ZoneOffset.UTC).toLocalDate()
            val end = Instant.ofEpochMilli(event.end).atZone(ZoneOffset.UTC).toLocalDate()
            return !day.isBefore(start) && day.isBefore(end)
        }
        val start = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return event.begin < end && (event.end > start || event.begin == event.end && event.begin >= start)
    }

    fun upcoming(events: List<AgendaEvent>, now: Long): List<AgendaEvent> = events
        .filter { it.allDay || it.end > now || it.begin == it.end && it.begin >= now }
        .distinctBy { Triple(it.id, it.begin, it.calendarId) }
        .sortedWith(compareByDescending<AgendaEvent> { it.allDay }.thenBy { it.begin })
}

class AgendaRepository(private val resolver: ContentResolver) {
    fun read(selected: Set<String>?, day: LocalDate, zone: ZoneId): AgendaSnapshot {
        val calendars = mutableListOf<DeskCalendar>()
        resolver.query(
            CalendarContract.Calendars.CONTENT_URI,
            arrayOf("_id", "calendar_displayName", "account_type"),
            "visible=1 AND sync_events=1", null, "calendar_displayName ASC"
        )?.use { cursor ->
            while (cursor.moveToNext()) calendars += DeskCalendar(
                cursor.getLong(0), cursor.getString(1) ?: "行事曆", cursor.getString(2) == "com.google"
            )
        } ?: return AgendaSnapshot(error = "行事曆資料暫時無法讀取，請稍後重試。")
        val ids = calendars.filter { selected?.contains(it.id.toString()) ?: it.google }.map { it.id }
        if (ids.isEmpty()) return AgendaSnapshot(calendars, checkedAt = System.currentTimeMillis())
        // Widen query for UTC all-day dates, then use explicit day-overlap semantics.
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, day.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli())
            ContentUris.appendId(it, day.plusDays(2).atStartOfDay(zone).toInstant().toEpochMilli())
        }.build()
        val events = mutableListOf<AgendaEvent>()
        val filter = "calendar_id IN (${ids.joinToString(",") { "?" }}) AND (eventStatus IS NULL OR eventStatus<>2) AND (selfAttendeeStatus IS NULL OR selfAttendeeStatus<>2)"
        resolver.query(uri,
            arrayOf("event_id", "title", "eventLocation", "begin", "end", "allDay", "calendar_id"),
            filter, ids.map { it.toString() }.toTypedArray(), "begin ASC"
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val e = AgendaEvent(cursor.getLong(0), cursor.getString(1)?.ifBlank { "未命名行程" } ?: "未命名行程",
                    cursor.getString(2) ?: "", cursor.getLong(3), cursor.getLong(4), cursor.getInt(5) != 0, cursor.getLong(6))
                if (AgendaRules.onDay(e, day, zone)) events += e
            }
        } ?: return AgendaSnapshot(calendars, error = "行程暫時無法讀取，請重新整理。")
        return AgendaSnapshot(calendars, events, System.currentTimeMillis())
    }
}
