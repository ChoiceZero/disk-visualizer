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
    /** For a combined scan: the folders measured side by side under one root at [path]. */
    val parts: List<String> = emptyList(),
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

    /**
     * Builds a [Volume] for any folder, using the numbers of the file system it lives on. Folders the
     * app can't stat itself (Android/data) borrow the numbers of the nearest parent it can.
     */
    fun statVolume(label: String, dir: File, removable: Boolean, isWholeVolume: Boolean = true): Volume? {
        var d: File? = dir
        while (d != null) {
            try {
                val fs = StatFs(d.path)
                return Volume(label, dir.path, fs.totalBytes, fs.availableBytes, removable, isWholeVolume)
            } catch (_: IllegalArgumentException) {
                d = d.parentFile
            }
        }
        return null
    }

    /**
     * Folders that only Shizuku can read: Android/data and Android/obb of every volume, the system
     * partitions (the usual ones and any other disk partition in [mounts], such as an OEM's), the
     * shell's scratch and ANR folders, and all of /data when Shizuku runs as root. Whether they
     * exist and are readable here is for the caller to check.
     */
    fun privilegedFolders(volumes: List<Volume>, root: Boolean, mounts: String? = readMounts()): List<Volume> {
        val out = ArrayList<Volume>()
        val many = volumes.size > 1
        for (v in volumes) {
            for (name in listOf("data", "obb")) {
                val label = if (many) "Android/$name · ${v.label}" else "Android/$name"
                statVolume(label, File(v.path, "Android/$name"), v.removable, isWholeVolume = false)?.let(out::add)
            }
        }
        val system = buildList {
            if (root) add("Data (root)" to "/data")
            add("System" to "/system")
            add("Vendor" to "/vendor")
            add("Product" to "/product")
            add("System extensions" to "/system_ext")
            add("ODM" to "/odm")
            add("System kernel modules" to "/system_dlkm")
            add("Vendor kernel modules" to "/vendor_dlkm")
            add("ODM kernel modules" to "/odm_dlkm")
            add("OEM" to "/oem")
            add("Cache" to "/cache")
            add("Metadata" to "/metadata")
            add("App not responding traces" to "/data/anr")
            add("Shell temporary files" to "/data/local/tmp")
        }
        val known = system.map { it.second }.toSet()
        // Other partitions this device mounts, such as an OEM's /my_product or /prism.
        val discovered = mounts?.let(::partitionMounts).orEmpty()
            .filter { d -> known.none { k -> d == k || d.startsWith("$k/") } }
            .map { it.substringAfterLast('/') to it }
        for ((label, path) in system + discovered) {
            statVolume(label, File(path), removable = false, isWholeVolume = false)?.let(out::add)
        }
        return out
    }

    private fun readMounts(): String? = try {
        File("/proc/self/mounts").readText()
    } catch (_: Exception) {
        null
    }

    /** File systems that hold files on a disk partition, as opposed to tmpfs, proc, fuse and the like. */
    private val DISK_FILESYSTEMS = setOf("ext2", "ext3", "ext4", "erofs", "f2fs", "squashfs", "btrfs", "xfs", "vfat", "exfat", "ntfs", "ntfs3")

    /** Folders under these are virtual, storage volumes listed elsewhere, or app data only root may read. */
    private val NOT_PARTITIONS = setOf(
        "/proc", "/sys", "/dev", "/mnt", "/storage", "/sdcard", "/apex", "/bootstrap-apex", "/data", "/data_mirror",
        "/linkerconfig", "/bionic", "/debug_ramdisk", "/second_stage_resources", "/postinstall",
    )

    /**
     * The disk partitions mounted directly under the root in a `/proc/mounts` listing, such as
     * /vendor or an OEM's /my_product, without the storage volumes, the data partition and the APEX
     * module images. Mounts deeper down (firmware, APEX modules) belong to one of these or to /system.
     */
    fun partitionMounts(mounts: String): List<String> {
        val points = mounts.lineSequence().mapNotNull { line ->
            val parts = line.trim().split(' ')
            if (parts.size < 3 || parts[2] !in DISK_FILESYSTEMS) return@mapNotNull null
            // Spaces and other special characters are octal escapes, such as \040.
            val path = parts[1].replace(Regex("\\\\([0-7]{3})")) { it.groupValues[1].toInt(8).toChar().toString() }
            path.takeIf { p -> p.length > 1 && p.lastIndexOf('/') == 0 && p !in NOT_PARTITIONS }
        }.toList()
        return points.distinct()
    }

    /**
     * One scan of every volume and every Shizuku folder together. Folders inside another one
     * (Android/data inside its volume, /data/local/tmp inside /data) are measured once, by the outer one.
     */
    fun everything(folders: List<Volume>, label: String = "Everything"): Volume {
        val parts = outermost(folders.map { it.path })
        val wholes = folders.filter { it.isWholeVolume && it.path in parts }
        return Volume(
            label = label,
            path = "/",
            totalBytes = wholes.sumOf { it.totalBytes },
            freeBytes = wholes.sumOf { it.freeBytes },
            removable = false,
            isWholeVolume = false,
            parts = parts,
        )
    }

    /** [paths] without duplicates and without those inside another of them, in their order. */
    fun outermost(paths: List<String>): List<String> {
        val clean = paths.map { it.trimEnd('/').ifEmpty { "/" } }.distinct()
        return clean.filter { p -> clean.none { q -> q != p && (q == "/" || p.startsWith("$q/")) } }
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
