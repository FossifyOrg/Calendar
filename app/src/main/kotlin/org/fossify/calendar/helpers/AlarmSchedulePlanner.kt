package org.fossify.calendar.helpers

data class ScheduledAlarmEntry(
    val eventId: Long,
    val triggerAtMillis: Long,
)

data class BatchAlarmPlan(
    val toSchedule: List<ScheduledAlarmEntry>,
    val toCancelIds: List<Long>,
    val scheduledMap: Map<Long, Long>,
    val replenishAtMillis: Long?,
    val hasDeferred: Boolean,
)

data class SingleAlarmPlan(
    val scheduleEntry: ScheduledAlarmEntry?,
    val cancelIds: List<Long>,
    val scheduledMap: Map<Long, Long>,
    val replenishAtMillis: Long?,
    val hasDeferred: Boolean,
)

object AlarmSchedulePlanner {
    // Android's AlarmManager enforces a limit of 500 concurrent alarms per UID.
    // Reserve headroom for backup, CalDAV sync, dummy, and replenish alarms.
    const val MAX_CONCURRENT_EVENT_ALARMS = 400
    const val REPLENISH_THRESHOLD_INDEX = 300
    private const val ONE_SECOND_MILLIS = 1000L

    fun planBatch(
        candidates: List<ScheduledAlarmEntry>,
        currentlyScheduled: Map<Long, Long>,
        nowMillis: Long,
        hasBeyondWindowEvents: Boolean = false,
        maxAlarms: Int = MAX_CONCURRENT_EVENT_ALARMS,
        replenishIndex: Int = REPLENISH_THRESHOLD_INDEX,
    ): BatchAlarmPlan {
        if (maxAlarms <= 0) {
            return BatchAlarmPlan(
                toSchedule = emptyList(),
                toCancelIds = currentlyScheduled.keys.sorted(),
                scheduledMap = emptyMap(),
                replenishAtMillis = null,
                hasDeferred = candidates.any { it.triggerAtMillis > nowMillis } || hasBeyondWindowEvents,
            )
        }

        val deduplicated = LinkedHashMap<Long, Long>(candidates.size)
        for (entry in candidates) {
            if (entry.triggerAtMillis <= nowMillis) continue
            val existing = deduplicated[entry.eventId]
            if (existing == null || entry.triggerAtMillis < existing) {
                deduplicated[entry.eventId] = entry.triggerAtMillis
            }
        }

        val sorted = deduplicated.entries
            .map { ScheduledAlarmEntry(it.key, it.value) }
            .sortedWith(compareBy<ScheduledAlarmEntry> { it.triggerAtMillis }.thenBy { it.eventId })

        val toSchedule = sorted.take(maxAlarms)
        val scheduledMap = LinkedHashMap<Long, Long>(toSchedule.size)
        for (entry in toSchedule) {
            scheduledMap[entry.eventId] = entry.triggerAtMillis
        }

        val toCancelIds = currentlyScheduled.keys
            .filter { it !in scheduledMap }
            .sorted()

        val deferred = sorted.drop(maxAlarms)
        val hasDeferred = deferred.isNotEmpty() || hasBeyondWindowEvents
        val replenishAtMillis = when {
            deferred.isNotEmpty() -> {
                val idx = replenishIndex.coerceIn(0, toSchedule.lastIndex)
                val thresholdTrigger = toSchedule[idx].triggerAtMillis + ONE_SECOND_MILLIS
                val firstDeferredTrigger = deferred.first().triggerAtMillis
                maxOf(nowMillis + ONE_SECOND_MILLIS, minOf(thresholdTrigger, firstDeferredTrigger))
            }

            hasBeyondWindowEvents -> {
                nowMillis + (YEAR - DAY).toLong() * ONE_SECOND_MILLIS
            }

            else -> null
        }

        return BatchAlarmPlan(
            toSchedule = toSchedule,
            toCancelIds = toCancelIds,
            scheduledMap = scheduledMap,
            replenishAtMillis = replenishAtMillis,
            hasDeferred = hasDeferred,
        )
    }

    fun planSingleUpdate(
        currentlyScheduled: Map<Long, Long>,
        currentlyHasDeferred: Boolean,
        eventId: Long,
        triggerAtMillis: Long,
        nowMillis: Long,
        maxAlarms: Int = MAX_CONCURRENT_EVENT_ALARMS,
        replenishIndex: Int = REPLENISH_THRESHOLD_INDEX,
    ): SingleAlarmPlan {
        if (maxAlarms <= 0 || triggerAtMillis <= nowMillis) {
            return SingleAlarmPlan(
                scheduleEntry = null,
                cancelIds = emptyList(),
                scheduledMap = currentlyScheduled,
                replenishAtMillis = null,
                hasDeferred = currentlyHasDeferred,
            )
        }

        val updated = LinkedHashMap(currentlyScheduled)
        if (eventId in updated || updated.size < maxAlarms) {
            updated[eventId] = triggerAtMillis
            val replenishAt = if (currentlyHasDeferred) {
                computeReplenishTime(updated, null, nowMillis, replenishIndex)
            } else {
                null
            }
            return SingleAlarmPlan(
                scheduleEntry = ScheduledAlarmEntry(eventId, triggerAtMillis),
                cancelIds = emptyList(),
                scheduledMap = updated,
                replenishAtMillis = replenishAt,
                hasDeferred = currentlyHasDeferred,
            )
        }

        val farthest = updated.entries.maxWithOrNull(
            compareBy<Map.Entry<Long, Long>> { it.value }.thenBy { it.key }
        )!!

        return if (triggerAtMillis < farthest.value) {
            updated.remove(farthest.key)
            updated[eventId] = triggerAtMillis
            val replenishAt = computeReplenishTime(updated, farthest.value, nowMillis, replenishIndex)
            SingleAlarmPlan(
                scheduleEntry = ScheduledAlarmEntry(eventId, triggerAtMillis),
                cancelIds = listOf(farthest.key),
                scheduledMap = updated,
                replenishAtMillis = replenishAt,
                hasDeferred = true,
            )
        } else {
            val replenishAt = computeReplenishTime(updated, triggerAtMillis, nowMillis, replenishIndex)
            SingleAlarmPlan(
                scheduleEntry = null,
                cancelIds = emptyList(),
                scheduledMap = updated,
                replenishAtMillis = replenishAt,
                hasDeferred = true,
            )
        }
    }

    fun computeReplenishTime(
        scheduledMap: Map<Long, Long>,
        deferredTriggerMillis: Long?,
        nowMillis: Long,
        replenishIndex: Int = REPLENISH_THRESHOLD_INDEX,
    ): Long? {
        if (scheduledMap.isEmpty()) {
            return deferredTriggerMillis?.let { maxOf(nowMillis + ONE_SECOND_MILLIS, it) }
        }
        val sortedTimes = scheduledMap.values.sorted()
        val idx = replenishIndex.coerceIn(0, sortedTimes.lastIndex)
        val thresholdTrigger = sortedTimes[idx] + ONE_SECOND_MILLIS
        val earliest = if (deferredTriggerMillis != null) {
            minOf(thresholdTrigger, deferredTriggerMillis)
        } else {
            thresholdTrigger
        }
        return maxOf(nowMillis + ONE_SECOND_MILLIS, earliest)
    }

    fun parseScheduledAlarms(serialized: String): Map<Long, Long> {
        if (serialized.isBlank()) return emptyMap()
        val result = LinkedHashMap<Long, Long>()
        for (entry in serialized.split(',')) {
            val sep = entry.indexOf(':')
            val eventId = if (sep in 1 until entry.lastIndex) entry.substring(0, sep).toLongOrNull() else null
            val triggerAt = if (eventId != null) entry.substring(sep + 1).toLongOrNull() else null
            if (eventId != null && triggerAt != null) {
                result[eventId] = triggerAt
            }
        }
        return result
    }

    fun serializeScheduledAlarms(scheduledMap: Map<Long, Long>): String {
        if (scheduledMap.isEmpty()) return ""
        return scheduledMap.entries.joinToString(",") { "${it.key}:${it.value}" }
    }
}
