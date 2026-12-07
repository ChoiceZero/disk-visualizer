package dev.diskvisualizer

import dev.diskvisualizer.analysis.Analysis
import dev.diskvisualizer.analysis.FileQuery
import dev.diskvisualizer.analysis.spliceNode
import dev.diskvisualizer.analysis.writeCsv
import dev.diskvisualizer.scan.NioLister
import dev.diskvisualizer.scan.ScanProgress
import dev.diskvisualizer.scan.Scanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.StringWriter
import java.nio.file.Files
import java.util.concurrent.CancellationException

class ScannerTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private fun write(path: String, bytes: Int): File =
        File(tmp.root, path).apply { parentFile!!.mkdirs(); writeBytes(ByteArray(bytes)) }

    private fun sampleTree(): File {
        write("DCIM/Camera/a.jpg", 5000)
        write("DCIM/Camera/b.JPG", 3000)
        write("Music/song.mp3", 2000)
        write("Download/archive.tar.gz", 1500)
        write("README", 100)
        File(tmp.root, "Empty").mkdirs()
        return tmp.root
    }

    @Test
    fun scanComputesFolderTotalsAndSortsBySize() {
        val root = Scanner(NioLister()).scan(sampleTree().path)
        assertEquals(11_600L, root.size)
        assertEquals(5, root.fileCount)
        assertEquals(5, root.folderCount) // DCIM, Camera, Music, Download, Empty
        assertEquals(listOf("DCIM", "Music", "Download", "README", "Empty"), root.children.map { it.name })
        val camera = root.child("DCIM", "Camera")
        assertEquals(8_000L, camera.size)
        assertEquals(File(tmp.root, "DCIM/Camera").path, camera.path)
        assertTrue(camera.allocated >= camera.size)
    }

    @Test
    fun progressCountsEverything() {
        val progress = ScanProgress()
        Scanner(NioLister()).scan(sampleTree().path, progress)
        assertEquals(5L, progress.files.get())
        assertEquals(5L, progress.folders.get())
        assertEquals(11_600L, progress.bytes.get())
    }

    @Test(expected = CancellationException::class)
    fun cancelledScanThrows() {
        val progress = ScanProgress().apply { cancelled = true }
        Scanner(NioLister()).scan(sampleTree().path, progress)
    }

    @Test
    fun symlinksAreNotFollowed() {
        val dir = sampleTree()
        Files.createSymbolicLink(File(dir, "loop").toPath(), dir.toPath())
        val root = Scanner(NioLister()).scan(dir.path)
        val link = root.child("loop")
        assertFalse(link.isDirectory)
        assertEquals(5, root.folderCount)
    }

    @Test
    fun deepTreesScanInParallelWithoutLosingAnything() {
        repeat(40) { i -> repeat(25) { j -> write("d$i/s$j/f.bin", 10) } }
        val root = Scanner(NioLister(), parallelism = 8).scan(tmp.root.path)
        assertEquals(1000, root.fileCount)
        assertEquals(10_000L, root.size)
        assertEquals(40 + 40 * 25, root.folderCount)
    }

    @Test
    fun analysisGroupsByExtensionCaseInsensitively() {
        val root = Scanner(NioLister()).scan(sampleTree().path)
        val a = Analysis.of(root)
        val jpg = a.extensions.first()
        assertEquals("jpg", jpg.extension)
        assertEquals(8_000L, jpg.size)
        assertEquals(2, jpg.count)
        assertEquals(listOf("a.jpg", "b.JPG", "song.mp3", "archive.tar.gz", "README"), a.files.map { it.name })
        assertEquals("", a.extensions.last().extension)
        assertEquals(Analysis.NO_EXTENSION_COLOR, a.colorOf(""))
        assertEquals(Analysis.PALETTE[0], a.colorOf("jpg"))
    }

    @Test
    fun queriesMatchWildcardsSubstringsAndPaths() {
        val root = Scanner(NioLister()).scan(sampleTree().path)
        val files = Analysis.of(root).files
        fun names(q: String) = files.filter { FileQuery(q).matches(it) }.map { it.name }
        assertEquals(listOf("a.jpg", "b.JPG"), names("*.jpg"))
        assertEquals(listOf("song.mp3"), names("SONG"))
        assertEquals(listOf("archive.tar.gz"), names("*.gz arch"))
        assertEquals(listOf("a.jpg", "b.JPG"), names("/camera/"))
        assertEquals(listOf("README"), names("READ?E"))
        assertTrue(FileQuery("   ").isEmpty)
    }

    @Test
    fun spliceRemovesAndReplacesSubtreesAndFixesTotals() {
        val dir = sampleTree()
        val scanner = Scanner(NioLister())
        val root = scanner.scan(dir.path)
        val music = root.child("Music")
        spliceNode(music, null)
        assertEquals(9_600L, root.size)
        assertEquals(4, root.fileCount)
        assertEquals(4, root.folderCount)

        write("DCIM/Camera/c.jpg", 10_000)
        val camera = root.child("DCIM", "Camera")
        spliceNode(camera, scanner.scan(File(dir, "DCIM/Camera").path, name = "Camera", parent = camera.parent))
        assertEquals(18_000L, root.child("DCIM").size)
        assertEquals(19_600L, root.size)
        assertEquals("c.jpg", root.child("DCIM", "Camera").children.first().name)
    }

    @Test
    fun csvHasOneRowPerItemAndEscapesNames() {
        write("odd, \"name\".txt", 7)
        val root = Scanner(NioLister()).scan(tmp.root.path)
        val out = StringWriter()
        val rows = writeCsv(root, out)
        val lines = out.toString().trim().lines()
        assertEquals(2, rows)
        assertEquals("Path,Type,Size,Allocated,Modified,Files,Folders", lines[0])
        assertTrue(lines[2], lines[2].startsWith("\"${tmp.root.path}/odd, \"\"name\"\".txt\",File,7,"))
        assertTrue(lines[2], Regex(",\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2},1,0$").containsMatchIn(lines[2]))
    }

    @Test
    fun scanAllPutsFoldersUnderOneRootWithRealPaths() {
        write("a/x.bin", 1000)
        write("b/c/y.bin", 300)
        val a = File(tmp.root, "a").path
        val c = File(tmp.root, "b/c").path
        val progress = ScanProgress()
        val root = Scanner(NioLister()).scanAll(listOf(a, c), progress)
        assertEquals("/", root.path)
        assertEquals(1_300L, root.size)
        assertEquals(2, root.fileCount)
        assertEquals(listOf(a, c), root.children.map { it.path })
        assertEquals(File(tmp.root, "b/c/y.bin").path, root.children[1].children.single().path)
        assertEquals(1_300L, progress.bytes.get())
    }

    @Test
    fun outermostDropsFoldersInsideOthers() {
        val paths = listOf(
            "/storage/emulated/0", "/storage/emulated/0/Android/data", "/storage/ABCD-1234",
            "/storage/ABCD-1234/Android/obb", "/system", "/data", "/data/local/tmp", "/system/",
        )
        assertEquals(
            listOf("/storage/emulated/0", "/storage/ABCD-1234", "/system", "/data"),
            dev.diskvisualizer.scan.Volumes.outermost(paths),
        )
    }
}
