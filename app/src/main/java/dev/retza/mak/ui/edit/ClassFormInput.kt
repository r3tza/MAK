package dev.retza.mak.ui.edit

import dev.retza.mak.domain.AcademicCalendar
import dev.retza.mak.domain.ClassForm
import dev.retza.mak.domain.ClassValidationError
import dev.retza.mak.domain.ClassValidator
import dev.retza.mak.domain.Recurrence
import dev.retza.mak.domain.dateInCalendar
import dev.retza.mak.domain.toLocalDateOrNull
import dev.retza.mak.domain.toLocalTimeOrNull
import dev.retza.mak.ui.FormErrorTexts
import dev.retza.mak.ui.components.FieldErrorUi
import dev.retza.mak.ui.dayNames
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/** The values that the class form and the batch form read and check in the same way. */
internal class ClassFormInput(
    val name: String,
    val semesterProgramId: Long?,
    val type: String,
    val recurrence: Recurrence,
    dayLabel: String,
    date: String,
    startTime: String,
    endTime: String
) {
    val start: LocalTime? = startTime.toLocalTimeOrNull()
    val end: LocalTime? = endTime.toLocalTimeOrNull()
    val date: LocalDate? = if (recurrence == Recurrence.ONCE) date.toLocalDateOrNull() else null

    // A one-off class takes its weekday from its date; the form hides the day field then.
    val dayOfWeek: DayOfWeek? = if (recurrence == Recurrence.ONCE) {
        this.date?.dayOfWeek
    } else {
        dayNames.entries.firstOrNull { it.value == dayLabel }?.key
    }
}

/** Field errors of one class; [calendar] is the calendar of the chosen study program. */
internal fun classFormErrors(input: ClassFormInput, calendar: AcademicCalendar?): Map<ClassEditField, FieldErrorUi> {
    val validation = ClassValidator.validate(
        ClassForm(
            name = input.name,
            semesterProgramId = input.semesterProgramId,
            startTime = input.start,
            endTime = input.end,
            recurrence = input.recurrence,
            date = input.date
        )
    )
    return buildMap {
        if (ClassValidationError.NAME_REQUIRED in validation.errors) {
            put(ClassEditField.Name, FieldErrorUi("Podaj nazwę przedmiotu."))
        }
        if (ClassValidationError.PROGRAM_REQUIRED in validation.errors) {
            put(ClassEditField.Course, FieldErrorUi(FormErrorTexts.ProgramRequired))
        }
        if (ClassValidationError.START_TIME_REQUIRED in validation.errors) {
            put(ClassEditField.StartTime, FieldErrorUi("Podaj godzinę rozpoczęcia."))
        }
        if (ClassValidationError.END_TIME_REQUIRED in validation.errors) {
            put(ClassEditField.EndTime, FieldErrorUi("Podaj godzinę zakończenia."))
        }
        if (
            ClassValidationError.END_NOT_AFTER_START in validation.errors ||
            ClassValidationError.CROSSES_MIDNIGHT in validation.errors
        ) {
            put(ClassEditField.EndTime, FieldErrorUi(FormErrorTexts.EndNotAfterStart))
        }
        if (ClassValidationError.DATE_REQUIRED in validation.errors) {
            put(ClassEditField.Date, FieldErrorUi("Podaj datę zajęć jednorazowych."))
        }
        if (input.date != null && !dateInCalendar(input.date, calendar)) {
            put(ClassEditField.Date, FieldErrorUi(FormErrorTexts.DateOutsideCalendar))
        }
        if (input.recurrence != Recurrence.ONCE && input.dayOfWeek == null) {
            put(ClassEditField.Day, FieldErrorUi("Wybierz dzień tygodnia."))
        }
        if (input.type.isBlank()) {
            put(ClassEditField.Type, FieldErrorUi("Wybierz typ zajęć."))
        } else if (input.type in oneOffClassTypes && input.recurrence != Recurrence.ONCE) {
            put(ClassEditField.Type, FieldErrorUi("${input.type} może być tylko zajęciami jednorazowymi."))
        }
    }
}
