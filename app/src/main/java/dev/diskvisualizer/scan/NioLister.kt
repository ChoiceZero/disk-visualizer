package dev.diskvisualizer.scan

import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Paths
import java.nio.file.attribute.BasicFileAttributes

/**
 * Portable lister built on java.nio. It cannot see the real block usage, so the allocated size is
 * the logical size rounded up to [blockSize].
 */
class NioLister(private val blockSize: Long = 4096) : DirectoryLister {
    override fun list(path: String): List<Entry>? {
        val dir = Paths.get(path)
        return try {
            Files.newDirectoryStream(dir).use { stream ->
                stream.mapNotNull { p ->
                    try {
                        val a = Files.readAttributes(p, BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
                        val size = if (a.isDirectory) 0 else a.size()
                        Entry(
                            name = p.fileName.toString(),
                            isDirectory = a.isDirectory,
                            size = size,
                            allocated = (size + blockSize - 1) / blockSize * blockSize,
                            modified = a.lastModifiedTime().toMillis(),
                        )
                    } catch (_: IOException) {
                        null
                    }
                }
            }
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }
}
