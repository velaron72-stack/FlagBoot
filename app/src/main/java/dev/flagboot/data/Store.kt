package dev.flagboot.data

import android.content.Context
import dev.flagboot.core.BackupCodec
import dev.flagboot.core.Config
import dev.flagboot.core.ConfigCodec
import dev.flagboot.core.Json
import java.io.File

enum class ThemeChoice { Graphite, Purple, Dynamic }

enum class ModeChoice { System, Light, Dark }

enum class LangChoice { System, En, Ru }

data class Settings(
    val theme: ThemeChoice = ThemeChoice.Purple,
    val mode: ModeChoice = ModeChoice.System,
    val lang: LangChoice = LangChoice.System,
    val target: String = "auto",
    val autoUpdate: Boolean = true,
    val refreshRate: Int = 0
)

data class AppliedState(val hash: Int = 0, val count: Int = 0, val at: Long = 0L)

data class BackupInfo(val name: String, val createdAt: Long, val flagCount: Int, val config: Config)

class Store(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("flagboot", Context.MODE_PRIVATE)
    private val backupDir = File(context.applicationContext.filesDir, "backups")

    fun loadConfig(): Config = try {
        prefs.getString("config", null)?.let { ConfigCodec.decode(it) } ?: Config()
    } catch (e: IllegalArgumentException) {
        Config()
    }

    fun saveConfig(config: Config) {
        prefs.edit().putString("config", ConfigCodec.encode(config)).apply()
    }

    fun loadSettings(): Settings = Settings(
        theme = enumOf(prefs.getString("theme", null), ThemeChoice.Purple),
        mode = enumOf(prefs.getString("mode", null), ModeChoice.System),
        lang = enumOf(prefs.getString("lang", null), LangChoice.System),
        target = prefs.getString("target", "auto") ?: "auto",
        autoUpdate = prefs.getBoolean("auto_update", true),
        refreshRate = prefs.getInt("refresh_rate", 0)
    )

    fun saveSettings(settings: Settings) {
        prefs.edit()
            .putString("theme", settings.theme.name)
            .putString("mode", settings.mode.name)
            .putString("lang", settings.lang.name)
            .putString("target", settings.target)
            .putBoolean("auto_update", settings.autoUpdate)
            .putInt("refresh_rate", settings.refreshRate)
            .apply()
    }

    fun loadApplied(): AppliedState = AppliedState(
        prefs.getInt("applied_hash", 0),
        prefs.getInt("applied_count", 0),
        prefs.getLong("applied_at", 0L)
    )

    fun saveApplied(state: AppliedState) {
        prefs.edit()
            .putInt("applied_hash", state.hash)
            .putInt("applied_count", state.count)
            .putLong("applied_at", state.at)
            .apply()
    }

    var lastUpdateCheck: Long
        get() = prefs.getLong("update_check", 0L)
        set(value) {
            prefs.edit().putLong("update_check", value).apply()
        }

    var notifiedTag: String
        get() = prefs.getString("notified_tag", "") ?: ""
        set(value) {
            prefs.edit().putString("notified_tag", value).apply()
        }

    var pendingTag: String
        get() = prefs.getString("pending_tag", "") ?: ""
        set(value) {
            prefs.edit().putString("pending_tag", value).apply()
        }

    fun loadUsage(): Map<Long, Long> {
        val raw = prefs.getString("usage", null) ?: return emptyMap()
        return try {
            val root = Json.parse(raw) as? Map<*, *> ?: return emptyMap()
            val result = HashMap<Long, Long>()
            for ((key, value) in root) {
                val day = (key as? String)?.toLongOrNull() ?: continue
                val millis = (value as? Number)?.toLong() ?: continue
                result[day] = millis
            }
            result
        } catch (e: Exception) {
            emptyMap()
        }
    }

    fun mergeUsage(fresh: Map<Long, Long>, windowStartDay: Long, today: Long): Map<Long, Long> {
        val merged = HashMap(loadUsage())
        for (day in windowStartDay..today) merged.remove(day)
        merged.putAll(fresh)
        val pruned = merged.filter { (day, millis) -> day >= today - 400 && millis > 0 }
        prefs.edit().putString("usage", Json.write(pruned.mapKeys { it.key.toString() })).apply()
        return pruned
    }

    fun listBackups(): List<BackupInfo> {
        val files = backupDir.listFiles { file -> file.isFile && file.name.endsWith(".json") } ?: return emptyList()
        return files.mapNotNull { file ->
            try {
                val text = file.readText()
                val config = BackupCodec.decode(text)
                val created = BackupCodec.createdAt(text) ?: file.lastModified()
                BackupInfo(file.name, created, dev.flagboot.core.Resolver.resolve(config).size, config)
            } catch (e: Exception) {
                null
            }
        }.sortedByDescending { it.createdAt }
    }

    fun saveBackup(config: Config, now: Long): String {
        backupDir.mkdirs()
        val name = "backup-$now.json"
        File(backupDir, name).writeText(BackupCodec.encode(config, now))
        val all = backupDir.listFiles { file -> file.name.endsWith(".json") }?.sortedByDescending { it.name } ?: emptyList()
        all.drop(30).forEach { it.delete() }
        return name
    }

    fun deleteBackup(name: String): Boolean {
        if (name.contains('/') || name.contains("..")) return false
        return File(backupDir, name).delete()
    }

    fun backupText(name: String): String? {
        if (name.contains('/') || name.contains("..")) return null
        val file = File(backupDir, name)
        return if (file.isFile) file.readText() else null
    }

    private inline fun <reified T : Enum<T>> enumOf(name: String?, fallback: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: fallback
}
