package dev.diskvisualizer.shizuku

import android.os.ParcelFileDescriptor
import dev.diskvisualizer.scan.LocalFiles
import dev.diskvisualizer.scan.EntryStream
import java.io.BufferedOutputStream
import java.io.DataOutputStream
import java.io.IOException
import java.util.concurrent.Executors
import kotlin.system.exitProcess

/**
 * Lists and deletes on behalf of the app. Shizuku starts it in its own process as the shell user, which
 * can read Android/data and Android/obb; the app can't since Android 11, even with All files access.
 */
class ListService : IListService.Stub() {
    private val files = LocalFiles()

    // A pipe holds only 64 KB, so each listing is written on its own thread while the app reads it.
    private val writers = Executors.newCachedThreadPool { r -> Thread(r, "list-writer").apply { isDaemon = true } }

    override fun destroy() {
        exitProcess(0)
    }

    override fun list(path: String): ParcelFileDescriptor {
        val entries = files.list(path)
        val (read, write) = ParcelFileDescriptor.createPipe()
        writers.execute {
            try {
                DataOutputStream(BufferedOutputStream(ParcelFileDescriptor.AutoCloseOutputStream(write))).use {
                    EntryStream.write(it, entries)
                }
            } catch (_: IOException) {
                // The app stopped reading (scan cancelled or app gone).
            }
        }
        return read
    }

    override fun modified(path: String): Long = files.modified(path) ?: -1

    override fun delete(path: String): Boolean = files.delete(path)

    override fun grantUsageAccess(packageName: String): Boolean = try {
        ProcessBuilder("appops", "set", packageName, "GET_USAGE_STATS", "allow")
            .redirectErrorStream(true)
            .start()
            .waitFor() == 0
    } catch (_: Exception) {
        false
    }
}
