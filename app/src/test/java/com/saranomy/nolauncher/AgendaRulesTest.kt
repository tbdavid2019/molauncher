// molauncher contributors: added or modified for the reading dashboard, 2026-12-03. SPDX-License-Identifier: Apache-2.0
package com.saranomy.nolauncher

import org.junit.Assert.*
import org.junit.Test
import java.time.*

class AgendaRulesTest {
    private val taipei = ZoneId.of("Asia/Taipei")
    private val day = LocalDate.of(2026, 12, 3)
    private fun event(start: String, end: String, allDay: Boolean = false) = AgendaEvent(
        1, "test", "", Instant.parse(start).toEpochMilli(), Instant.parse(end).toEpochMilli(), allDay, 1)

    @Test fun allDayUsesDateAndExclusiveEndAcrossZones() {
        val e = event("2026-12-03T00:00:00Z", "2026-12-04T00:00:00Z", true)
        for (zone in listOf(taipei, ZoneId.of("America/Los_Angeles"))) {
            assertTrue(AgendaRules.onDay(e, day, zone))
            assertFalse(AgendaRules.onDay(e, day.minusDays(1), zone))
            assertFalse(AgendaRules.onDay(e, day.plusDays(1), zone))
        }
    }
    @Test fun overnightEventIncludedButEventEndingAtMidnightExcluded() {
        assertTrue(AgendaRules.onDay(event("2026-12-02T15:00:00Z", "2026-12-02T17:00:00Z"), day, taipei))
        assertFalse(AgendaRules.onDay(event("2026-12-02T15:00:00Z", "2026-12-02T16:00:00Z"), day, taipei))
        assertFalse(AgendaRules.onDay(event("2026-12-03T16:00:00Z", "2026-12-03T17:00:00Z"), day, taipei))
    }
    @Test fun dstDayUsesActualNextMidnight() {
        val zone = ZoneId.of("America/New_York")
        val dst = LocalDate.of(2026, 3, 8)
        assertFalse(AgendaRules.onDay(event("2026-03-09T04:15:00Z", "2026-03-09T05:00:00Z"), dst, zone))
    }
    @Test fun upcomingRetainsOngoingAndAllDayAndDeduplicatesInstances() {
        val past = event("2026-12-03T00:00:00Z", "2026-12-03T01:00:00Z")
        val ongoing = event("2026-12-03T01:00:00Z", "2026-12-03T03:00:00Z").copy(id=2)
        val allDay = event("2026-12-03T00:00:00Z", "2026-12-04T00:00:00Z", true).copy(id=3)
        assertEquals(listOf(allDay, ongoing), AgendaRules.upcoming(listOf(past, ongoing, ongoing, allDay), Instant.parse("2026-12-03T02:00:00Z").toEpochMilli()))
    }
}
