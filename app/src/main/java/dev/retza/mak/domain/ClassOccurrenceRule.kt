package dev.retza.mak.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit.DAYS

internal fun classPeriodIncludes(date: LocalDate, startsOn: LocalDate?, endsBefore: LocalDate?): Boolean =
    (startsOn == null || date >= startsOn) && (endsBefore == null || date < endsBefore)

/**
 * Whether the plan of this class has a term on [date], before any occurrence change is applied.
 * This is the single rule used by [ScheduleResolver] and by [hiddenByClassEdit].
 */
fun ClassItem.hasBaseOccurrenceOn(
    date: LocalDate,
    calendar: AcademicCalendar,
    overrides: Collection<WeekOverride> = emptyList(),
    weekCalculator: WeekCalculator = WeekCalculator()
): Boolean {
    if (!classPeriodIncludes(date, startsOn, endsBefore)) return false
    if (recurrence == Recurrence.ONCE) {
        return this.date == date && date in calendar
    }
    if (dayOfWeek != date.dayOfWeek) return false
    val week = weekCalculator.calculate(calendar, date, overrides) ?: return false
    return when (recurrence) {
        Recurrence.EVERY_WEEK -> true
        Recurrence.A_WEEK -> week.weekType == WeekType.A
        Recurrence.B_WEEK -> week.weekType == WeekType.B
        Recurrence.ONCE -> false
    }
}

internal fun ClassItem.hasBaseOccurrenceInPeriod(
    calendar: AcademicCalendar,
    overrides: Collection<WeekOverride>
): Boolean {
    if (recurrence == Recurrence.ONCE) return date?.let { hasBaseOccurrenceOn(it, calendar, overrides) } == true
    val first = maxOf(startsOn ?: calendar.startDate, calendar.startDate)
    val last = minOf(endsBefore?.minusDays(1) ?: calendar.endDate, calendar.endDate)
    val daysToMatch = (dayOfWeek.value - first.dayOfWeek.value + 7) % 7
    if (DAYS.between(first, last) < daysToMatch) return false
    val calculator = WeekCalculator()
    var candidate = first.plusDays(daysToMatch.toLong())
    while (true) {
        if (hasBaseOccurrenceOn(candidate, calendar, overrides, calculator)) return true
        if (DAYS.between(candidate, last) < 7) return false
        candidate = candidate.plusWeeks(1)
    }
}

data class ClassEditImpact(
    val changeCount: Int,
    val noteCount: Int
) {
    val isEmpty: Boolean get() = changeCount == 0 && noteCount == 0
}

/**
 * Counts occurrence changes and occurrence notes of [before] that are visible now and would
 * stop being visible after saving [after]. The data itself is kept; it returns when the
 * previous term is restored.
 */
fun hiddenByClassEdit(
    before: ClassItem,
    after: ClassItem,
    beforeCalendar: AcademicCalendar?,
    afterCalendar: AcademicCalendar?,
    overrides: Collection<WeekOverride>,
    changes: Collection<OccurrenceChange>,
    notes: Collection<OccurrenceNote>,
    weekCalculator: WeekCalculator = WeekCalculator(),
    fromDate: LocalDate? = null
): ClassEditImpact {
    fun ClassItem.hasTerm(date: LocalDate, calendar: AcademicCalendar?): Boolean =
        calendar != null && hasBaseOccurrenceOn(date, calendar, overrides, weekCalculator)

    // The resolver applies occurrence changes only to recurring classes.
    fun ClassItem.showsChange(date: LocalDate, calendar: AcademicCalendar?): Boolean =
        recurrence != Recurrence.ONCE && hasTerm(date, calendar)

    val changeCount = changes.count {
        it.classId == before.id &&
            (fromDate == null || it.originalDate >= fromDate) &&
            before.showsChange(it.originalDate, beforeCalendar) &&
            !after.showsChange(it.originalDate, afterCalendar)
    }
    val noteCount = notes.count {
        it.classId == before.id &&
            (fromDate == null || it.occurrenceDate >= fromDate) &&
            before.hasTerm(it.occurrenceDate, beforeCalendar) &&
            !after.hasTerm(it.occurrenceDate, afterCalendar)
    }
    return ClassEditImpact(changeCount, noteCount)
}
