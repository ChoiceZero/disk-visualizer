package dev.diskvisualizer.analysis

import dev.diskvisualizer.R

import androidx.annotation.StringRes

import dev.diskvisualizer.model.Node
import dev.diskvisualizer.scan.AppStorage
import dev.diskvisualizer.scan.AppUsage

/** One installed app in the Apps views, with the storage it takes. */
class AppEntry(
    val packageName: String,
    val label: String,
    /** Preinstalled with the system (updated or not), as opposed to installed by the user. */
    val system: Boolean,
    val appBytes: Long,
    /** Data without the cache. */
    val dataBytes: Long,
    val cacheBytes: Long,
    /** The app's folder in a scan's tree, or null outside a scan. */
    val node: Node? = null,
) {
    val totalBytes: Long get() = appBytes + dataBytes + cacheBytes

    companion object {
        /** Everything Android reports for the app, as Settings shows it. */
        fun of(usage: AppUsage) = AppEntry(
            packageName = usage.packageName,
            label = usage.label,
            system = usage.system,
            appBytes = usage.appBytes,
            dataBytes = (usage.dataBytes - usage.cacheBytes).coerceAtLeast(0),
            cacheBytes = usage.cacheBytes,
        )

        /**
         * The apps of a scan's [AppStorage.FOLDER_NAME] folder, sized as the tree shows them (without what the
         * scan already counted in shared storage). [usages] tells system apps apart. Empty when the tree has none.
         */
        fun fromTree(root: Node, usages: List<AppUsage>): List<AppEntry> {
            val folder = root.children.firstOrNull { it.appPackage == "" } ?: return emptyList()
            val system = usages.associate { it.packageName to it.system }
            return folder.children.mapNotNull { app ->
                val pkg = app.appPackage ?: return@mapNotNull null
                fun part(name: String) = app.children.firstOrNull { it.name == name }?.size ?: 0
                AppEntry(pkg, app.name, system[pkg] ?: false, part("App"), part("Data"), part("Cache"), app)
            }
        }
    }
}

enum class AppFilter(@StringRes val label: Int) {
    All(R.string.filter_all),
    User(R.string.filter_installed),
    System(R.string.filter_system),
}

/** [label] names the sort on its button, [menu] the same in a "Sort by …" menu. */
enum class AppSort(@StringRes val label: Int, @StringRes val menu: Int) {
    Size(R.string.sort_size, R.string.sort_by_size),
    Name(R.string.sort_name, R.string.sort_by_name),
    Data(R.string.sort_data, R.string.sort_by_data),
    Cache(R.string.sort_cache, R.string.sort_by_cache),
    App(R.string.sort_app, R.string.sort_by_app),
}

/**
 * The apps to show: those whose name or package contains [query] (ignoring case) and that pass [filter],
 * in [sort] order (largest first for sizes, A to Z for names).
 */
fun filterApps(apps: List<AppEntry>, query: String, filter: AppFilter, sort: AppSort): List<AppEntry> {
    val q = query.trim()
    val shown = apps.filter { a ->
        val kind = when (filter) {
            AppFilter.All -> true
            AppFilter.User -> !a.system
            AppFilter.System -> a.system
        }
        kind && (q.isEmpty() || a.label.contains(q, ignoreCase = true) || a.packageName.contains(q, ignoreCase = true))
    }
    val byName = compareBy<AppEntry, String>(String.CASE_INSENSITIVE_ORDER) { it.label }.thenBy { it.packageName }
    val order = when (sort) {
        AppSort.Size -> compareByDescending<AppEntry> { it.totalBytes }.then(byName)
        AppSort.Name -> byName
        AppSort.Data -> compareByDescending<AppEntry> { it.dataBytes }.then(byName)
        AppSort.Cache -> compareByDescending<AppEntry> { it.cacheBytes }.then(byName)
        AppSort.App -> compareByDescending<AppEntry> { it.appBytes }.then(byName)
    }
    return shown.sortedWith(order)
}
