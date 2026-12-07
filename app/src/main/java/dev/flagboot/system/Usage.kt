package dev.flagboot.system

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process
import dev.flagboot.core.DayBuckets
import java.time.LocalDate
import java.time.ZoneId

class UsageTracker(private val context: Context) {
    fun hasAccess(): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = if (Build.VERSION.SDK_INT >= 29) {
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    @Suppress("DEPRECATION")
    fun collect(packages: List<String>, days: Int): Map<Long, Long> {
        val manager = context.getSystemService(UsageStatsManager::class.java) ?: return emptyMap()
        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis()
        val start = LocalDate.now(zone).minusDays(days - 1L).atStartOfDay(zone).toInstant().toEpochMilli()
        val events = manager.queryEvents(start, now) ?: return emptyMap()
        val event = UsageEvents.Event()
        val buckets = HashMap<Long, Long>()
        val open = HashMap<String, Long>()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            if (pkg !in packages) continue
            when (event.eventType) {
                UsageEvents.Event.MOVE_TO_FOREGROUND -> if (!open.containsKey(pkg)) open[pkg] = event.timeStamp
                UsageEvents.Event.MOVE_TO_BACKGROUND -> open.remove(pkg)?.let {
                    DayBuckets.add(buckets, it, event.timeStamp, zone)
                }
            }
        }
        for (opened in open.values) DayBuckets.add(buckets, opened, now, zone)
        return buckets
    }
}
