package dev.retza.mak.domain

import java.time.LocalDate
import java.util.Locale

private val subjectNameLocale: Locale = Locale.forLanguageTag("pl-PL")

/** Classes of one study program in a semester that share a name, whatever their type or period. */
data class SubjectKey(val semesterProgramId: Long, val normalizedName: String)

fun ClassItem.subjectKey(): SubjectKey =
    SubjectKey(semesterProgramId, name.trim().lowercase(subjectNameLocale))

/** Every term of the subject in the semester, with the cancelled ones. */
fun ActivePlanProvider.subjectTerms(visible: VisiblePlanData, key: SubjectKey): List<PlannedOccurrence> {
    val data = visible.data
    val classes = data.classes.filter { it.subjectKey() == key }
    val calendarId = data.semesterPrograms.firstOrNull { it.id == key.semesterProgramId }?.academicCalendarId
    val calendar = data.calendars.firstOrNull { it.id == calendarId }
    if (classes.isEmpty() || calendar == null) return emptyList()

    val classIds = classes.mapTo(mutableSetOf()) { it.id }
    val days = sortedSetOf<LocalDate>()
    generateSequence(calendar.startDate) { it.plusDays(1) }.takeWhile { it in calendar }.forEach(days::add)
    // A moved term can stand outside the calendar.
    data.occurrenceChanges.filter { it.classId in classIds }.mapNotNullTo(days) { it.targetDate }

    val subjectData = VisiblePlanData(data.copy(classes = classes))
    return days
        .flatMap { day -> schedule(subjectData, day).let { it.occurrences + it.cancelled } }
        .sortedWith(compareBy({ it.date }, { it.startTime }, { it.id }))
}
