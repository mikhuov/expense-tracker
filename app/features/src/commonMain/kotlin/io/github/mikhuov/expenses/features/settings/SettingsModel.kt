package io.github.mikhuov.expenses.features.settings

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.api.errorMessageKey
import io.github.mikhuov.expenses.core.format.DateText
import io.github.mikhuov.expenses.core.format.MoneyFormatter
import io.github.mikhuov.expenses.core.i18n.AppLocale
import io.github.mikhuov.expenses.core.i18n.Strings
import io.github.mikhuov.expenses.core.i18n.Translator
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.core.importing.ImportApi
import io.github.mikhuov.expenses.core.importing.writeCsv
import io.github.mikhuov.expenses.core.offline.ConnectionState
import io.github.mikhuov.expenses.core.offline.Offline
import io.github.mikhuov.expenses.core.offline.PendingChange
import io.github.mikhuov.expenses.core.routing.Navigator
import io.github.mikhuov.expenses.core.routing.Route
import io.github.mikhuov.expenses.core.session.SessionManager
import io.github.mikhuov.expenses.core.settings.SettingsApi
import io.github.mikhuov.expenses.core.settings.UserSettings
import io.github.mikhuov.expenses.features.app.Changes
import io.github.mikhuov.expenses.features.app.Haptic
import io.github.mikhuov.expenses.features.app.Haptics
import io.github.mikhuov.expenses.features.app.deviceToday
import io.github.mikhuov.expenses.features.forms.DayOption
import io.github.mikhuov.expenses.features.forms.Submission
import io.github.mikhuov.expenses.features.forms.dayOptions
import io.github.mikhuov.expenses.features.importing.ImportModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone

private const val START_DAY_FIELD = "day"
private const val LAST_START_DAY = 28

data class LanguageOption(val locale: AppLocale, val label: String, val isSelected: Boolean)

data class SettingsState(
    val language: String = "",
    val languages: List<LanguageOption> = emptyList(),
    val income: String = "",
    val monthStart: String = "",
    val startDays: List<DayOption> = emptyList(),
    val startDayError: String? = null,
    val sync: String? = null,
    val export: String? = null,
    val exportFile: ExportFile? = null,
    val signOutWarning: String = "",
    val failed: Boolean = false,
)

data class ExportFile(val name: String, val text: String)

private data class Actions(
    val signOutCount: Int = 0,
    val isExporting: Boolean = false,
    val exportFailure: ApiResult<Nothing>? = null,
    val isExportUnsaved: Boolean = false,
    val exportFile: ExportFile? = null,
)

private data class Loaded(
    val settings: UserSettings? = null,
    val failed: Boolean = false,
    val startDay: Submission = Submission(),
)

class SettingsModel internal constructor(
    private val session: SessionManager,
    private val translator: Translator,
    private val settingsApi: SettingsApi,
    private val importApi: ImportApi,
    private val offline: Offline,
    private val navigator: Navigator,
    private val changes: Changes,
    private val haptics: Haptics,
    private val scope: CoroutineScope,
    private val appScope: CoroutineScope,
) {
    private val loaded = MutableStateFlow(Loaded())
    private var loading: Job? = null
    private var passwordForm: ChangePasswordModel? = null
    private var importForm: ImportModel? = null
    private val actions = MutableStateFlow(Actions())
    private var exportJob: Job? = null

    val state: StateFlow<SettingsState> =
        combine(loaded, translator.strings, offline.connection.state, offline.queue.pending, actions, ::settingsState)
            .stateIn(
                scope,
                SharingStarted.Eagerly,
                settingsState(
                    loaded.value,
                    translator.strings.value,
                    offline.connection.state.value,
                    offline.queue.pending.value,
                    actions.value,
                ),
            )

    init {
        refresh()
        scope.launch { changes.happened.collect { refresh() } }
    }

    fun refresh() {
        loading?.cancel()
        loading = scope.launch {
            val result = settingsApi.settings()
            loaded.update {
                if (result is ApiResult.Success) it.copy(settings = result.value, failed = false) else it.copy(failed = true)
            }
        }
    }

    fun openLanguage() {
        navigator.present(Route.Language)
    }

    fun setLocale(locale: AppLocale) {
        translator.setLocale(locale)
        haptics.play(Haptic.Success)
        navigator.dismissSheet(Route.Language)
    }

    fun openMonthStart() {
        loaded.update { if (it.startDay.isSaving) it else it.copy(startDay = Submission()) }
        navigator.present(Route.MonthStartDay)
    }

    fun pickMonthStart(day: Int) {
        if (loaded.value.startDay.isSaving) return
        loaded.update { it.copy(startDay = it.startDay.started()) }
        scope.launch {
            val result = settingsApi.setMonthStartDay(day)
            loaded.update { it.copy(startDay = it.startDay.after(result)) }
            if (result !is ApiResult.Success) return@launch
            haptics.play(Haptic.Success)
            changes.announce()
            navigator.dismissSheet(Route.MonthStartDay)
        }
    }

    fun openChangePassword() {
        if (navigator.state.value.current == Route.ChangePassword) return
        passwordForm = ChangePasswordModel(session, haptics, translator.strings, scope)
        navigator.push(Route.ChangePassword)
    }

    fun passwordForm(): ChangePasswordModel? = passwordForm

    fun openImport() {
        if (navigator.state.value.current == Route.ImportCsv) return
        importForm = ImportModel(importApi, changes, haptics, translator.strings, scope)
        navigator.push(Route.ImportCsv)
    }

    fun importForm(): ImportModel? = importForm

    fun export() {
        if (actions.value.isExporting) return
        actions.update { it.copy(isExporting = true, exportFailure = null, isExportUnsaved = false) }
        exportJob = scope.launch {
            val result = importApi.export()
            actions.update {
                when (result) {
                    is ApiResult.Success -> it.copy(
                        isExporting = false,
                        exportFile = ExportFile("expenses-${deviceToday()}.csv", writeCsv(result.value)),
                    )
                    is ApiResult.Refused, ApiResult.Unavailable -> it.copy(isExporting = false, exportFailure = result as ApiResult<Nothing>)
                }
            }
        }
    }

    fun exportShown() {
        actions.update { it.copy(exportFile = null) }
    }

    fun exportFailed() {
        actions.update { it.copy(exportFile = null, isExportUnsaved = true) }
    }

    fun settingsLeft() {
        exportJob?.cancel()
        exportJob = null
        actions.update { it.copy(isExporting = false, exportFailure = null, isExportUnsaved = false, exportFile = null) }
    }

    fun syncNow() {
        scope.launch {
            offline.sync.syncAll()
            changes.announce()
        }
    }

    fun signOut() {
        val unsent = offline.queue.pending.value.unsent().size
        if (unsent > 0) {
            actions.update { it.copy(signOutCount = unsent) }
            navigator.showDialog(Route.SignOutUnsynced)
            return
        }
        signOutAndForget()
    }

    fun confirmSignOut() {
        navigator.dismissDialog()
        signOutAndForget()
    }

    private fun signOutAndForget() {
        haptics.play(Haptic.Impact)
        appScope.launch { session.signOut(clearLocalData = offline::forget) }
    }

    fun cancelSignOut() {
        navigator.dismissDialog()
    }
}

private fun settingsState(
    loaded: Loaded,
    strings: Strings,
    connection: ConnectionState,
    pending: List<PendingChange>,
    actions: Actions,
): SettingsState {
    val settings = loaded.settings
    return SettingsState(
        language = strings.text(strings.locale.labelKey()),
        languages = AppLocale.entries.map { LanguageOption(it, strings.text(it.labelKey()), it == strings.locale) },
        income = settings?.let { MoneyFormatter.format(it.usualIncomeCents) }.orEmpty(),
        monthStart = settings?.let { DateText.ordinalDay(it.monthStartDay, strings) }.orEmpty(),
        startDays = dayOptions(LAST_START_DAY, settings?.monthStartDay),
        startDayError = loaded.startDay.errorFor(START_DAY_FIELD, strings) ?: loaded.startDay.otherError(setOf(START_DAY_FIELD), strings),
        sync = syncText(connection, pending.count { it.isWaiting }, strings),
        export = exportText(actions, strings),
        exportFile = actions.exportFile,
        signOutWarning = signOutWarning(actions.signOutCount, strings),
        failed = loaded.failed && settings == null,
    )
}

private fun exportText(actions: Actions, strings: Strings): String? {
    if (actions.isExporting) return strings.text(TranslationKey.SettingsExporting)
    if (actions.isExportUnsaved) return strings.text(TranslationKey.ErrorGeneric)
    return when (val failure = actions.exportFailure) {
        ApiResult.Unavailable -> strings.text(TranslationKey.ErrorUnavailable)
        is ApiResult.Refused -> strings.text(errorMessageKey(failure.code))
        else -> null
    }
}

private fun List<PendingChange>.unsent() = filter { it.sentAt == null }

private fun syncText(connection: ConnectionState, waiting: Int, strings: Strings): String? {
    val synced = connection.syncedAt?.let { syncedAt ->
        val time = DateText.moment(syncedAt, TimeZone.currentSystemDefault(), deviceToday(), strings)
        strings.text(TranslationKey.SettingsSynced, mapOf("time" to time))
    }
    val waitingText = strings.text(TranslationKey.SettingsWaiting, mapOf("count" to waiting.toString())).takeIf { waiting > 0 }
    return when {
        synced != null && waitingText != null ->
            strings.text(TranslationKey.SettingsSyncedAndWaiting, mapOf("synced" to synced, "waiting" to waitingText))
        else -> synced ?: waitingText
    }
}

private fun signOutWarning(waiting: Int, strings: Strings): String =
    if (waiting == 1) strings.text(TranslationKey.SignOutUnsyncedBodyOne)
    else strings.text(TranslationKey.SignOutUnsyncedBodyMany, mapOf("count" to waiting.toString()))

private fun AppLocale.labelKey(): TranslationKey = when (this) {
    AppLocale.En -> TranslationKey.SettingsLanguageEnglish
    AppLocale.Fi -> TranslationKey.SettingsLanguageFinnish
}
