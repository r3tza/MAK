package dev.retza.mak.data.repository

import dev.retza.mak.data.database.SemesterWithData
import dev.retza.mak.data.entity.AcademicCalendarEntity
import dev.retza.mak.data.entity.ClassEntity
import dev.retza.mak.data.entity.FreeDayEntity
import dev.retza.mak.data.entity.OccurrenceChangeEntity
import dev.retza.mak.data.entity.OccurrenceNoteEntity
import dev.retza.mak.data.entity.SemesterEntity
import dev.retza.mak.data.entity.SemesterProgramEntity
import dev.retza.mak.data.entity.StudyProgramEntity
import dev.retza.mak.data.entity.WeekOverrideEntity
import dev.retza.mak.domain.ActivePlanData
import dev.retza.mak.domain.AcademicCalendar
import dev.retza.mak.domain.ClassItem
import dev.retza.mak.domain.FreeDay
import dev.retza.mak.domain.OccurrenceChange
import dev.retza.mak.domain.OccurrenceChangeKind
import dev.retza.mak.domain.OccurrenceNote
import dev.retza.mak.domain.Recurrence
import dev.retza.mak.domain.Semester
import dev.retza.mak.domain.SemesterProgram
import dev.retza.mak.domain.StudyProgram
import dev.retza.mak.domain.WeekOverride
import dev.retza.mak.domain.WeekOverrideScope
import dev.retza.mak.domain.WeekType

fun SemesterWithData.toActivePlanData(): ActivePlanData = ActivePlanData(
    semester = semester.toDomain(),
    classes = classes.map(ClassEntity::toDomain),
    courses = studyPrograms.map(StudyProgramEntity::toDomain),
    semesterPrograms = semesterPrograms.map(SemesterProgramEntity::toDomain),
    calendars = academicCalendars.map(AcademicCalendarEntity::toDomain),
    weekOverrides = weekOverrides.map(WeekOverrideEntity::toDomain),
    occurrenceChanges = occurrenceChanges.map(OccurrenceChangeEntity::toDomain),
    occurrenceNotes = occurrenceNotes.map(OccurrenceNoteEntity::toDomain),
    freeDays = freeDays.map(FreeDayEntity::toDomain)
)

private fun SemesterEntity.toDomain() = Semester(
    id = id,
    name = name
)

private fun StudyProgramEntity.toDomain() = StudyProgram(
    id = id,
    name = name,
    color = color
)

internal fun AcademicCalendarEntity.toDomain() = AcademicCalendar(
    id = id,
    startDate = startDate,
    endDate = endDate,
    firstWeekType = WeekType.valueOf(firstWeekType.name)
)

private fun SemesterProgramEntity.toDomain() = SemesterProgram(
    id = id,
    semesterId = semesterId,
    studyProgramId = studyProgramId,
    academicCalendarId = academicCalendarId
)

internal fun ClassEntity.toDomain() = ClassItem(
    id = id,
    semesterId = semesterId,
    semesterProgramId = semesterProgramId,
    name = name,
    type = type,
    teacherName = teacherName,
    dayOfWeek = dayOfWeek,
    startTime = startTime,
    endTime = endTime,
    room = room,
    building = building,
    group = group,
    recurrence = Recurrence.valueOf(recurrence.name),
    date = date,
    classNote = classNote,
    startsOn = startsOn,
    endsBefore = endsBefore
)

internal fun WeekOverrideEntity.toDomain() = WeekOverride(
    id = id,
    academicCalendarId = academicCalendarId,
    weekStartDate = weekStartDate,
    weekType = WeekType.valueOf(weekType.name),
    scope = WeekOverrideScope.valueOf(scope.name)
)

private fun OccurrenceNoteEntity.toDomain() = OccurrenceNote(
    id = id,
    classId = classId,
    occurrenceDate = occurrenceDate,
    body = body
)

private fun FreeDayEntity.toDomain() = FreeDay(
    id = id,
    academicCalendarId = academicCalendarId,
    startDate = startDate,
    endDate = endDate,
    name = name
)

private fun OccurrenceChangeEntity.toDomain() = OccurrenceChange(
    id = id,
    classId = classId,
    originalDate = originalDate,
    kind = OccurrenceChangeKind.valueOf(kind.name),
    targetDate = targetDate,
    startTime = newStartTime,
    endTime = newEndTime,
    room = newRoom,
    building = newBuilding,
    teacherName = newTeacherName,
    note = newNote
)

internal fun SemesterEntity.toRecord() = SemesterRecord(
    id = id,
    name = name,
    isActive = isActive
)

internal fun SemesterRecord.toEntity() = SemesterEntity(
    id = id,
    name = name,
    isActive = isActive
)

internal fun StudyProgramEntity.toRecord() = StudyProgramRecord(
    id = id,
    name = name,
    color = color
)

internal fun StudyProgramRecord.toEntity() = StudyProgramEntity(
    id = id,
    name = name,
    color = color
)

internal fun AcademicCalendarEntity.toRecord() = AcademicCalendarRecord(
    id = id,
    semesterId = semesterId,
    startDate = startDate,
    endDate = endDate,
    firstWeekType = WeekType.valueOf(firstWeekType.name)
)

internal fun AcademicCalendarRecord.toEntity() = AcademicCalendarEntity(
    id = id,
    semesterId = semesterId,
    startDate = startDate,
    endDate = endDate,
    firstWeekType = dev.retza.mak.data.entity.WeekType.valueOf(firstWeekType.name)
)

internal fun SemesterProgramEntity.toRecord() = SemesterProgramRecord(
    id = id,
    semesterId = semesterId,
    studyProgramId = studyProgramId,
    academicCalendarId = academicCalendarId
)

internal fun SemesterProgramRecord.toEntity() = SemesterProgramEntity(
    id = id,
    semesterId = semesterId,
    studyProgramId = studyProgramId,
    academicCalendarId = academicCalendarId
)

internal fun WeekOverrideEntity.toRecord() = WeekOverrideRecord(
    id = id,
    semesterId = semesterId,
    academicCalendarId = academicCalendarId,
    weekStartDate = weekStartDate,
    weekType = WeekType.valueOf(weekType.name),
    scope = WeekOverrideScope.valueOf(scope.name)
)

internal fun WeekOverrideRecord.toEntity() = WeekOverrideEntity(
    id = id,
    semesterId = semesterId,
    academicCalendarId = academicCalendarId,
    weekStartDate = weekStartDate,
    weekType = dev.retza.mak.data.entity.WeekType.valueOf(weekType.name),
    scope = dev.retza.mak.data.entity.WeekOverrideScope.valueOf(scope.name)
)

internal fun FreeDayEntity.toRecord() = FreeDayRecord(
    id = id,
    semesterId = semesterId,
    academicCalendarId = academicCalendarId,
    startDate = startDate,
    endDate = endDate,
    name = name
)

internal fun FreeDayRecord.toEntity() = FreeDayEntity(
    id = id,
    semesterId = semesterId,
    academicCalendarId = academicCalendarId,
    startDate = startDate,
    endDate = endDate,
    name = name
)

internal fun ClassItem.toRecord() = ClassRecord(
    id = id,
    semesterId = semesterId,
    semesterProgramId = semesterProgramId,
    name = name,
    type = type,
    teacherName = teacherName,
    dayOfWeek = dayOfWeek,
    startTime = startTime,
    endTime = endTime,
    room = room,
    building = building,
    group = group,
    recurrence = Recurrence.valueOf(recurrence.name),
    date = date,
    classNote = classNote,
    startsOn = startsOn,
    endsBefore = endsBefore
)

internal fun ClassEntity.toRecord() = ClassRecord(
    id = id,
    semesterId = semesterId,
    semesterProgramId = semesterProgramId,
    name = name,
    type = type,
    teacherName = teacherName,
    dayOfWeek = dayOfWeek,
    startTime = startTime,
    endTime = endTime,
    room = room,
    building = building,
    group = group,
    recurrence = Recurrence.valueOf(recurrence.name),
    date = date,
    classNote = classNote,
    startsOn = startsOn,
    endsBefore = endsBefore
)

internal fun ClassRecord.toEntity() = ClassEntity(
    id = id,
    semesterId = semesterId,
    semesterProgramId = semesterProgramId,
    name = name,
    type = type,
    teacherName = teacherName,
    dayOfWeek = dayOfWeek,
    startTime = startTime,
    endTime = endTime,
    room = room,
    building = building,
    group = group,
    recurrence = dev.retza.mak.data.entity.Recurrence.valueOf(recurrence.name),
    date = date,
    classNote = classNote,
    startsOn = startsOn,
    endsBefore = endsBefore
)

internal fun OccurrenceNoteEntity.toRecord() = OccurrenceNoteRecord(
    id = id,
    semesterId = semesterId,
    classId = classId,
    occurrenceDate = occurrenceDate,
    body = body
)

internal fun OccurrenceNoteRecord.toEntity() = OccurrenceNoteEntity(
    id = id,
    semesterId = semesterId,
    classId = classId,
    occurrenceDate = occurrenceDate,
    body = body
)

internal fun OccurrenceChangeEntity.toRecord() = OccurrenceChangeRecord(
    id = id,
    semesterId = semesterId,
    classId = classId,
    originalDate = originalDate,
    kind = OccurrenceChangeKind.valueOf(kind.name),
    targetDate = targetDate,
    startTime = newStartTime,
    endTime = newEndTime,
    room = newRoom,
    building = newBuilding,
    teacherName = newTeacherName,
    note = newNote
)

internal fun OccurrenceChangeRecord.toEntity() = OccurrenceChangeEntity(
    id = id,
    semesterId = semesterId,
    classId = classId,
    originalDate = originalDate,
    kind = dev.retza.mak.data.entity.OccurrenceChangeKind.valueOf(kind.name),
    targetDate = targetDate,
    newStartTime = startTime,
    newEndTime = endTime,
    newRoom = room,
    newBuilding = building,
    newTeacherName = teacherName,
    newNote = note
)
