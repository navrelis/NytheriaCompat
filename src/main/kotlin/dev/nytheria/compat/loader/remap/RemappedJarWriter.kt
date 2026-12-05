package dev.nytheria.compat.loader.remap

import java.io.OutputStream
import java.time.LocalDateTime
import java.util.jar.JarFile
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Writes a remapped jar so that the same entries always give the same file, whatever the order they were finished in and whatever
 * PC this runs on: servers may check the hash of every mod file of a player.
 */
object RemappedJarWriter {
    // Not 1980-01-01: for that one, ZipEntry adds a second time stamp that depends on the time zone.
    private val ENTRY_TIME = LocalDateTime.of(1980, 2, 1, 0, 0)

    /** [read] is called for one entry after the other, so only one of them has to be in memory. Closes [output]. */
    fun write(output: OutputStream, names: Collection<String>, read: (String) -> ByteArray) {
        ZipOutputStream(output).use { zip ->
            // JarInputStream only finds a manifest at the start.
            for (name in names.sortedWith(compareBy({ it != JarFile.MANIFEST_NAME }, { it }))) {
                val data = read(name)

                // Not compressed: the result of the compression depends on the zlib of the JVM or the OS.
                zip.putNextEntry(ZipEntry(name).apply {
                    timeLocal = ENTRY_TIME
                    method = ZipEntry.STORED
                    size = data.size.toLong()
                    crc = CRC32().apply { update(data) }.value
                })
                zip.write(data)
                zip.closeEntry()
            }
        }
    }
}
