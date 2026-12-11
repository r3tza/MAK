package dev.retza.mak.sync

import dev.retza.mak.data.repository.ClassRecord
import dev.retza.mak.data.repository.OccurrenceChangeRecord
import dev.retza.mak.data.repository.OccurrenceNoteRecord
import dev.retza.mak.data.repository.BackupData
import kotlinx.serialization.Serializable

@Serializable
enum class PlanRowKind {
    STUDY_PROGRAM,
    SEMESTER,
    CALENDAR,
    SEMESTER_PROGRAM,
    CLASS,
    WEEK_OVERRIDE,
    FREE_DAY,
    OCCURRENCE_NOTE,
    OCCURRENCE_CHANGE
}

@Serializable
data class PlanRowKey(val kind: PlanRowKind, val id: Long)

enum class PlanSide { PHONE, DRIVE }

/**
 * One row that differs between the phone plan and the Drive plan. A side's key is null when the
 * row is missing there. [collision] marks two entries added independently under the same number:
 * each becomes its own difference, so one of the keys is always null. A class present on both
 * sides differs field by field: each changed [field] is its own difference, so a room from one
 * phone and a note from the other can both stay.
 */
@Serializable
data class PlanDifference(
    val key: PlanRowKey,
    val phoneKey: PlanRowKey?,
    val driveKey: PlanRowKey?,
    val collision: Boolean = false,
    val field: ClassField? = null
)

/** Parts of a class the user edits separately; the slot keeps day, times, date and weeks together. */
@Serializable
enum class ClassField {
    NAME,
    PROGRAM,
    TYPE,
    SLOT,
    TEACHER,
    ROOM,
    BUILDING,
    GROUP,
    NOTE;

    internal fun read(row: ClassRecord): Any? = when (this) {
        NAME -> row.name
        PROGRAM -> row.semesterProgramId
        TYPE -> row.type
        SLOT -> listOf(row.dayOfWeek, row.startTime, row.endTime, row.date, row.recurrence, row.startsOn, row.endsBefore)
        TEACHER -> row.teacherName
        ROOM -> row.room
        BUILDING -> row.building
        GROUP -> row.group
        NOTE -> row.classNote
    }

    /** [into] with this field taken from [from]. */
    internal fun copy(from: ClassRecord, into: ClassRecord): ClassRecord = when (this) {
        NAME -> into.copy(name = from.name)
        PROGRAM -> into.copy(semesterProgramId = from.semesterProgramId)
        TYPE -> into.copy(type = from.type)
        SLOT -> into.copy(
            dayOfWeek = from.dayOfWeek,
            startTime = from.startTime,
            endTime = from.endTime,
            date = from.date,
            recurrence = from.recurrence,
            startsOn = from.startsOn,
            endsBefore = from.endsBefore
        )
        TEACHER -> into.copy(teacherName = from.teacherName)
        ROOM -> into.copy(room = from.room)
        BUILDING -> into.copy(building = from.building)
        GROUP -> into.copy(group = from.group)
        NOTE -> into.copy(classNote = from.classNote)
    }
}

/**
 * Rows of [phone] and [drive] compared by number. [base] is the plan both sides had after the
 * last synchronization; it tells a changed row apart from two new rows that got the same number.
 */
fun planDifferences(phone: BackupData, drive: BackupData, base: BackupData): List<PlanDifference> {
    val phoneRows = phone.rows()
    val driveRows = drive.rows()
    val baseRows = base.rows()
    val differences = mutableListOf<PlanDifference>()
    (phoneRows.keys + driveRows.keys).forEach { key ->
        val onPhone = phoneRows[key]
        val onDrive = driveRows[key]
        when {
            onPhone == onDrive -> Unit
            onPhone != null && onDrive != null && key !in baseRows -> {
                differences += PlanDifference(key, phoneKey = key, driveKey = null, collision = true)
                differences += PlanDifference(key, phoneKey = null, driveKey = key, collision = true)
            }
            onPhone is ClassRecord && onDrive is ClassRecord -> ClassField.entries
                .filter { it.read(onPhone) != it.read(onDrive) }
                .forEach { differences += PlanDifference(key, phoneKey = key, driveKey = key, field = it) }
            else -> differences += PlanDifference(
                key,
                phoneKey = key.takeIf { onPhone != null },
                driveKey = key.takeIf { onDrive != null }
            )
        }
    }
    val classes = (driveRows.values + phoneRows.values).filterIsInstance<ClassRecord>().associateBy { it.id }
    return differences.sortedWith(differenceOrder(phoneRows, driveRows, classes))
}

/** Every row of the plan by kind and number; the active semester is local, so it is left out. */
internal fun BackupData.rows(): Map<PlanRowKey, Any> {
    val rows = linkedMapOf<PlanRowKey, Any>()
    studyPrograms.forEach { rows[PlanRowKey(PlanRowKind.STUDY_PROGRAM, it.id)] = it }
    semesters.forEach { backup ->
        rows[PlanRowKey(PlanRowKind.SEMESTER, backup.semester.id)] = backup.semester.copy(isActive = false)
        backup.calendars.forEach { rows[PlanRowKey(PlanRowKind.CALENDAR, it.id)] = it }
        backup.programs.forEach { rows[PlanRowKey(PlanRowKind.SEMESTER_PROGRAM, it.id)] = it }
        backup.classes.forEach { rows[PlanRowKey(PlanRowKind.CLASS, it.id)] = it }
        backup.weekOverrides.forEach { rows[PlanRowKey(PlanRowKind.WEEK_OVERRIDE, it.id)] = it }
        backup.freeDays.forEach { rows[PlanRowKey(PlanRowKind.FREE_DAY, it.id)] = it }
        backup.occurrenceNotes.forEach { rows[PlanRowKey(PlanRowKind.OCCURRENCE_NOTE, it.id)] = it }
        backup.occurrenceChanges.forEach { rows[PlanRowKey(PlanRowKind.OCCURRENCE_CHANGE, it.id)] = it }
    }
    return rows
}

/** Classes and their notes and changes first, by day and time; the plan structure after them. */
private fun differenceOrder(
    phoneRows: Map<PlanRowKey, Any>,
    driveRows: Map<PlanRowKey, Any>,
    classes: Map<Long, ClassRecord>
): Comparator<PlanDifference> {
    fun classOf(difference: PlanDifference): ClassRecord? {
        val row = phoneRows[difference.key] ?: driveRows[difference.key]
        return when (row) {
            is ClassRecord -> row
            is OccurrenceNoteRecord -> classes[row.classId]
            is OccurrenceChangeRecord -> classes[row.classId]
            else -> null
        }
    }
    return compareBy<PlanDifference> { if (classOf(it) == null) 1 else 0 }
        .thenBy { classOf(it)?.dayOfWeek }
        .thenBy { classOf(it)?.startTime }
        .thenBy { classOf(it)?.id }
        .thenBy { it.key.kind.ordinal }
        .thenBy { it.key.id }
        .thenBy { if (it.phoneKey != null) 0 else 1 }
        .thenBy { it.field?.ordinal ?: -1 }
}
