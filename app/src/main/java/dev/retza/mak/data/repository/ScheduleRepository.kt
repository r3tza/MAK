package dev.retza.mak.data.repository

import androidx.room.withTransaction
import dev.retza.mak.data.database.AppDatabase
import dev.retza.mak.data.entity.ClassEntity
import dev.retza.mak.data.entity.Recurrence
import dev.retza.mak.domain.ActivePlanData
import dev.retza.mak.domain.hasBaseOccurrenceInPeriod
import dev.retza.mak.domain.hasBaseOccurrenceOn
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

interface ScheduleRepository {
    fun observeActivePlanData(semesterId: Long): Flow<ActivePlanData?>

    suspend fun saveClass(record: ClassRecord): Long

    /** Adds all [records] or, when one of them is invalid, none. */
    suspend fun saveNewClasses(records: List<ClassRecord>)

    suspend fun editClassFrom(record: ClassRecord, fromDate: LocalDate): Long

    suspend fun deleteClass(id: Long)

    suspend fun saveOccurrenceNote(record: OccurrenceNoteRecord): Long

    suspend fun deleteOccurrenceNote(classId: Long, occurrenceDate: LocalDate)

    suspend fun saveOccurrenceChange(record: OccurrenceChangeRecord): Long

    suspend fun deleteOccurrenceChange(classId: Long, originalDate: LocalDate)
}

@org.koin.core.annotation.Single(binds = [ScheduleRepository::class])
class RoomScheduleRepository(
    private val database: AppDatabase
) : ScheduleRepository {
    private val semesters = database.semesterDao()
    private val semesterPrograms = database.semesterProgramDao()
    private val calendars = database.academicCalendarDao()
    private val weekOverrides = database.weekOverrideDao()
    private val classes = database.classDao()
    private val occurrenceNotes = database.occurrenceNoteDao()
    private val occurrenceChanges = database.occurrenceChangeDao()

    override fun observeActivePlanData(semesterId: Long): Flow<ActivePlanData?> =
        semesters.observeWithData(semesterId).map { it?.toActivePlanData() }

    override suspend fun saveClass(record: ClassRecord): Long = database.withTransaction {
        val entity = record.toEntity()
        if (entity.id == 0L) {
            validateClass(entity)
            return@withTransaction classes.insert(entity)
        }
        val existing = findClassForEdit(entity)
        val edited = entity.copy(startsOn = existing.startsOn, endsBefore = existing.endsBefore)
        validateClass(edited)
        classes.update(edited)
        edited.id
    }

    override suspend fun saveNewClasses(records: List<ClassRecord>) {
        require(records.isNotEmpty()) { "At least one class is required" }
        require(records.all { it.id == 0L }) { "New classes cannot have an id" }
        database.withTransaction {
            records.forEach { record ->
                val entity = record.toEntity()
                validateClass(entity)
                classes.insert(entity)
            }
        }
    }

    override suspend fun editClassFrom(record: ClassRecord, fromDate: LocalDate): Long = database.withTransaction {
        val entity = record.toEntity()
        val existing = findClassForEdit(entity)
        require(existing.recurrence != Recurrence.ONCE) { "Only recurring classes can be split" }
        val sourceAssignment = checkNotNull(semesterPrograms.findById(existing.semesterProgramId)) {
            "A class must have a semester program"
        }
        val sourceCalendar = checkNotNull(calendars.findById(sourceAssignment.academicCalendarId)) {
            "A semester program must have an academic calendar"
        }
        val calendar = sourceCalendar.toDomain()
        val overrides = weekOverrides.getForCalendar(sourceCalendar.id).map { it.toDomain() }
        require(existing.toDomain().hasBaseOccurrenceOn(fromDate, calendar, overrides)) {
            "The split date must be an original occurrence of the class"
        }

        val edited = entity.copy(startsOn = fromDate, endsBefore = existing.endsBefore)
        validateClass(edited)
        // Editing from the first term of a part changes that part instead of leaving an empty one before it.
        val keepsEarlierTerms = existing.copy(endsBefore = fromDate).toDomain().hasBaseOccurrenceInPeriod(calendar, overrides)
        if (!keepsEarlierTerms) {
            classes.update(edited)
            return@withTransaction edited.id
        }

        classes.update(existing.copy(endsBefore = fromDate))
        val newClassId = classes.insert(edited.copy(id = 0))
        occurrenceNotes.moveFrom(existing.id, newClassId, fromDate)
        occurrenceChanges.moveFrom(existing.id, newClassId, fromDate)
        newClassId
    }

    private suspend fun validateClass(entity: ClassEntity) {
        require(semesters.findById(entity.semesterId) != null) { "Semester does not exist" }
        val assignment = semesterPrograms.findById(entity.semesterProgramId)
        require(assignment != null && assignment.semesterId == entity.semesterId) {
            "Assignment must belong to the class semester"
        }
        require(entity.name.isNotBlank()) { "Class name cannot be blank" }
        require(entity.endTime.isAfter(entity.startTime)) {
            "Class end time must be later than start time"
        }
        require(entity.recurrence != Recurrence.ONCE || entity.date != null) {
            "One-time classes require a date"
        }
        val startsOn = entity.startsOn
        val endsBefore = entity.endsBefore
        require(endsBefore != LocalDate.MIN && (startsOn == null || endsBefore == null || startsOn < endsBefore)) {
            "The class start must precede its exclusive end"
        }
        if (startsOn != null || endsBefore != null) {
            val calendar = checkNotNull(calendars.findById(assignment.academicCalendarId)) {
                "A semester program must have an academic calendar"
            }
            val overrides = weekOverrides.getForCalendar(calendar.id).map { it.toDomain() }
            require(entity.toDomain().hasBaseOccurrenceInPeriod(calendar.toDomain(), overrides)) {
                "A bounded class must have an occurrence in its academic calendar"
            }
        }
    }

    private suspend fun findClassForEdit(entity: ClassEntity): ClassEntity {
        val existing = requireNotNull(classes.findById(entity.id)) { "Class does not exist" }
        require(existing.semesterId == entity.semesterId) { "Class semester cannot change" }
        return existing
    }

    override suspend fun deleteClass(id: Long) = classes.deleteById(id)

    override suspend fun saveOccurrenceNote(record: OccurrenceNoteRecord): Long {
        val entity = record.toEntity()
        validateClassOwnership(entity.classId, entity.semesterId)
        require(entity.body.isNotBlank()) { "Occurrence note cannot be blank" }
        if (entity.id == 0L) {
            val existing = occurrenceNotes.findForOccurrence(entity.classId, entity.occurrenceDate)
            if (existing == null) return occurrenceNotes.insert(entity)
            occurrenceNotes.update(entity.copy(id = existing.id))
            return existing.id
        }
        val existing = occurrenceNotes.findById(entity.id)
        require(existing != null) { "Occurrence note does not exist" }
        require(existing.classId == entity.classId && existing.semesterId == entity.semesterId) {
            "Occurrence note ownership cannot change"
        }
        occurrenceNotes.update(entity)
        return entity.id
    }

    override suspend fun deleteOccurrenceNote(classId: Long, occurrenceDate: LocalDate) =
        occurrenceNotes.deleteForOccurrence(classId, occurrenceDate)

    override suspend fun saveOccurrenceChange(record: OccurrenceChangeRecord): Long {
        val entity = record.toEntity()
        validateClassOwnership(entity.classId, entity.semesterId)
        if (entity.newStartTime != null || entity.newEndTime != null) {
            require(entity.newStartTime != null && entity.newEndTime != null) {
                "Both replacement times are required"
            }
            require(entity.newEndTime.isAfter(entity.newStartTime)) {
                "Replacement end time must be later than start time"
            }
        }
        if (entity.id == 0L) {
            val existing = occurrenceChanges.findForOccurrence(entity.classId, entity.originalDate)
            if (existing == null) return occurrenceChanges.insert(entity)
            occurrenceChanges.update(entity.copy(id = existing.id))
            return existing.id
        }
        val existing = occurrenceChanges.findById(entity.id)
        require(existing != null) { "Occurrence change does not exist" }
        require(existing.classId == entity.classId && existing.semesterId == entity.semesterId) {
            "Occurrence change ownership cannot change"
        }
        occurrenceChanges.update(entity)
        return entity.id
    }

    override suspend fun deleteOccurrenceChange(classId: Long, originalDate: LocalDate) =
        occurrenceChanges.deleteForOccurrence(classId, originalDate)

    private suspend fun validateClassOwnership(classId: Long, semesterId: Long) {
        require(semesters.findById(semesterId) != null) { "Semester does not exist" }
        require(classes.findById(classId)?.semesterId == semesterId) {
            "Class must belong to the record semester"
        }
    }
}
