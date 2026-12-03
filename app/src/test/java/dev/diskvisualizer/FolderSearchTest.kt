package dev.diskvisualizer

import dev.diskvisualizer.analysis.FileQuery
import dev.diskvisualizer.analysis.FolderSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderSearchTest {
    private val root = tree(
        mapOf(
            "DCIM" to mapOf(
                "Camera" to mapOf("a.jpg" to 4_000L),
                "Screenshots" to mapOf("camera.png" to 1_000L),
            ),
            "Android" to mapOf(
                "media" to mapOf(
                    "com.whatsapp" to mapOf("WhatsApp" to mapOf("Media" to mapOf("v.mp4" to 9_000L))),
                ),
            ),
            "camera-backup" to mapOf("Camera" to mapOf("b.jpg" to 2_000L)),
        ),
    )

    private fun search(q: String) = FolderSearch.of(root, FileQuery(q))

    @Test
    fun matchesFolderNamesButNotFiles() {
        val s = search("camera")
        assertEquals(
            setOf(root.child("DCIM", "Camera"), root.child("camera-backup"), root.child("camera-backup", "Camera")),
            s.matches,
        )
    }

    @Test
    fun containingHoldsEveryFolderAboveAMatch() {
        val s = search("whatsapp")
        assertEquals(
            setOf(root.child("Android", "media", "com.whatsapp"), root.child("Android", "media", "com.whatsapp", "WhatsApp")),
            s.matches,
        )
        assertEquals(
            setOf(root, root.child("Android"), root.child("Android", "media"), root.child("Android", "media", "com.whatsapp")),
            s.containing,
        )
    }

    @Test
    fun wildcardsAndPathTerms() {
        assertEquals(setOf(root.child("camera-backup")), search("camera-*").matches)
        assertEquals(setOf(root.child("DCIM", "Camera")), search("/dcim/cam").matches)
    }

    @Test
    fun theRootNeverMatches() {
        assertTrue(search("root").isEmpty)
        assertTrue(search("root").containing.isEmpty())
    }
}
