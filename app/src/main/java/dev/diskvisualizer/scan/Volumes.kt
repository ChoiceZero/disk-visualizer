package dev.diskvisualizer.scan

import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import java.io.File

/** A storage volume the user can scan. */
data class Volume(
    val label: String,
    val path: String,
    val totalBytes: Long,
    val freeBytes: Long,
    val removable: Boolean,
    /** False for a single folder: the space numbers then describe the volume it lives on. */
    val isWholeVolume: Boolean = true,
) {
    val usedBytes get() = totalBytes - freeBytes
}

object Volumes {
    fun list(context: Context): List<Volume> {
        val sm = context.getSystemService(StorageManager::class.java)
        val found = LinkedHashMap<String, Volume>()
        for (v in sm.storageVolumes) {
            if (v.state != Environment.MEDIA_MOUNTED && v.state != Environment.MEDIA_MOUNTED_READ_ONLY) continue
            val dir = volumeDir(context, v) ?: continue
            if (dir.path in found) continue
            statVolume(v.getDescription(context), dir, v.isRemovable)?.let { found[dir.path] = it }
        }
        if (found.isEmpty()) {
            @Suppress("DEPRECATION")
            val dir = Environment.getExternalStorageDirectory()
            statVolume("Internal storage", dir, false)?.let { found[dir.path] = it }
        }
        return found.values.toList()
    }

    /** Builds a [Volume] for any folder, using the numbers of the file system it lives on. */
    fun statVolume(label: String, dir: File, removable: Boolean, isWholeVolume: Boolean = true): Volume? = try {
        val fs = StatFs(dir.path)
        Volume(label, dir.path, fs.totalBytes, fs.availableBytes, removable, isWholeVolume)
    } catch (_: IllegalArgumentException) {
        null
    }

    private fun volumeDir(context: Context, v: android.os.storage.StorageVolume): File? {
        if (Build.VERSION.SDK_INT >= 30) return v.directory
        // Before Android 11 there is no public accessor: find the volume through the app's own
        // folder on it (<volume>/Android/data/<package>/files).
        @Suppress("DEPRECATION")
        if (v.isPrimary) return Environment.getExternalStorageDirectory()
        val uuid = v.uuid ?: return null
        return context.getExternalFilesDirs(null)
            .filterNotNull()
            .map { File(it.path.substringBefore("/Android/data/")) }
            .firstOrNull { it.name == uuid }
    }
}
