package dev.retza.mak.domain

import java.time.LocalDateTime

enum class OccurrencePhase { PAST, CURRENT, UPCOMING }

/** The phase of an occurrence by its effective date and times. The start is inclusive and the end exclusive. */
fun PlannedOccurrence.phaseAt(moment: LocalDateTime): OccurrencePhase = when {
    !moment.isBefore(date.atTime(endTime)) -> OccurrencePhase.PAST
    moment.isBefore(date.atTime(startTime)) -> OccurrencePhase.UPCOMING
    else -> OccurrencePhase.CURRENT
}

/** True while a non-cancelled occurrence on its effective date is in progress. */
fun PlannedOccurrence.isOccurrenceCurrent(moment: LocalDateTime): Boolean =
    status != OccurrenceStatus.CANCELLED && phaseAt(moment) == OccurrencePhase.CURRENT

/**
 * Returns the next moment after [now] when a view that follows the plan has to change: the start or end of
 * a non-cancelled class of today, the switch to tomorrow, or midnight. The widget refreshes there so its
 * "Teraz" row follows the classes (decision of 2026-11-12, I-112).
 */
fun nextPlanRefresh(
    now: LocalDateTime,
    todayOccurrences: List<PlannedOccurrence>,
    showTomorrowInEvening: Boolean
): LocalDateTime {
    val today = now.toLocalDate()
    val classChanges = todayOccurrences
        .filter { it.status != OccurrenceStatus.CANCELLED }
        .flatMap { listOf(it.startTime, it.endTime) }
    val switchTime = if (showTomorrowInEvening) tomorrowSwitchTime(todayOccurrences) else null
    return (classChanges + listOfNotNull(switchTime))
        .map { today.atTime(it) }
        .filter { it.isAfter(now) }
        .minOrNull()
        ?: today.plusDays(1).atStartOfDay()
}
