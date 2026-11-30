package dev.diskvisualizer.scan

import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import java.io.File

/**
 * Lists with one lstat per entry, which gives the real on-disk size (st_blocks) and never follows
 * symlinks.
 */
class AndroidLister : DirectoryLister {
    override fun list(path: String): List<Entry>? {
        val names = File(path).list() ?: return null
        val out = ArrayList<Entry>(names.size)
        for (name in names) {
            val st = try {
                Os.lstat(Scanner.childPath(path, name))
            } catch (_: ErrnoException) {
                continue
            }
            val isDir = OsConstants.S_ISDIR(st.st_mode)
            out += Entry(
                name = name,
                isDirectory = isDir,
                size = if (isDir) 0 else st.st_size,
                allocated = if (isDir) 0 else st.st_blocks * 512,
                modified = st.st_mtime * 1000,
            )
        }
        return out
    }
}
