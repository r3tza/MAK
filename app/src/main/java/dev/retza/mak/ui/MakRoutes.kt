package dev.retza.mak.ui

import java.time.LocalDate

object MakRoutes {
    const val Today = "today"
    const val Schedule = "schedule"
    const val Edit = "edit?classId={classId}&date={date}&fromDate={fromDate}"
    const val EditMany = "edit-many"
    const val Occurrence = "occurrence/{classId}/{date}"
    const val SubjectTerms = "subject-terms/{classId}?semesterId={semesterId}"
    const val SemesterGraph = "semester-graph/{semesterId}"
    const val Semester = "semester/{semesterId}"
    const val SemesterCourses = "semester/{semesterId}/courses"
    const val SemesterClasses = "semester/{semesterId}/classes"
    const val SemesterCourseAdd = "semester/{semesterId}/course-new"
    const val SemesterCourseEdit = "semester/{semesterId}/course/{assignmentId}"
    const val SemesterOverrides = "semester/{semesterId}/week-overrides"
    const val SemesterFreeDays = "semester/{semesterId}/free-days"
    const val SemesterCalendars = "semester/{semesterId}/calendars"
    const val Settings = "settings"
    const val SettingsSemesters = "settings/semesters"
    const val SettingsNotifications = "settings/notifications"
    const val SettingsData = "settings/data"
    const val SettingsSync = "settings/sync"
    const val SettingsSyncChanges = "settings/sync/changes"
    const val SettingsAbout = "settings/about"
    const val SettingsUpdate = "settings/update"
    const val StudyPrograms = "settings/programs"
    const val StudyProgramEdit = "settings/programs/{programId}"
    const val StudyProgramAdd = "settings/program-new"
    const val ImportPreview = "settings/import"
    const val Setup = "setup"
    const val SetupRoute = "setup?resume={resume}"
}

fun occurrenceRoute(occurrenceId: String): String {
    val parts = occurrenceId.split(":", limit = 2)
    return "occurrence/${parts[0]}/${parts.getOrElse(1) { "" }}"
}

/** Without [semesterId] the terms come from the active semester. */
fun subjectTermsRoute(classId: Long, semesterId: String? = null): String =
    "subject-terms/$classId" + (semesterId?.let { "?semesterId=$it" } ?: "")

fun editRoute(classId: Long, date: String, fromDate: String? = null): String =
    "edit?classId=$classId&date=$date" + (fromDate?.let { "&fromDate=$it" } ?: "")

/** Never navigate to [MakRoutes.Edit] itself: Navigation would pass its placeholders as argument values. */
fun newClassRoute(date: LocalDate? = null): String =
    date?.let { "edit?date=$it" } ?: "edit"

/** „Dodaj kilka zajęć” belongs to a new class opened without a date (`FEATURES.md`, I-121). */
internal fun offersSeveralClasses(classId: String?, date: String?): Boolean = classId == null && date == null

fun semesterGraphRoute(id: String): String = "semester-graph/$id"

fun studyProgramEditRoute(id: Long): String = "settings/programs/$id"

fun semesterCoursesRoute(id: String): String = "semester/$id/courses"

fun semesterClassesRoute(id: String): String = "semester/$id/classes"

fun semesterCourseAddRoute(id: String): String = "semester/$id/course-new"

fun semesterCourseEditRoute(semesterId: String, assignmentId: Long): String =
    "semester/$semesterId/course/$assignmentId"

fun semesterOverridesRoute(id: String): String = "semester/$id/week-overrides"

fun semesterFreeDaysRoute(id: String): String = "semester/$id/free-days"

fun semesterCalendarsRoute(id: String): String = "semester/$id/calendars"

fun setupRoute(resumeExisting: Boolean): String = "${MakRoutes.Setup}?resume=$resumeExisting"

/** The details and the term list, which show terms of a class. */
internal fun isTermScreen(route: String?): Boolean =
    route == MakRoutes.Occurrence || route == MakRoutes.SubjectTerms

internal fun shouldCloseClassEditor(currentRoute: String?): Boolean =
    currentRoute == MakRoutes.Edit

internal fun shouldCloseSemesterConfiguration(currentRoute: String?): Boolean =
    currentRoute == MakRoutes.Semester

internal fun shouldCloseImportPreview(currentRoute: String?): Boolean =
    currentRoute == MakRoutes.ImportPreview

internal fun shouldHandleSetupEffect(currentRoute: String?): Boolean =
    currentRoute == MakRoutes.Setup || currentRoute == MakRoutes.SetupRoute

/** The wizard opened from settings stands above that screen, so leaving it goes back to it. */
internal fun returnsToSettingsByPop(previousRoute: String?): Boolean =
    previousRoute == MakRoutes.Settings || previousRoute == MakRoutes.SettingsSemesters

internal enum class AddAction {
    None,
    Setup,
    Editor
}

internal fun addAction(hasLoadedData: Boolean, requiresSetup: Boolean): AddAction = when {
    !hasLoadedData -> AddAction.None
    requiresSetup -> AddAction.Setup
    else -> AddAction.Editor
}

internal fun titleForRoute(route: String?): String = when (route) {
    MakRoutes.Schedule -> "Plan"
    MakRoutes.Edit -> "Zajęcia"
    MakRoutes.EditMany -> "Dodaj kilka zajęć"
    MakRoutes.Occurrence -> "Termin"
    MakRoutes.SubjectTerms -> "Terminy przedmiotu"
    MakRoutes.Semester -> "Semestr"
    MakRoutes.SemesterCourses -> "Kierunki"
    MakRoutes.SemesterClasses -> "Wszystkie zajęcia"
    MakRoutes.SemesterCourseAdd -> "Dodaj kierunek"
    MakRoutes.SemesterCourseEdit -> "Edytuj kierunek"
    MakRoutes.SemesterOverrides -> "Korekty tygodni"
    MakRoutes.SemesterFreeDays -> "Dni wolne"
    MakRoutes.SemesterCalendars -> "Kalendarze"
    MakRoutes.Settings -> "Ustawienia"
    MakRoutes.SettingsSemesters -> "Semestry"
    MakRoutes.SettingsNotifications -> "Powiadomienia"
    MakRoutes.SettingsData -> "Dane"
    MakRoutes.SettingsSync -> "Synchronizacja Google"
    MakRoutes.SettingsSyncChanges -> "Wybierz zmiany"
    MakRoutes.SettingsAbout -> "O aplikacji"
    MakRoutes.SettingsUpdate -> "Aktualizacja"
    MakRoutes.StudyPrograms -> "Kierunki"
    MakRoutes.StudyProgramEdit -> "Edytuj kierunek"
    MakRoutes.StudyProgramAdd -> "Dodaj kierunek"
    MakRoutes.ImportPreview -> "Import"
    MakRoutes.Setup, MakRoutes.SetupRoute -> "Konfiguracja"
    else -> "Dzisiaj"
}
