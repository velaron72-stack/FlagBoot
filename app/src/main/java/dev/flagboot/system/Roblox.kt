package dev.flagboot.system

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Icon
import dev.flagboot.IPrivileged
import dev.flagboot.LaunchActivity
import dev.flagboot.R
import dev.flagboot.core.FlagJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface ApplyResult {
    data object NeedShizuku : ApplyResult
    data class Ok(val restarted: Boolean) : ApplyResult
    data class Failed(val detail: String) : ApplyResult
}

class Roblox(private val context: Context) {
    companion object {
        const val SHARED_PATH = "/data/local/tmp/ClientAppSettings.json"
        const val FPS_PROP = "debug.graphics.game_default_frame_rate.disabled"
        const val REFRESH_BACKUP = "/data/local/tmp/flagboot_refresh.bak"
        val PACKAGES = listOf("com.roblox.client", "com.roblox.client.vnggames")

        fun appDataPath(pkg: String) = "/data/data/$pkg/files/exe/ClientSettings/ClientAppSettings.json"
    }

    fun installed(): List<String> = PACKAGES.filter { isInstalled(it) }

    fun isInstalled(pkg: String): Boolean = try {
        context.packageManager.getPackageInfo(pkg, 0)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }

    fun resolve(preference: String): String? {
        val installed = installed()
        return if (preference != "auto" && preference in installed) preference else installed.firstOrNull()
    }

    fun launch(pkg: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            false
        }
    }

    suspend fun applyDisplay(unlockFps: Boolean, refreshRate: Int): ApplyResult = withContext(Dispatchers.IO) {
        val service = ShizukuBridge.service() ?: return@withContext ApplyResult.NeedShizuku
        try {
            display(service, unlockFps, refreshRate)
            ApplyResult.Ok(false)
        } catch (e: Exception) {
            ApplyResult.Failed(e.message ?: e.toString())
        }
    }

    private fun display(service: IPrivileged, unlockFps: Boolean, refreshRate: Int) {
        service.exec("setprop $FPS_PROP ${if (unlockFps) "true" else "false"}")
        if (refreshRate > 0) {
            service.exec(
                "[ -e $REFRESH_BACKUP ] || echo \"\$(settings get system peak_refresh_rate) " +
                    "\$(settings get system min_refresh_rate)\" > $REFRESH_BACKUP; " +
                    "settings put system peak_refresh_rate $refreshRate; " +
                    "settings put system min_refresh_rate $refreshRate"
            )
        } else {
            service.exec(
                "if [ -e $REFRESH_BACKUP ]; then set -- \$(cat $REFRESH_BACKUP); " +
                    "if [ \"\$1\" = null ]; then settings delete system peak_refresh_rate; " +
                    "else settings put system peak_refresh_rate \"\$1\"; fi; " +
                    "if [ \"\$2\" = null ]; then settings delete system min_refresh_rate; " +
                    "else settings put system min_refresh_rate \"\$2\"; fi; " +
                    "rm -f $REFRESH_BACKUP; fi"
            )
        }
    }

    suspend fun apply(
        flags: Map<String, String>,
        restartPkg: String?,
        unlockFps: Boolean = false,
        refreshRate: Int = 0
    ): ApplyResult = withContext(Dispatchers.IO) {
        val service = ShizukuBridge.service() ?: return@withContext ApplyResult.NeedShizuku
        try {
            if (flags.isEmpty()) {
                service.exec("rm -f $SHARED_PATH")
                if (service.uid() == 0) PACKAGES.forEach { service.exec("rm -f ${appDataPath(it)}") }
            } else {
                val json = FlagJson.encode(flags)
                val error = service.writeFile(SHARED_PATH, json)
                if (!error.isNullOrEmpty()) return@withContext ApplyResult.Failed(error)
                val back = service.readFile(SHARED_PATH)
                if (back == null || !FlagJson.sameFlags(back, json)) {
                    return@withContext ApplyResult.Failed("verify")
                }
                if (service.uid() == 0) mirror(service, json)
            }
            display(service, unlockFps, refreshRate)
            if (restartPkg != null) restart(service, restartPkg)
            ApplyResult.Ok(restartPkg != null)
        } catch (e: Exception) {
            ApplyResult.Failed(e.message ?: e.toString())
        }
    }

    private fun mirror(service: IPrivileged, json: String) {
        for (pkg in installed()) {
            val path = appDataPath(pkg)
            if (service.exec("test -d /data/data/$pkg/files").startsWith("0").not()) continue
            service.writeFile(path, json)
            service.exec(
                "U=\$(stat -c %u /data/data/$pkg); chown -R \$U:\$U /data/data/$pkg/files/exe; " +
                    "chmod 755 /data/data/$pkg/files/exe/ClientSettings; chmod 644 $path; " +
                    "restorecon -R /data/data/$pkg/files/exe"
            )
        }
    }

    private fun restart(service: IPrivileged, pkg: String) {
        service.exec("am force-stop $pkg")
        service.exec(
            "C=\$(cmd package resolve-activity --brief -c android.intent.category.LAUNCHER $pkg | tail -n 1); " +
                "am start -n \"\$C\" >/dev/null 2>&1 || monkey -p $pkg -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1"
        )
    }

    fun pinShortcut(pkg: String, label: String): Boolean {
        val manager = context.getSystemService(ShortcutManager::class.java) ?: return false
        if (!manager.isRequestPinShortcutSupported) return false
        val icon = try {
            Icon.createWithBitmap(bitmapOf(context.packageManager.getApplicationIcon(pkg)))
        } catch (e: Exception) {
            Icon.createWithResource(context, R.mipmap.ic_launcher)
        }
        val intent = Intent(context, LaunchActivity::class.java).setAction(Intent.ACTION_VIEW)
        val info = ShortcutInfo.Builder(context, "roblox_$pkg")
            .setShortLabel(label)
            .setIcon(icon)
            .setIntent(intent)
            .build()
        return manager.requestPinShortcut(info, null)
    }

    private fun bitmapOf(drawable: android.graphics.drawable.Drawable): Bitmap {
        val size = 192
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, size, size)
        drawable.draw(canvas)
        return bitmap
    }
}
