package org.fossify.calendar.helpers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlarmSchedulePlannerTest {

    @Test
    fun `planBatch schedules all events when count is within limit`() {
        val now = 1_000_000L
        val candidates = listOf(
            ScheduledAlarmEntry(1L, now + 30_000L),
            ScheduledAlarmEntry(2L, now + 10_000L),
            ScheduledAlarmEntry(3L, now + 20_000L),
        )

        val plan = AlarmSchedulePlanner.planBatch(
            candidates = candidates,
            currentlyScheduled = emptyMap(),
            nowMillis = now,
            maxAlarms = 400,
        )

        assertEquals(listOf(2L, 3L, 1L), plan.toSchedule.map { it.eventId })
        assertTrue(plan.toCancelIds.isEmpty())
        assertFalse(plan.hasDeferred)
        assertNull(plan.replenishAtMillis)
    }

    @Test
    fun `planBatch caps alarms below 500 and schedules replenishment for overflow`() {
        val now = 1_000_000L
        // Simulate 600 prayer-time events spaced 4 hours apart
        val fourHoursMillis = 4 * 3600 * 1000L
        val candidates = (1L..600L).map { id ->
            ScheduledAlarmEntry(id, now + (601L - id) * fourHoursMillis)
        }

        val plan = AlarmSchedulePlanner.planBatch(
            candidates = candidates,
            currentlyScheduled = emptyMap(),
            nowMillis = now,
        )

        assertEquals(AlarmSchedulePlanner.MAX_CONCURRENT_EVENT_ALARMS, plan.toSchedule.size)
        assertEquals(AlarmSchedulePlanner.MAX_CONCURRENT_EVENT_ALARMS, plan.scheduledMap.size)
        // Soonest 400 alarms are IDs 600 down to 201
        assertEquals(600L, plan.toSchedule.first().eventId)
        assertEquals(201L, plan.toSchedule.last().eventId)
        assertTrue(plan.hasDeferred)
        val expectedThreshold = plan.toSchedule[AlarmSchedulePlanner.REPLENISH_THRESHOLD_INDEX].triggerAtMillis + 1000L
        assertEquals(expectedThreshold, plan.replenishAtMillis)
    }

    @Test
    fun `planBatch cancels previously scheduled alarms that are no longer in top set`() {
        val now = 1_000_000L
        val currentlyScheduled = mapOf(
            10L to now + 50_000L,
            20L to now + 60_000L,
            99L to now + 70_000L,
        )
        val candidates = listOf(
            ScheduledAlarmEntry(1L, now + 10_000L),
            ScheduledAlarmEntry(2L, now + 20_000L),
            ScheduledAlarmEntry(10L, now + 50_000L),
        )

        val plan = AlarmSchedulePlanner.planBatch(
            candidates = candidates,
            currentlyScheduled = currentlyScheduled,
            nowMillis = now,
            maxAlarms = 2,
            replenishIndex = 1,
        )

        assertEquals(listOf(1L, 2L), plan.toSchedule.map { it.eventId })
        assertEquals(listOf(10L, 20L, 99L), plan.toCancelIds)
        assertTrue(plan.hasDeferred)
    }

    @Test
    fun `planBatch deduplicates event ids keeping earliest trigger and ignores past triggers`() {
        val now = 1_000_000L
        val candidates = listOf(
            ScheduledAlarmEntry(1L, now - 5_000L),
            ScheduledAlarmEntry(1L, now),
            ScheduledAlarmEntry(2L, now + 50_000L),
            ScheduledAlarmEntry(2L, now + 15_000L),
        )

        val plan = AlarmSchedulePlanner.planBatch(
            candidates = candidates,
            currentlyScheduled = emptyMap(),
            nowMillis = now,
        )

        assertEquals(listOf(ScheduledAlarmEntry(2L, now + 15_000L)), plan.toSchedule)
        assertFalse(plan.hasDeferred)
    }

    @Test
    fun `planBatch schedules yearly replenish when events exist beyond 1-year window`() {
        val now = 1_000_000L
        val plan = AlarmSchedulePlanner.planBatch(
            candidates = emptyList(),
            currentlyScheduled = emptyMap(),
            nowMillis = now,
            hasBeyondWindowEvents = true,
        )

        assertTrue(plan.toSchedule.isEmpty())
        assertTrue(plan.hasDeferred)
        assertEquals(now + (YEAR - DAY).toLong() * 1000L, plan.replenishAtMillis)
    }

    @Test
    fun `planSingleUpdate evicts farthest alarm when full and new event is sooner`() {
        val now = 1_000_000L
        val current = mapOf(
            1L to now + 10_000L,
            2L to now + 20_000L,
            3L to now + 30_000L,
        )

        val plan = AlarmSchedulePlanner.planSingleUpdate(
            currentlyScheduled = current,
            currentlyHasDeferred = false,
            eventId = 4L,
            triggerAtMillis = now + 15_000L,
            nowMillis = now,
            maxAlarms = 3,
            replenishIndex = 1,
        )

        assertEquals(ScheduledAlarmEntry(4L, now + 15_000L), plan.scheduleEntry)
        assertEquals(listOf(3L), plan.cancelIds)
        assertEquals(setOf(1L, 4L, 2L), plan.scheduledMap.keys)
        assertTrue(plan.hasDeferred)
        assertEquals(now + 16_000L, plan.replenishAtMillis)
    }

    @Test
    fun `planSingleUpdate defers new event when full and new event is later than all scheduled`() {
        val now = 1_000_000L
        val current = mapOf(
            1L to now + 10_000L,
            2L to now + 20_000L,
            3L to now + 30_000L,
        )

        val plan = AlarmSchedulePlanner.planSingleUpdate(
            currentlyScheduled = current,
            currentlyHasDeferred = false,
            eventId = 4L,
            triggerAtMillis = now + 40_000L,
            nowMillis = now,
            maxAlarms = 3,
            replenishIndex = 1,
        )

        assertNull(plan.scheduleEntry)
        assertTrue(plan.cancelIds.isEmpty())
        assertEquals(current, plan.scheduledMap)
        assertTrue(plan.hasDeferred)
        assertEquals(now + 21_000L, plan.replenishAtMillis)
    }

    @Test
    fun `planSingleUpdate updates existing scheduled event without eviction`() {
        val now = 1_000_000L
        val current = mapOf(
            1L to now + 10_000L,
            2L to now + 20_000L,
            3L to now + 30_000L,
        )

        val plan = AlarmSchedulePlanner.planSingleUpdate(
            currentlyScheduled = current,
            currentlyHasDeferred = true,
            eventId = 2L,
            triggerAtMillis = now + 25_000L,
            nowMillis = now,
            maxAlarms = 3,
            replenishIndex = 1,
        )

        assertEquals(ScheduledAlarmEntry(2L, now + 25_000L), plan.scheduleEntry)
        assertTrue(plan.cancelIds.isEmpty())
        assertEquals(now + 25_000L, plan.scheduledMap[2L])
        assertTrue(plan.hasDeferred)
    }

    @Test
    fun `serialize and parse scheduled alarms round-trip and skip malformed entries`() {
        val original = mapOf(101L to 1_700_000_000_000L, 202L to 1_700_100_000_000L)
        val serialized = AlarmSchedulePlanner.serializeScheduledAlarms(original)
        assertEquals(original, AlarmSchedulePlanner.parseScheduledAlarms(serialized))
        assertEquals(
            mapOf(101L to 5000L),
            AlarmSchedulePlanner.parseScheduledAlarms("101:5000,bad,:123,abc:456,102:")
        )
        assertTrue(AlarmSchedulePlanner.parseScheduledAlarms("").isEmpty())
    }
}
