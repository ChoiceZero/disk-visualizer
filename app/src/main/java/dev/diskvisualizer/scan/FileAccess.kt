package dev.diskvisualizer.scan

import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import java.io.File

/**
 * Everything the app does to files besides measuring them. The app's own access can't see inside
 * Android/data and Android/obb, so these go through Shizuku when it is connected.
 */
interface FileAccess : DirectoryLister {
    /** Modification time in epoch milliseconds, or null when [path] doesn't exist (or can't be seen). */
    fun modified(path: String): Long?

    /** Deletes a file or a whole folder. Returns true when nothing is left. Symlinks are never followed. */
    fun delete(path: String): Boolean
}

/** Access with the app's own permissions (or, inside the Shizuku service, the shell user's). */
class LocalFiles : FileAccess {
    private val lister = AndroidLister()

    override fun list(path: String): List<Entry>? = lister.list(path)

    override fun modified(path: String): Long? = try {
        Os.lstat(path).st_mtime * 1000
    } catch (_: ErrnoException) {
        null
    }

    override fun delete(path: String): Boolean {
        val isDir = try {
            OsConstants.S_ISDIR(Os.lstat(path).st_mode)
        } catch (_: ErrnoException) {
            return true
        }
        val file = File(path)
        if (isDir) file.list()?.forEach { delete(Scanner.childPath(path, it)) }
        file.delete()
        return modified(path) == null
    }
}
