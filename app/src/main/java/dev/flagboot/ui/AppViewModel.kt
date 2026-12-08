package dev.flagboot.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.flagboot.core.BackupCodec
import dev.flagboot.core.Catalog
import dev.flagboot.core.Config
import dev.flagboot.core.FlagJson
import dev.flagboot.core.Release
import dev.flagboot.core.Resolver
import dev.flagboot.data.AppliedState
import dev.flagboot.data.BackupInfo
import dev.flagboot.data.LangChoice
import dev.flagboot.data.ModeChoice
import dev.flagboot.data.Settings
import dev.flagboot.data.Store
import dev.flagboot.data.ThemeChoice
import dev.flagboot.system.ApplyResult
import dev.flagboot.system.InstallResult
import dev.flagboot.system.Phase
import dev.flagboot.system.Roblox
import dev.flagboot.system.ShizukuBridge
import dev.flagboot.system.UpdateScheduler
import dev.flagboot.system.Updater
import dev.flagboot.system.UsageTracker
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface UpdateUi {
    data object Idle : UpdateUi
    data object Checking : UpdateUi
    data class Available(val release: Release) : UpdateUi
    data class Downloading(val release: Release, val progress: Float) : UpdateUi
    data class Installing(val release: Release) : UpdateUi
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val store = Store(app)
    private val roblox = Roblox(app)
    private val usage = UsageTracker(app)

    val config = MutableStateFlow(store.loadConfig())
    val settings = MutableStateFlow(store.loadSettings())
    val applied = MutableStateFlow(store.loadApplied())
    val busy = MutableStateFlow(false)
    val installed = MutableStateFlow(roblox.installed())
    val usageDays = MutableStateFlow(store.loadUsage())
    val usageAccess = MutableStateFlow(usage.hasAccess())
    val backups = MutableStateFlow(store.listBackups())
    val update = MutableStateFlow<UpdateUi>(UpdateUi.Idle)
    val showUpdate = MutableStateFlow(false)
    val lastCheck = MutableStateFlow(store.lastUpdateCheck)
    val shizuku = ShizukuBridge.state

    private val messageFlow = MutableSharedFlow<UiMessage>(extraBufferCapacity = 8)
    val messages: SharedFlow<UiMessage> = messageFlow

    private var dismissedTag = ""

    private fun say(msg: Msg, detail: String? = null) {
        messageFlow.tryEmit(UiMessage(msg, detail))
    }

    fun edit(transform: (Config) -> Config) {
        val next = transform(config.value)
        config.value = next
        store.saveConfig(next)
    }

    fun selectProfile(id: String) {
        val profile = Catalog.profile(id) ?: return
        edit { it.withProfile(profile) }
    }

    fun apply(restart: Boolean) {
        if (busy.value) return
        viewModelScope.launch {
            busy.value = true
            val flags = Resolver.resolve(config.value)
            val pkg = roblox.resolve(settings.value.target)
            val result = roblox.apply(
                flags,
                if (restart) pkg else null,
                "fps" in config.value.tweaks,
                settings.value.refreshRate
            )
            when (result) {
                is ApplyResult.Ok -> {
                    val state = AppliedState(flags.hashCode(), flags.size, System.currentTimeMillis())
                    store.saveApplied(state)
                    applied.value = state
                    if (restart && pkg == null) say(Msg.NoRoblox)
                    else say(if (result.restarted) Msg.AppliedRestarted else Msg.Applied)
                }
                ApplyResult.NeedShizuku -> say(Msg.NeedShizuku)
                is ApplyResult.Failed -> say(Msg.ApplyFailed, result.detail)
            }
            busy.value = false
        }
    }

    fun removeApplied() {
        if (busy.value) return
        viewModelScope.launch {
            busy.value = true
            when (val result = roblox.apply(emptyMap(), null, false, 0)) {
                is ApplyResult.Ok -> {
                    val state = AppliedState(emptyMap<String, String>().hashCode(), 0, System.currentTimeMillis())
                    store.saveApplied(state)
                    applied.value = state
                    say(Msg.FlagsRemoved)
                }
                ApplyResult.NeedShizuku -> say(Msg.NeedShizuku)
                is ApplyResult.Failed -> say(Msg.ApplyFailed, result.detail)
            }
            busy.value = false
        }
    }

    fun launchRoblox() {
        val pkg = roblox.resolve(settings.value.target)
        if (pkg == null) {
            say(Msg.NoRoblox)
        } else if (!roblox.launch(pkg)) {
            say(Msg.LaunchFailed)
        }
    }

    fun pinShortcut(label: String) {
        val pkg = roblox.resolve(settings.value.target)
        if (pkg == null) {
            say(Msg.NoRoblox)
            return
        }
        say(if (roblox.pinShortcut(pkg, label)) Msg.ShortcutRequested else Msg.ShortcutUnsupported)
    }

    fun onResume() {
        ShizukuBridge.refresh()
        installed.value = roblox.installed()
        refreshUsage()
        val due = System.currentTimeMillis() - store.lastUpdateCheck >= Updater.interval
        if (settings.value.autoUpdate && (due || store.pendingTag.isNotBlank())) checkUpdates(false)
    }

    fun requestShizuku() = ShizukuBridge.requestPermission()

    fun refreshUsage() {
        viewModelScope.launch {
            val access = usage.hasAccess()
            usageAccess.value = access
            if (!access) return@launch
            val merged = withContext(Dispatchers.IO) {
                val zone = ZoneId.systemDefault()
                val today = LocalDate.now(zone).toEpochDay()
                val window = 14
                val fresh = usage.collect(Roblox.PACKAGES, window)
                store.mergeUsage(fresh, today - window + 1, today)
            }
            usageDays.value = merged
        }
    }

    fun grantUsage() {
        viewModelScope.launch {
            val service = ShizukuBridge.service()
            if (service == null) {
                say(Msg.NeedShizuku)
                return@launch
            }
            withContext(Dispatchers.IO) {
                try {
                    service.exec("appops set ${getApplication<Application>().packageName} GET_USAGE_STATS allow")
                } catch (e: Exception) {
                    null
                }
            }
            if (usage.hasAccess()) {
                say(Msg.UsageGranted)
                refreshUsage()
            } else {
                say(Msg.UsageFailed)
            }
        }
    }

    fun createBackup() {
        viewModelScope.launch(Dispatchers.IO) {
            store.saveBackup(config.value, System.currentTimeMillis())
            backups.value = store.listBackups()
            say(Msg.BackupSaved)
        }
    }

    fun restoreBackup(info: BackupInfo) {
        edit { info.config }
        say(Msg.BackupRestored)
    }

    fun deleteBackup(info: BackupInfo) {
        viewModelScope.launch(Dispatchers.IO) {
            store.deleteBackup(info.name)
            backups.value = store.listBackups()
            say(Msg.BackupDeleted)
        }
    }

    fun backupText(info: BackupInfo): String = store.backupText(info.name) ?: BackupCodec.encode(info.config, info.createdAt)

    fun currentFlagsJson(): String = FlagJson.encode(Resolver.resolve(config.value))

    fun writeText(uri: Uri, text: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val resolver = getApplication<Application>().contentResolver
                resolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                    ?: throw java.io.IOException("No stream")
                say(Msg.Exported)
            } catch (e: Exception) {
                say(Msg.ExportFailed, e.message)
            }
        }
    }

    fun importFrom(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val resolver = getApplication<Application>().contentResolver
                val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: throw java.io.IOException("No stream")
                if (bytes.size > 1_048_576) throw IllegalArgumentException("File too large")
                val imported = BackupCodec.decode(String(bytes, Charsets.UTF_8))
                edit { imported }
                say(Msg.Imported)
            } catch (e: Exception) {
                say(Msg.ImportFailed, e.message)
            }
        }
    }

    fun setTheme(theme: ThemeChoice) = updateSettings { it.copy(theme = theme) }

    fun setMode(mode: ModeChoice) = updateSettings { it.copy(mode = mode) }

    fun setLang(lang: LangChoice) = updateSettings { it.copy(lang = lang) }

    fun setTarget(target: String) = updateSettings { it.copy(target = target) }

    fun setRefreshRate(rate: Int) {
        updateSettings { it.copy(refreshRate = rate) }
        viewModelScope.launch {
            when (val result = roblox.applyDisplay("fps" in config.value.tweaks, rate)) {
                ApplyResult.NeedShizuku -> say(Msg.NeedShizuku)
                is ApplyResult.Failed -> say(Msg.ApplyFailed, result.detail)
                is ApplyResult.Ok -> Unit
            }
        }
    }

    fun setAutoUpdate(enabled: Boolean) {
        updateSettings { it.copy(autoUpdate = enabled) }
        UpdateScheduler.schedule(getApplication(), enabled)
    }

    private fun updateSettings(transform: (Settings) -> Settings) {
        val next = transform(settings.value)
        settings.value = next
        store.saveSettings(next)
    }

    fun checkUpdates(manual: Boolean) {
        if (!Updater.configured()) {
            if (manual) say(Msg.UpdateNotConfigured)
            return
        }
        if (update.value is UpdateUi.Checking || update.value is UpdateUi.Downloading || update.value is UpdateUi.Installing) return
        viewModelScope.launch {
            update.value = UpdateUi.Checking
            try {
                val release = Updater.fetchLatest()
                store.lastUpdateCheck = System.currentTimeMillis()
                lastCheck.value = store.lastUpdateCheck
                if (release != null && Updater.isNewer(release)) {
                    store.pendingTag = release.tag
                    update.value = UpdateUi.Available(release)
                    if (manual || dismissedTag != release.tag) showUpdate.value = true
                } else {
                    store.pendingTag = ""
                    update.value = UpdateUi.Idle
                    if (manual) say(Msg.UpToDate)
                }
            } catch (e: Exception) {
                update.value = UpdateUi.Idle
                if (manual) say(Msg.UpdateFailed, e.message)
            }
        }
    }

    fun dismissUpdate() {
        val current = update.value
        if (current is UpdateUi.Available) dismissedTag = current.release.tag
        showUpdate.value = false
    }

    fun startUpdate() {
        val current = update.value as? UpdateUi.Available ?: return
        val release = current.release
        val asset = release.asset
        if (asset == null) {
            say(Msg.NoAsset)
            return
        }
        val app = getApplication<Application>()
        viewModelScope.launch {
            try {
                update.value = UpdateUi.Downloading(release, 0f)
                var last = 0f
                val file = Updater.download(app, asset) { progress ->
                    if (progress - last >= 0.01f || progress >= 1f) {
                        last = progress
                        update.value = UpdateUi.Downloading(release, progress)
                    }
                }
                update.value = UpdateUi.Installing(release)
                var result = Updater.installSilently(file)
                if (result !is InstallResult.Done) result = Updater.installWithSession(app, file)
                when (result) {
                    is InstallResult.Failed -> {
                        update.value = UpdateUi.Available(release)
                        say(Msg.UpdateFailed, result.detail)
                    }
                    else -> {
                        update.value = UpdateUi.Available(release)
                        showUpdate.value = false
                    }
                }
            } catch (e: Exception) {
                update.value = UpdateUi.Available(release)
                say(Msg.UpdateFailed, e.message)
            }
        }
    }

    fun shizukuReady(): Boolean = shizuku.value.phase == Phase.Ready
}
