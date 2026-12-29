package app.grilletv.core.streaming

import kotlinx.serialization.Serializable
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * Titres du guide déjà reconnus (ou cherchés en vain), conservés d'un lancement à l'autre.
 * Le fichier est un journal : une ligne par résultat, la dernière l'emporte.
 */
class MatchStore(
    private val file: File,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    @Serializable
    class Match(val key: String, val savedAt: Long, val title: Title? = null)

    private val matches = ConcurrentHashMap<String, Match>()
    private val json = JustWatch.json

    @Volatile
    private var loaded = false

    @Synchronized
    fun load() {
        if (loaded) return
        var lines = 0
        if (file.exists()) {
            file.forEachLine { line ->
                lines++
                try {
                    val match = json.decodeFromString(Match.serializer(), line)
                    matches[match.key] = match
                } catch (e: IllegalArgumentException) {
                    // Ligne interrompue par un arrêt de l'application : on l'ignore.
                }
            }
        }
        val now = clock()
        matches.values.removeAll { now - it.savedAt > FORGET }
        if (lines > matches.size + 400) rewrite()
        loaded = true
    }

    /** Résultat connu ; null si le titre n'a jamais été cherché. */
    fun get(key: String): Match? = matches[key]

    /** Vrai s'il faut (re)chercher ce titre. */
    fun isStale(key: String): Boolean {
        val match = matches[key] ?: return true
        return clock() - match.savedAt > if (match.title == null) RETRY else REFRESH
    }

    @Synchronized
    fun put(key: String, title: Title?) {
        val match = Match(key, clock(), title)
        matches[key] = match
        file.parentFile?.mkdirs()
        FileOutputStream(file, true).use { it.write((json.encodeToString(Match.serializer(), match) + "\n").toByteArray(Charsets.UTF_8)) }
    }

    private fun rewrite() {
        val temporary = File(file.parentFile, file.name + ".tmp")
        temporary.bufferedWriter().use { out ->
            for (match in matches.values) {
                out.write(json.encodeToString(Match.serializer(), match))
                out.write("\n")
            }
        }
        temporary.renameTo(file)
    }

    @Synchronized
    fun clear() {
        matches.clear()
        file.delete()
    }

    val size: Int get() = matches.size
    val isEmpty: Boolean get() = matches.isEmpty()

    private companion object {
        const val DAY = 86_400_000L
        const val REFRESH = 21 * DAY
        const val RETRY = 4 * DAY
        const val FORGET = 60 * DAY
    }
}
