package app.grilletv.core.net

import java.io.File
import java.security.MessageDigest

/** Petits textes conservés sur l'appareil (réponses JSON), pour afficher tout de suite puis rafraîchir. */
class DiskCache(
    private val directory: File,
    private val maxBytes: Long = 24L shl 20,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    class Entry(val text: String, val savedAt: Long)

    init {
        directory.mkdirs()
    }

    private fun file(key: String): File {
        val digest = MessageDigest.getInstance("SHA-1").digest(key.toByteArray(Charsets.UTF_8))
        return File(directory, digest.joinToString("") { "%02x".format(it) })
    }

    @Synchronized
    fun read(key: String): Entry? {
        val file = file(key)
        if (!file.exists()) return null
        return try {
            Entry(file.readText(), file.lastModified())
        } catch (e: java.io.IOException) {
            null
        }
    }

    fun age(key: String): Long {
        val at = file(key).lastModified()
        return if (at == 0L) Long.MAX_VALUE else (clock() - at).coerceAtLeast(0)
    }

    @Synchronized
    fun write(key: String, text: String) {
        val target = file(key)
        val temporary = File(directory, target.name + ".tmp")
        temporary.writeText(text)
        if (!temporary.renameTo(target)) {
            target.delete()
            temporary.renameTo(target)
        }
        target.setLastModified(clock())
        trim()
    }

    /** Retire les textes les plus anciens au-delà de la taille permise. */
    private fun trim() {
        val files = directory.listFiles() ?: return
        var total = files.sumOf { it.length() }
        if (total <= maxBytes) return
        for (file in files.sortedBy { it.lastModified() }) {
            total -= file.length()
            file.delete()
            if (total <= maxBytes * 3 / 4) return
        }
    }

    @Synchronized
    fun clear() {
        directory.listFiles()?.forEach { it.delete() }
    }

    val bytesOnDisk: Long get() = directory.listFiles()?.sumOf { it.length() } ?: 0L
}
