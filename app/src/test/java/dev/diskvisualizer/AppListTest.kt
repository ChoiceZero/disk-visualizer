package dev.diskvisualizer

import dev.diskvisualizer.analysis.AppEntry
import dev.diskvisualizer.analysis.AppFilter
import dev.diskvisualizer.analysis.AppSort
import dev.diskvisualizer.analysis.filterApps
import dev.diskvisualizer.scan.AppStorage
import dev.diskvisualizer.scan.AppUsage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class AppListTest {
    private val chat = AppEntry("com.example.chat", "Chat", system = false, appBytes = 100, dataBytes = 900, cacheBytes = 10)
    private val maps = AppEntry("com.example.maps", "maps", system = true, appBytes = 500, dataBytes = 100, cacheBytes = 300)
    private val camera = AppEntry("org.camera", "Camera", system = true, appBytes = 50, dataBytes = 0, cacheBytes = 0)
    private val all = listOf(camera, maps, chat)

    private fun names(apps: List<AppEntry>) = apps.map { it.label }

    @Test
    fun sortsBySizeLargestFirstAndByNameIgnoringCase() {
        assertEquals(listOf("Chat", "maps", "Camera"), names(filterApps(all, "", AppFilter.All, AppSort.Size)))
        assertEquals(listOf("Camera", "Chat", "maps"), names(filterApps(all, "", AppFilter.All, AppSort.Name)))
        assertEquals(listOf("maps", "Chat", "Camera"), names(filterApps(all, "", AppFilter.All, AppSort.Cache)))
        assertEquals(listOf("maps", "Chat", "Camera"), names(filterApps(all, "", AppFilter.All, AppSort.App)))
        assertEquals(listOf("Chat", "maps", "Camera"), names(filterApps(all, "", AppFilter.All, AppSort.Data)))
    }

    @Test
    fun filtersByKindAndByNameOrPackage() {
        assertEquals(listOf("Chat"), names(filterApps(all, "", AppFilter.User, AppSort.Size)))
        assertEquals(listOf("maps", "Camera"), names(filterApps(all, "", AppFilter.System, AppSort.Size)))
        assertEquals(listOf("Camera"), names(filterApps(all, " CAM ", AppFilter.All, AppSort.Size)))
        // Matches the package too, and combines with the kind.
        assertEquals(listOf("Chat", "maps"), names(filterApps(all, "example", AppFilter.All, AppSort.Size)))
        assertTrue(filterApps(all, "example", AppFilter.User, AppSort.Size).single() === chat)
    }

    @Test
    fun takesSettingsStyleSizesFromAndroidsReport() {
        val e = AppEntry.of(AppUsage("p", "P", appBytes = 10, dataBytes = 100, cacheBytes = 30, externalCacheBytes = 0, system = true))
        assertEquals(listOf(10L, 70L, 30L, 110L), listOf(e.appBytes, e.dataBytes, e.cacheBytes, e.totalBytes))
        assertTrue(e.system)
    }

    @Test
    fun readsTheAppsOfAScanFromItsTree() {
        val root = tree(mapOf("DCIM" to mapOf("a.jpg" to 1_000L)))
        val usages = listOf(
            AppUsage("com.example.chat", "Chat", 100, 500, 50, 0, system = false),
            AppUsage("com.example.maps", "Maps", 200, 0, 0, 0, system = true),
        )
        AppStorage.addTo(root, usages, shared = root)

        val apps = AppEntry.fromTree(root, usages).associateBy { it.packageName }
        val chat = apps.getValue("com.example.chat")
        assertEquals(listOf(100L, 450L, 50L), listOf(chat.appBytes, chat.dataBytes, chat.cacheBytes))
        assertSame(root.child(AppStorage.FOLDER_NAME, "Chat"), chat.node)
        assertTrue(apps.getValue("com.example.maps").system)
        assertEquals(emptyList<AppEntry>(), AppEntry.fromTree(tree(mapOf("a" to 1L)), usages))
    }
}
