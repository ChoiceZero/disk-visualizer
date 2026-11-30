package dev.diskvisualizer

import dev.diskvisualizer.scan.Entry
import dev.diskvisualizer.scan.EntryStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream

class EntryStreamTest {
    private fun roundTrip(entries: List<Entry>?): List<Entry>? {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { EntryStream.write(it, entries) }
        return EntryStream.read(DataInputStream(ByteArrayInputStream(bytes.toByteArray())))
    }

    @Test
    fun entriesSurviveTheTrip() {
        val sent = listOf(
            Entry("com.example.game", isDirectory = true, size = 0, allocated = 0, modified = 1_700_000_000_000),
            Entry("main.42.obb", isDirectory = false, size = 3_000_000_000, allocated = 3_000_002_560, modified = 5),
            Entry("ünïcödé 📁.txt", isDirectory = false, size = 1, allocated = 4096, modified = 0),
        )
        val got = roundTrip(sent)!!
        assertEquals(sent.map { it.name }, got.map { it.name })
        assertEquals(sent.map { it.isDirectory }, got.map { it.isDirectory })
        assertEquals(sent.map { it.size }, got.map { it.size })
        assertEquals(sent.map { it.allocated }, got.map { it.allocated })
        assertEquals(sent.map { it.modified }, got.map { it.modified })
    }

    @Test
    fun emptyAndUnreadableFoldersStayDistinct() {
        assertEquals(emptyList<Entry>(), roundTrip(emptyList()))
        assertNull(roundTrip(null))
    }

    @Test
    fun hugeFoldersAreNotLimitedLikeABinderTransaction() {
        val sent = List(50_000) { Entry("file-$it-with-a-fairly-long-name.jpg", false, it.toLong(), 4096, 0) }
        assertEquals(50_000, roundTrip(sent)!!.size)
    }
}
