package dev.flagboot.system

import android.content.ComponentName
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import dev.flagboot.BuildConfig
import dev.flagboot.IPrivileged
import dev.flagboot.PrivilegedService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import rikka.shizuku.Shizuku

enum class Phase { Unavailable, NoPermission, Connecting, Ready }

data class ShizukuState(val phase: Phase = Phase.Unavailable, val uid: Int = -1) {
    val isRoot: Boolean get() = uid == 0
}

object ShizukuBridge {
    private const val REQUEST_CODE = 4107

    private val mutableState = MutableStateFlow(ShizukuState())
    val state: StateFlow<ShizukuState> = mutableState.asStateFlow()

    @Volatile
    private var service: IPrivileged? = null
    private var started = false
    private var binding = false

    private val args by lazy {
        Shizuku.UserServiceArgs(ComponentName(BuildConfig.APPLICATION_ID, PrivilegedService::class.java.name))
            .processNameSuffix("priv")
            .tag("flagboot-priv")
            .version(BuildConfig.VERSION_CODE)
            .daemon(false)
            .debuggable(BuildConfig.DEBUG)
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            binding = false
            service = IPrivileged.Stub.asInterface(binder)
            publish()
        }

        override fun onServiceDisconnected(name: ComponentName) {
            service = null
            binding = false
            refresh()
        }
    }

    private val onReceived = Shizuku.OnBinderReceivedListener { refresh() }

    private val onDead = Shizuku.OnBinderDeadListener {
        service = null
        binding = false
        mutableState.value = ShizukuState(Phase.Unavailable)
    }

    private val onPermission = Shizuku.OnRequestPermissionResultListener { _, _ -> refresh() }

    fun start() {
        if (started) return
        started = true
        Shizuku.addBinderReceivedListenerSticky(onReceived)
        Shizuku.addBinderDeadListener(onDead)
        Shizuku.addRequestPermissionResultListener(onPermission)
        refresh()
    }

    fun refresh() {
        try {
            if (!Shizuku.pingBinder() || Shizuku.isPreV11()) {
                service = null
                mutableState.value = ShizukuState(Phase.Unavailable)
                return
            }
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                service = null
                mutableState.value = ShizukuState(Phase.NoPermission)
                return
            }
            if (service == null) {
                mutableState.value = ShizukuState(Phase.Connecting)
                bind()
            } else {
                publish()
            }
        } catch (e: Throwable) {
            service = null
            mutableState.value = ShizukuState(Phase.Unavailable)
        }
    }

    fun requestPermission() {
        try {
            if (!Shizuku.pingBinder() || Shizuku.isPreV11()) return
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                refresh()
                return
            }
            Shizuku.requestPermission(REQUEST_CODE)
        } catch (e: Throwable) {
            refresh()
        }
    }

    fun service(): IPrivileged? = service

    private fun bind() {
        if (binding) return
        binding = true
        try {
            Shizuku.bindUserService(args, connection)
        } catch (e: Throwable) {
            binding = false
            mutableState.value = ShizukuState(Phase.Unavailable)
        }
    }

    private fun publish() {
        val current = service
        if (current == null) {
            refresh()
            return
        }
        val uid = try {
            current.uid()
        } catch (e: Exception) {
            service = null
            mutableState.value = ShizukuState(Phase.Unavailable)
            return
        }
        mutableState.value = ShizukuState(Phase.Ready, uid)
    }
}
