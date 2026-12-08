package dev.diskvisualizer.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.os.ParcelFileDescriptor
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.diskvisualizer.BuildConfig
import dev.diskvisualizer.scan.Entry
import dev.diskvisualizer.scan.EntryStream
import dev.diskvisualizer.scan.FileAccess
import dev.diskvisualizer.scan.LocalFiles
import rikka.shizuku.Shizuku
import java.io.BufferedInputStream
import java.io.DataInputStream

enum class ShizukuState {
    /** Shizuku is not installed or not running. */
    Unavailable,

    /** Running, and the user hasn't decided yet. */
    NeedsPermission,

    /** The user denied the permission for good; only the Shizuku app can grant it now. */
    Denied,

    /** Permitted; the list service is starting. */
    Connecting,

    /** Scans go through the list service and include Android/data and Android/obb. */
    Ready,
}

/**
 * Connects to Shizuku, when it runs, to scan the folders Android hides from apps. All callbacks
 * arrive on the main thread; [state] is observable from Compose.
 */
class ShizukuAccess(context: Context) {
    var state by mutableStateOf(ShizukuState.Unavailable)
        private set

    /** Reads and deletes through Shizuku while it is connected, otherwise null. */
    @Volatile
    var files: FileAccess? = null
        private set

    private var service: IListService? = null

    /** Grants the app usage access through the shell. Returns false when Shizuku isn't connected or it failed. */
    fun grantUsageAccess(packageName: String): Boolean = try {
        service?.grantUsageAccess(packageName) == true
    } catch (_: Exception) {
        false
    }

    /** True when Shizuku runs as root, which can read all of /data, not just what the shell can. */
    val isRoot: Boolean
        get() = try {
            Shizuku.getUid() == 0
        } catch (_: Exception) {
            false
        }

    private var bound = false

    private val args = Shizuku.UserServiceArgs(ComponentName(context.packageName, ListService::class.java.name))
        .daemon(false)
        .processNameSuffix("lister")
        .debuggable(BuildConfig.DEBUG)
        .version(BuildConfig.VERSION_CODE)

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            if (binder == null || !binder.pingBinder()) return
            val s = IListService.Stub.asInterface(binder)
            service = s
            files = ShizukuFiles(s)
            update()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            files = null
            service = null
            bound = false
            update()
        }
    }

    private val onBinderReceived = Shizuku.OnBinderReceivedListener { update() }
    private val onBinderDead = Shizuku.OnBinderDeadListener {
        files = null
        service = null
        bound = false
        update()
    }
    private val onPermissionResult = Shizuku.OnRequestPermissionResultListener { _, _ -> update() }

    init {
        Shizuku.addBinderReceivedListenerSticky(onBinderReceived)
        Shizuku.addBinderDeadListener(onBinderDead)
        Shizuku.addRequestPermissionResultListener(onPermissionResult)
    }

    /** Re-reads Shizuku's state, and starts the list service once permitted. */
    fun update() {
        state = when {
            !Shizuku.pingBinder() || Shizuku.isPreV11() -> ShizukuState.Unavailable
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED -> {
                if (!bound) {
                    bound = true
                    Shizuku.bindUserService(args, connection)
                }
                if (files != null) ShizukuState.Ready else ShizukuState.Connecting
            }
            Shizuku.shouldShowRequestPermissionRationale() -> ShizukuState.Denied
            else -> ShizukuState.NeedsPermission
        }
    }

    fun requestPermission() {
        if (Shizuku.pingBinder()) Shizuku.requestPermission(REQUEST_CODE)
    }

    fun close() {
        Shizuku.removeBinderReceivedListener(onBinderReceived)
        Shizuku.removeBinderDeadListener(onBinderDead)
        Shizuku.removeRequestPermissionResultListener(onPermissionResult)
        if (bound && Shizuku.pingBinder()) Shizuku.unbindUserService(args, connection, true)
        bound = false
        files = null
        service = null
    }

    private companion object {
        const val REQUEST_CODE = 1
    }
}

/**
 * Works through the Shizuku list service; falls back to the app's own access if Shizuku goes away
 * or a call fails.
 */
private class ShizukuFiles(private val service: IListService) : FileAccess {
    private val fallback = LocalFiles()

    override fun list(path: String): List<Entry>? = try {
        val pipe = service.list(path)
        DataInputStream(BufferedInputStream(ParcelFileDescriptor.AutoCloseInputStream(pipe))).use(EntryStream::read)
    } catch (_: Exception) {
        fallback.list(path)
    }

    override fun modified(path: String): Long? = try {
        service.modified(path).takeIf { it >= 0 }
    } catch (_: Exception) {
        fallback.modified(path)
    }

    override fun delete(path: String): Boolean = try {
        service.delete(path)
    } catch (_: Exception) {
        fallback.delete(path)
    }
}
