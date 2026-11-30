package dev.diskvisualizer.scan

import java.io.DataInputStream
import java.io.DataOutputStream

/**
 * The format a directory listing crosses a process boundary in (the Shizuku list service streams
 * it through a pipe, which has no size limit, unlike a binder transaction).
 *
 * A count, or -1 for a folder that could not be read, then each entry.
 */
object EntryStream {
    fun write(out: DataOutputStream, entries: List<Entry>?) {
        if (entries == null) {
            out.writeInt(-1)
            return
        }
        out.writeInt(entries.size)
        for (e in entries) {
            out.writeUTF(e.name)
            out.writeBoolean(e.isDirectory)
            out.writeLong(e.size)
            out.writeLong(e.allocated)
            out.writeLong(e.modified)
        }
    }

    fun read(input: DataInputStream): List<Entry>? {
        val count = input.readInt()
        if (count < 0) return null
        return List(count) {
            Entry(
                name = input.readUTF(),
                isDirectory = input.readBoolean(),
                size = input.readLong(),
                allocated = input.readLong(),
                modified = input.readLong(),
            )
        }
    }
}
