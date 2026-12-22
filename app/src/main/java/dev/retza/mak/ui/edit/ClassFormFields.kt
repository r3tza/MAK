package dev.retza.mak.ui.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import dev.retza.mak.domain.Recurrence
import dev.retza.mak.ui.components.FieldError
import dev.retza.mak.ui.components.FieldErrorUi
import dev.retza.mak.ui.components.MakDatePickerField
import dev.retza.mak.ui.components.MakFieldPair
import dev.retza.mak.ui.components.MakHelperText
import dev.retza.mak.ui.components.MakSelectField
import dev.retza.mak.ui.components.MakSpacing
import dev.retza.mak.ui.components.MakTimePickerField
import dev.retza.mak.ui.dayNames
import java.time.LocalDate

// Fields that the class form and the batch form show in the same way.

@Composable
internal fun ClassProgramField(
    name: String,
    selectedId: Long?,
    options: List<ClassCourseOptionUi>,
    error: FieldErrorUi?,
    onSelected: (Long) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(MakSpacing.xs)) {
        MakSelectField(
            label = "Kierunek",
            value = name,
            options = options,
            onSelected = { option -> onSelected(option.id) },
            optionLabel = { it.label },
            optionTrailing = { option ->
                if (option.isHidden) {
                    Text(
                        text = "ukryty",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            isError = error != null
        )
        FieldError(error)
        if (options.any { it.id == selectedId && it.isHidden }) {
            MakHelperText(
                text = "Ten kierunek jest ukryty na tym telefonie. Zajęcia zapiszą się, " +
                    "ale nie pojawią się w planie, dopóki go nie włączysz.",
                icon = Icons.Outlined.Info
            )
        }
    }
}

@Composable
internal fun ClassTypeField(type: String, error: FieldErrorUi?, onSelected: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(MakSpacing.xs)) {
        MakSelectField(
            label = "Typ",
            value = type,
            options = classTypeOptions,
            onSelected = onSelected,
            isError = error != null
        )
        FieldError(error)
    }
}

/** „Data zajęć” takes the place of the weekday for a one-off class (decisions of 2026-10-20). */
@Composable
internal fun ColumnScope.ClassDayOrDateField(
    recurrence: Recurrence,
    dayLabel: String,
    date: String,
    minDate: LocalDate?,
    maxDate: LocalDate?,
    errors: Map<ClassEditField, FieldErrorUi>,
    onDayChanged: (String) -> Unit,
    onDateChanged: (String) -> Unit
) {
    if (recurrence == Recurrence.ONCE) {
        MakDatePickerField(
            label = "Data zajęć",
            value = date,
            onValueChange = onDateChanged,
            minDate = minDate,
            maxDate = maxDate,
            isError = errors.containsKey(ClassEditField.Date)
        )
        FieldError(errors[ClassEditField.Date])
    } else {
        MakSelectField(
            label = "Dzień tygodnia",
            value = dayLabel,
            options = dayNames.values.toList(),
            onSelected = onDayChanged,
            isError = errors.containsKey(ClassEditField.Day)
        )
        FieldError(errors[ClassEditField.Day])
    }
}

@Composable
internal fun ClassTimeFields(
    startTime: String,
    endTime: String,
    errors: Map<ClassEditField, FieldErrorUi>,
    onStartTimeChanged: (String) -> Unit,
    onEndTimeChanged: (String) -> Unit
) {
    MakFieldPair(
        first = {
            Column(verticalArrangement = Arrangement.spacedBy(MakSpacing.xs)) {
                MakTimePickerField(
                    label = "Od",
                    value = startTime,
                    onValueChange = onStartTimeChanged,
                    isError = errors.containsKey(ClassEditField.StartTime)
                )
                FieldError(errors[ClassEditField.StartTime])
            }
        },
        second = {
            Column(verticalArrangement = Arrangement.spacedBy(MakSpacing.xs)) {
                MakTimePickerField(
                    label = "Do",
                    value = endTime,
                    onValueChange = onEndTimeChanged,
                    isError = errors.containsKey(ClassEditField.EndTime)
                )
                FieldError(errors[ClassEditField.EndTime])
            }
        }
    )
}
