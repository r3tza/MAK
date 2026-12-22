package dev.retza.mak.data.repository

data class SetupConfigurationIds(
    val semesterId: Long,
    val studyProgramId: Long,
    val academicCalendarId: Long,
    val semesterProgramId: Long,
    val semesterIsActive: Boolean = true
)

/** [mainCalendarProgramId] is the first added program that uses the semester's main calendar. */
data class SetupFromSemesterResult(
    val semesterId: Long,
    val academicCalendarId: Long,
    val mainCalendarProgramId: Long,
    val semesterIsActive: Boolean
)

data class SemesterDeletionResult(val activeSemesterId: Long?)
