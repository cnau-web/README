package app.grilletv.core.sync

import app.grilletv.core.guide.GuideSnapshot
import app.grilletv.core.source.GuideSource
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException

/** Ce que l'on retient de la dernière vérification d'une source. */
@Serializable
data class SourceStatus(
    /** Adresse et empreinte de la version enregistrée, pour ne retélécharger que si elle change. */
    val url: String = "",
    val etag: String = "",
    /** Dernière vérification réussie, en millisecondes. */
    val checkedAt: Long = 0,
    /** Dernier changement constaté du guide. */
    val changedAt: Long = 0,
    val bytes: Long = 0,
    /** Version du format et des règles de lecture : si elle change, le guide est relu. */
    val format: Int = 0,
)

/** Guides enregistrés sur l'appareil : l'application s'ouvre dessus sans attendre le réseau. */
class GuideStore(private val directory: File) {

    private val json = Json { ignoreUnknownKeys = true }

    init {
        directory.mkdirs()
    }

    fun file(source: GuideSource): File = File(directory, source.id + ".gtv")
    private fun statusFile(source: GuideSource): File = File(directory, source.id + ".json")

    fun open(source: GuideSource): GuideSnapshot? {
        val file = file(source)
        if (!file.exists()) return null
        return try {
            GuideSnapshot.open(file)
        } catch (e: IOException) {
            null
        } catch (e: RuntimeException) {
            null
        }
    }

    fun openAll(sources: Collection<GuideSource>): Map<GuideSource, GuideSnapshot> {
        val out = LinkedHashMap<GuideSource, GuideSnapshot>()
        for (source in sources) open(source)?.let { out[source] = it }
        return out
    }

    fun status(source: GuideSource): SourceStatus = try {
        val file = statusFile(source)
        if (file.exists()) json.decodeFromString(SourceStatus.serializer(), file.readText()) else SourceStatus()
    } catch (e: Exception) {
        SourceStatus()
    }

    fun save(source: GuideSource, status: SourceStatus) {
        val target = statusFile(source)
        val temporary = File(directory, target.name + ".tmp")
        temporary.writeText(json.encodeToString(SourceStatus.serializer(), status))
        if (!temporary.renameTo(target)) {
            target.delete()
            temporary.renameTo(target)
        }
    }

    fun remove(source: GuideSource) {
        file(source).delete()
        statusFile(source).delete()
    }

    val bytesOnDisk: Long get() = directory.listFiles()?.sumOf { it.length() } ?: 0L
}
