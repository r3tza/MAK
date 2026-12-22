package dev.retza.mak.domain

import java.time.LocalDate

/** A semester with the start of its shared calendar, enough to pick the previous one. */
data class SemesterStart(val id: Long, val start: LocalDate, val hasPrograms: Boolean)

/**
 * The semester whose study programs the setup wizard offers for a semester starting on [start]:
 * among the other semesters with programs, the one that starts last before that date.
 * [configuredId] is the semester the wizard configures, or null while it is not saved.
 */
fun previousSemester(semesters: List<SemesterStart>, configuredId: Long?, start: LocalDate): Long? =
    semesters
        .filter { it.id != configuredId && it.hasPrograms && it.start.isBefore(start) }
        .maxWithOrNull(compareBy({ it.start }, { it.id }))
        ?.id
