package dev.flagboot.system

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import android.os.ParcelFileDescriptor
import dev.flagboot.BuildConfig
import dev.flagboot.MainActivity
import dev.flagboot.R
import dev.flagboot.core.Release
import dev.flagboot.core.ReleaseAsset
import dev.flagboot.core.ReleaseParser
import dev.flagboot.core.Versions
import dev.flagboot.data.Store
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface InstallResult {
    data object Done : InstallResult
    data object NeedsConfirmation : InstallResult
    data class Failed(val detail: String) : InstallResult
}

class NotFoundException : IOException("No release found. If the repository is private, make it public")

object Updater {
    val interval: Long = TimeUnit.HOURS.toMillis(24)

    fun configured(): Boolean = BuildConfig.UPDATE_REPO.matches(Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$"))

    suspend fun fetchLatest(): Release? = withContext(Dispatchers.IO) {
        check(configured()) { "Update repository is not configured" }
        val url = URL("https://api.github.com/repos/${BuildConfig.UPDATE_REPO}/releases/latest")
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 20_000
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            connection.setRequestProperty("User-Agent", "FlagBoot/${BuildConfig.VERSION_NAME}")
            when (val code = connection.responseCode) {
                200 -> ReleaseParser.parse(connection.inputStream.bufferedReader().use { it.readText() })
                404 -> throw NotFoundException()
                else -> throw IOException("HTTP $code")
            }
        } finally {
            connection.disconnect()
        }
    }

    fun isNewer(release: Release): Boolean = Versions.isNewer(release.version, BuildConfig.VERSION_NAME)

    suspend fun download(context: Context, asset: ReleaseAsset, onProgress: (Float) -> Unit): File =
        withContext(Dispatchers.IO) {
            if (!asset.url.startsWith("https://github.com/") && !asset.url.contains(".githubusercontent.com/")) {
                throw IOException("Untrusted download host")
            }
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val target = File(dir, "update.apk")
            val connection = URL(asset.url).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 15_000
                connection.readTimeout = 30_000
                connection.setRequestProperty("User-Agent", "FlagBoot/${BuildConfig.VERSION_NAME}")
                if (connection.responseCode != 200) throw IOException("HTTP ${connection.responseCode}")
                val total = connection.contentLengthLong.takeIf { it > 0 } ?: asset.size
                val digest = MessageDigest.getInstance("SHA-256")
                var done = 0L
                connection.inputStream.use { input ->
                    target.outputStream().use { output ->
                        val buffer = ByteArray(65536)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            done += read
                            if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                        }
                    }
                }
                if (asset.size > 0 && done != asset.size) throw IOException("Size mismatch")
                val actual = digest.digest().joinToString("") { "%02x".format(it) }
                if (asset.sha256 != null && asset.sha256 != actual) throw IOException("Checksum mismatch")
                val info = context.packageManager.getPackageArchiveInfo(target.absolutePath, 0)
                if (info == null || info.packageName != context.packageName) throw IOException("Wrong package")
                target
            } catch (e: Exception) {
                target.delete()
                throw e
            } finally {
                connection.disconnect()
            }
        }

    suspend fun installSilently(file: File): InstallResult = withContext(Dispatchers.IO) {
        val service = ShizukuBridge.service() ?: return@withContext InstallResult.NeedsConfirmation
        try {
            val output = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                service.installApk(pfd, file.length())
            }
            if (output.contains("Success")) InstallResult.Done else InstallResult.Failed(output.trim())
        } catch (e: Exception) {
            InstallResult.Failed(e.message ?: e.toString())
        }
    }

    suspend fun installWithSession(context: Context, file: File): InstallResult = withContext(Dispatchers.IO) {
        try {
            val installer = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            params.setSize(file.length())
            val id = installer.createSession(params)
            installer.openSession(id).use { session ->
                file.inputStream().use { input ->
                    session.openWrite("update", 0, file.length()).use { out ->
                        input.copyTo(out)
                        session.fsync(out)
                    }
                }
                val intent = Intent(context, InstallReceiver::class.java).setPackage(context.packageName)
                val pending = PendingIntent.getBroadcast(
                    context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                )
                session.commit(pending.intentSender)
            }
            InstallResult.NeedsConfirmation
        } catch (e: Exception) {
            InstallResult.Failed(e.message ?: e.toString())
        }
    }
}

class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1) != PackageInstaller.STATUS_PENDING_USER_ACTION) return
        val confirm = if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_INTENT)
        } ?: return
        confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(confirm)
    }
}

object Notifier {
    private const val CHANNEL = "updates"
    private const val NOTIFICATION_ID = 7001

    fun notifyUpdate(context: Context, release: Release) {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val lang = java.util.Locale.getDefault().language
        val channelName = if (lang == "ru") "Обновления" else "Updates"
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, channelName, NotificationManager.IMPORTANCE_DEFAULT)
        )
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val shown = release.version.removePrefix("v")
        val title = if (lang == "ru") "Доступно обновление $shown" else "Update $shown available"
        val text = "${BuildConfig.VERSION_NAME} → $shown"
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }
}

object UpdateScheduler {
    private const val JOB_ID = 4201

    fun schedule(context: Context, enabled: Boolean) {
        val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
        if (!enabled || !Updater.configured()) {
            scheduler.cancel(JOB_ID)
            return
        }
        val existing = scheduler.getPendingJob(JOB_ID)
        if (existing != null && existing.intervalMillis == Updater.interval) return
        val job = JobInfo.Builder(JOB_ID, ComponentName(context, UpdateJobService::class.java))
            .setPeriodic(Updater.interval)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPersisted(true)
            .build()
        scheduler.schedule(job)
    }
}

class UpdateJobService : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var running: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        running = scope.launch {
            var retry = false
            try {
                val store = Store(applicationContext)
                val release = Updater.fetchLatest()
                store.lastUpdateCheck = System.currentTimeMillis()
                if (release != null && Updater.isNewer(release)) {
                    store.pendingTag = release.tag
                    if (store.notifiedTag != release.tag) {
                        Notifier.notifyUpdate(applicationContext, release)
                        store.notifiedTag = release.tag
                    }
                } else {
                    store.pendingTag = ""
                }
            } catch (e: NotFoundException) {
                retry = false
            } catch (e: Exception) {
                retry = true
            }
            jobFinished(params, retry)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        running?.cancel()
        return true
    }

    override fun onDestroy() {
        scope.coroutineContext[Job]?.cancel()
        super.onDestroy()
    }
}
