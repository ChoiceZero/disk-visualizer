package dev.diskvisualizer

import dev.diskvisualizer.model.Node
import dev.diskvisualizer.scan.AppStorage
import dev.diskvisualizer.scan.AppUsage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppStorageTest {
    private fun app(pkg: String, code: Long, data: Long, cache: Long, externalCache: Long = 0) =
        AppUsage(pkg, pkg.substringAfterLast('.'), code, data, cache, externalCache)

    private fun sizes(n: Node) = n.children.associate { it.name to it.size }

    @Test
    fun addsAFolderPerAppAndFixesTheTotals() {
        val root = tree(mapOf("DCIM" to mapOf("a.jpg" to 1_000L)))
        AppStorage.addTo(root, listOf(app("com.example.chat", code = 100, data = 500, cache = 50)), shared = root)

        val apps = root.child(AppStorage.FOLDER_NAME)
        assertEquals("", apps.appPackage)
        val chat = apps.child("chat")
        assertEquals("com.example.chat", chat.appPackage)
        assertEquals(mapOf("App" to 100L, "Data" to 450L, "Cache" to 50L), sizes(chat))
        assertTrue(chat.children.all { it.isVirtual && it.extension == Node.APP_STORAGE })
        assertEquals(1_600L, root.size)
        assertEquals(1_600L, root.allocated)
        assertEquals(4, root.fileCount)
        // Largest first, like every folder.
        assertEquals(listOf("DCIM", AppStorage.FOLDER_NAME), root.children.map { it.name })
    }

    @Test
    fun leavesOutWhatTheScanAlreadyCountedInSharedStorage() {
        val root = tree(
            mapOf(
                "Android" to mapOf(
                    "data" to mapOf("com.example.chat" to mapOf("cache" to mapOf("c" to 30L), "f" to 70L)),
                    "media" to mapOf("com.example.chat" to mapOf("m" to 200L)),
                ),
            ),
        )
        // Data holds the 100 bytes of Android/data and 200 of Android/media; cache holds the 30 outside.
        AppStorage.addTo(root, listOf(app("com.example.chat", code = 10, data = 1_000, cache = 80, externalCache = 30)), root)

        val chat = root.child(AppStorage.FOLDER_NAME, "chat")
        assertEquals(mapOf("App" to 10L, "Data" to 650L, "Cache" to 50L), sizes(chat))
        assertEquals(300L + 710L, root.size)
    }

    @Test
    fun keepsExternalCacheWhenAndroidDataWasNotRead() {
        val root = tree(mapOf("Android" to mapOf("data" to mapOf<String, Any>())))
        root.child("Android", "data").unreadable = true
        AppStorage.addTo(root, listOf(app("com.example.chat", code = 0, data = 1_000, cache = 80, externalCache = 30)), root)

        assertEquals(mapOf("Data" to 920L, "Cache" to 80L), sizes(root.child(AppStorage.FOLDER_NAME, "chat")))
    }

    @Test
    fun skipsAppsWithoutStorageAndAddsNothingWithoutApps() {
        val root = tree(mapOf("a" to 5L))
        AppStorage.addTo(root, emptyList(), root)
        AppStorage.addTo(root, listOf(app("com.example.empty", 0, 0, 0)), root)
        assertNull(root.children.firstOrNull { it.name == AppStorage.FOLDER_NAME })
        assertEquals(5L, root.size)
    }

    @Test
    fun goesUnderTheRootOfACombinedScan() {
        val all = Node("/", null, isDirectory = true)
        val shared = tree(mapOf("Android" to mapOf("media" to mapOf("com.example.chat" to mapOf("m" to 40L)))), "storage/emulated/0", all)
        all.children = listOf(shared)
        all.aggregate()

        AppStorage.addTo(all, listOf(app("com.example.chat", code = 0, data = 100, cache = 0)), shared)

        assertEquals("/Installed apps", all.child(AppStorage.FOLDER_NAME).path)
        assertEquals(mapOf("Data" to 60L), sizes(all.child(AppStorage.FOLDER_NAME, "chat")))
        assertEquals(100L, all.size)
    }
}
