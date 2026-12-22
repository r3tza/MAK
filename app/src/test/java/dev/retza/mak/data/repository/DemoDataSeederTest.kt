package dev.retza.mak.data.repository

import dev.retza.mak.domain.Holiday
import dev.retza.mak.domain.WeekType
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class DemoDataSeederTest {
    @Test
    fun seedsPreviewDataOnlyIntoAnEmptyRepository() = runTest {
        val repository = RecordingRepository()
        val clock = Clock.fixed(
            Instant.parse("2026-09-19T10:00:00Z"),
            ZoneId.of("Europe/Warsaw")
        )

        seedDemoDataIfEmpty(repository, repository, clock)
        seedDemoDataIfEmpty(repository, repository, clock)

        assertEquals(1, repository.semesters.size)
        assertEquals("Semestr demonstracyjny 2026/27", repository.semesters.single().name)
        assertEquals(5, repository.classes.size)
        assertEquals(2, repository.studyPrograms.size)
        assertEquals(1, repository.calendars.size)
        assertEquals(2, repository.semesterPrograms.size)
        assertEquals(1, repository.weekOverrides.size)
        assertEquals(2, repository.occurrenceNotes.size)
        assertEquals(1, repository.occurrenceChanges.size)
        assertEquals("2026-09-19", repository.classes.single { it.date != null }.date.toString())
    }

    @Test
    fun movedAnalyticsOccurrenceKeepsItsNoteOnTheScheduleDate() = runTest {
        val repository = RecordingRepository()
        val clock = Clock.fixed(Instant.parse("2026-09-19T10:00:00Z"), ZoneId.of("Europe/Warsaw"))

        seedDemoDataIfEmpty(repository, repository, clock)

        val change = repository.occurrenceChanges.single()
        val note = repository.occurrenceNotes.single { it.classId == change.classId }
        assertEquals(change.originalDate, note.occurrenceDate)
        assertEquals(null, change.note)
    }
}

private class RecordingRepository : SemesterRepository, ScheduleRepository {
    val semesters = mutableListOf<SemesterRecord>()
    val studyPrograms = mutableListOf<StudyProgramRecord>()
    val calendars = mutableListOf<AcademicCalendarRecord>()
    val semesterPrograms = mutableListOf<SemesterProgramRecord>()
    val classes = mutableListOf<ClassRecord>()
    val weekOverrides = mutableListOf<WeekOverrideRecord>()
    val occurrenceNotes = mutableListOf<OccurrenceNoteRecord>()
    val occurrenceChanges = mutableListOf<OccurrenceChangeRecord>()

    private var nextId = 1L

    override suspend fun editClassFrom(record: ClassRecord, fromDate: LocalDate): Long =
        error("Demo data only creates classes")

    override fun observeSemesters(): Flow<List<SemesterRecord>> = flowOf(semesters)

    override fun observeActiveSemester(): Flow<SemesterRecord?> = flowOf(semesters.firstOrNull { it.isActive })

    override fun observeSemester(id: Long): Flow<SemesterRecord?> = flowOf(semesters.find { it.id == id })

    override fun observeStudyPrograms(): Flow<List<StudyProgramRecord>> = flowOf(studyPrograms)

    override fun observeStudyProgramSemesters(id: Long): Flow<List<String>> = flowOf(emptyList())

    override fun observeSemesterPrograms(semesterId: Long): Flow<List<SemesterProgramRecord>> =
        flowOf(semesterPrograms.filter { it.semesterId == semesterId })

    override fun observeCalendars(semesterId: Long): Flow<List<AcademicCalendarRecord>> =
        flowOf(calendars.filter { it.semesterId == semesterId })

    override fun observeSharedCalendars(): Flow<Map<Long, AcademicCalendarRecord>> = flowOf(emptyMap())

    override fun observeWeekOverrides(semesterId: Long): Flow<List<WeekOverrideRecord>> =
        flowOf(weekOverrides.filter { it.semesterId == semesterId })

    override fun observeSemesterConfiguration(id: Long): Flow<SemesterConfiguration?> = flowOf(
        semesters.find { it.id == id }?.let { semester ->
            SemesterConfiguration(
                semester = semester,
                programs = semesterPrograms.filter { it.semesterId == id },
                studyPrograms = studyPrograms.toList(),
                calendars = calendars.filter { it.semesterId == id },
                overrides = weekOverrides.filter { it.semesterId == id },
                freeDays = emptyList()
            )
        }
    )

    override fun observeFreeDays(semesterId: Long): Flow<List<FreeDayRecord>> = flowOf(emptyList())

    override suspend fun saveFreeDayGroup(
        semesterId: Long,
        replacedIds: List<Long>,
        startDate: LocalDate,
        endDate: LocalDate,
        name: String?,
        calendarIds: List<Long>,
        weekAfterBreak: WeekType?
    ) = Unit

    override suspend fun addHolidays(semesterId: Long, holidays: List<Holiday>, calendarIds: List<Long>) = Unit

    override suspend fun deleteFreeDays(ids: List<Long>) = Unit

    override suspend fun saveStudyProgramInActiveSemester(program: StudyProgramRecord): SemesterRecord? = null

    override suspend fun saveSemester(record: SemesterRecord): Long {
        val id = record.id.takeIf { it != 0L } ?: nextId++
        semesters += record.copy(id = id)
        return id
    }

    override suspend fun setActiveSemester(id: Long) = Unit

    override suspend fun ensureActiveSemester() = Unit

    override suspend fun deleteSemesterAndSelectFallback(id: Long): SemesterDeletionResult =
        SemesterDeletionResult(null)

    override suspend fun saveStudyProgram(record: StudyProgramRecord): Long {
        val id = record.id.takeIf { it != 0L } ?: nextId++
        studyPrograms += record.copy(id = id)
        return id
    }

    override suspend fun deleteStudyProgram(id: Long) = Unit

    override suspend fun saveStudyProgramAssignment(
        semesterId: Long,
        studyProgram: StudyProgramRecord,
        academicCalendarId: Long
    ): SetupConfigurationIds = SetupConfigurationIds(semesterId, 0L, academicCalendarId, 0L)

    override suspend fun addSeparatedSemesterProgram(
        semesterId: Long,
        studyProgram: StudyProgramRecord,
        sourceCalendarId: Long
    ): SetupConfigurationIds = SetupConfigurationIds(semesterId, 0L, sourceCalendarId, 0L)

    override suspend fun saveCalendar(record: AcademicCalendarRecord): Long {
        val id = record.id.takeIf { it != 0L } ?: nextId++
        calendars += record.copy(id = id)
        return id
    }

    override suspend fun updateSemesterWithCalendar(
        semester: SemesterRecord,
        calendar: AcademicCalendarRecord
    ) = Unit

    override suspend fun deleteCalendar(id: Long) = Unit

    override suspend fun separateSemesterProgramCalendar(assignmentId: Long): SetupConfigurationIds =
        SetupConfigurationIds(0L, 0L, 0L, 0L)

    override suspend fun reconnectSemesterProgram(
        assignmentId: Long,
        calendarId: Long
    ): SetupConfigurationIds = SetupConfigurationIds(0L, 0L, 0L, 0L)

    override suspend fun saveSemesterProgram(record: SemesterProgramRecord): Long {
        val id = record.id.takeIf { it != 0L } ?: nextId++
        semesterPrograms += record.copy(id = id)
        return id
    }

    override suspend fun deleteSemesterProgram(id: Long) = Unit

    override suspend fun countClassesForAssignment(assignmentId: Long): Int = 0

    override suspend fun saveSetupConfiguration(
        semester: SemesterRecord,
        studyProgram: StudyProgramRecord,
        calendar: AcademicCalendarRecord,
        activate: Boolean
    ): SetupConfigurationIds = SetupConfigurationIds(0L, 0L, 0L, 0L)

    override suspend fun saveSetupFromSemester(
        semester: SemesterRecord,
        calendar: AcademicCalendarRecord,
        sourceSemesterId: Long,
        studyProgramIds: List<Long>,
        activate: Boolean
    ): SetupFromSemesterResult = error("Demo data does not use the setup wizard")

    override suspend fun saveWeekOverride(record: WeekOverrideRecord): Long {
        weekOverrides += record
        return nextId++
    }

    override suspend fun deleteWeekOverride(id: Long) = Unit

    override suspend fun deleteWeekOverride(
        calendarId: Long,
        weekStartDate: java.time.LocalDate,
        scope: dev.retza.mak.domain.WeekOverrideScope
    ) = Unit

    override fun observeActivePlanData(semesterId: Long): Flow<dev.retza.mak.domain.ActivePlanData?> =
        flowOf(null)

    override suspend fun saveClass(record: ClassRecord): Long {
        val id = record.id.takeIf { it != 0L } ?: nextId++
        classes += record.copy(id = id)
        return id
    }

    override suspend fun saveNewClasses(records: List<ClassRecord>) = records.forEach { saveClass(it) }

    override suspend fun deleteClass(id: Long) = Unit

    override suspend fun saveOccurrenceNote(record: OccurrenceNoteRecord): Long {
        occurrenceNotes += record
        return nextId++
    }

    override suspend fun deleteOccurrenceNote(classId: Long, occurrenceDate: java.time.LocalDate) = Unit

    override suspend fun saveOccurrenceChange(record: OccurrenceChangeRecord): Long {
        occurrenceChanges += record
        return nextId++
    }

    override suspend fun deleteOccurrenceChange(classId: Long, originalDate: java.time.LocalDate) = Unit
}
