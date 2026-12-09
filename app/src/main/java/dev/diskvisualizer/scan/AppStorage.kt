package dev.diskvisualizer.scan

import android.Manifest
import android.app.AppOpsManager
import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.os.storage.StorageManager
import dev.diskvisualizer.model.Node

/** The storage of one installed app, in bytes, as Android's StorageStatsManager reports it. */
class AppUsage(
    val packageName: String,
    val label: String,
    /** APKs, compiled code and native libraries. */
    val appBytes: Long,
    /** Everything the app stores, its caches and its folders in shared storage included. */
    val dataBytes: Long,
    /** The part of [dataBytes] that is cache, inside and outside shared storage. */
    val cacheBytes: Long,
    /** The part of [cacheBytes] in shared storage (Android/data/<package>/cache), on Android 12+; 0 before. */
    val externalCacheBytes: Long,
    /** Preinstalled with the system, updated or not. */
    val system: Boolean = false,
)

/**
 * Installed apps keep most of their bytes in /data/app and /data/data, which no app can list. Android
 * reports each app's totals through StorageStatsManager to apps with usage access, so the scan of
 * internal storage can show them as an extra folder of virtual nodes.
 */
object AppStorage {
    const val FOLDER_NAME = "Installed apps"

    /** True when the app may read other apps' storage totals (usage access). */
    fun hasAccess(context: Context): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java)
        val mode = if (Build.VERSION.SDK_INT >= 29) {
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return if (mode == AppOpsManager.MODE_DEFAULT) {
            context.checkSelfPermission(Manifest.permission.PACKAGE_USAGE_STATS) == PackageManager.PERMISSION_GRANTED
        } else {
            mode == AppOpsManager.MODE_ALLOWED
        }
    }

    /** The storage of every app installed on internal storage for this user. Empty without usage access. */
    fun query(context: Context): List<AppUsage> {
        if (!hasAccess(context)) return emptyList()
        val pm = context.packageManager
        val stats = context.getSystemService(StorageStatsManager::class.java)
        val user = Process.myUserHandle()
        val apps: List<ApplicationInfo> = if (Build.VERSION.SDK_INT >= 33) {
            pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getInstalledApplications(0)
        }
        return apps.filter { it.storageUuid == StorageManager.UUID_DEFAULT }.mapNotNull { info ->
            try {
                val s = stats.queryStatsForPackage(info.storageUuid, info.packageName, user)
                AppUsage(
                    packageName = info.packageName,
                    label = info.loadLabel(pm).toString(),
                    appBytes = s.appBytes,
                    dataBytes = s.dataBytes,
                    cacheBytes = s.cacheBytes,
                    externalCacheBytes = if (Build.VERSION.SDK_INT >= 31) s.externalCacheBytes else 0,
                    system = info.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0,
                )
            } catch (_: Exception) {
                null // Uninstalled meanwhile, or access revoked.
            }
        }
    }

    /**
     * Adds a [FOLDER_NAME] folder to [parent] with one folder per app and up to three virtual files in
     * each: App (code), Data and Cache. [shared] is the scanned primary shared storage, if the tree
     * holds it: an app's Android/data and Android/media folders found there are already counted, so
     * they are left out of its Data and Cache. Fixes the totals of [parent] and its ancestors.
     */
    fun addTo(parent: Node, apps: List<AppUsage>, shared: Node?) {
        if (apps.isEmpty()) return
        val folder = Node(FOLDER_NAME, parent, isDirectory = true).apply { appPackage = "" }
        folder.children = apps.mapNotNull { app -> appNode(folder, app, shared) }
        if (folder.children.isEmpty()) return
        folder.aggregate()
        parent.children = parent.children + folder
        var n: Node? = parent
        while (n != null) {
            n.aggregate()
            n = n.parent
        }
    }

    private fun appNode(folder: Node, app: AppUsage, shared: Node?): Node? {
        val dataInShared = scannedSize(shared, "data", app.packageName)
        val mediaInShared = scannedSize(shared, "media", app.packageName)
        val data = (app.dataBytes - dataInShared - mediaInShared).coerceAtLeast(0)
        // External cache lives in Android/data/<package>/cache: drop it with the rest of that folder.
        val externalCache = if (dataInShared > 0) app.externalCacheBytes else 0
        val cache = (app.cacheBytes - externalCache).coerceIn(0, data)
        val node = Node(app.label, folder, isDirectory = true).apply { appPackage = app.packageName }
        node.children = listOf("App" to app.appBytes, "Data" to data - cache, "Cache" to cache)
            .filter { it.second > 0 }
            .map { (name, bytes) ->
                Node(name, node, isDirectory = false).apply {
                    appPackage = app.packageName
                    size = bytes
                    allocated = bytes
                    fileCount = 1
                }
            }
        if (node.children.isEmpty()) return null
        node.aggregate()
        return node
    }

    /** Bytes on disk of Android/[kind]/[packageName] in [shared], or 0 when the scan didn't read it. */
    private fun scannedSize(shared: Node?, kind: String, packageName: String): Long {
        val android = shared?.children?.firstOrNull { it.isDirectory && it.name == "Android" } ?: return 0
        val dir = android.children.firstOrNull { it.isDirectory && it.name == kind } ?: return 0
        return dir.children.firstOrNull { it.isDirectory && it.name == packageName }?.allocated ?: 0
    }
}
