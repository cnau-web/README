package app.grilletv.core.guide

import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel

/**
 * Guide prêt à l'emploi, projeté en mémoire depuis le disque : il s'ouvre en quelques
 * millisecondes, et seuls les textes affichés sont décodés.
 */
class GuideSnapshot private constructor(private val data: ByteBuffer) {

    val builtAt: Long
    val channelCount: Int
    val programmeCount: Int
    val infoCount: Int
    internal val stringCount: Int

    private val channelIdsAt: Int
    private val channelNamesAt: Int
    private val channelLogosAt: Int
    private val first: IntArray

    /** Heures de début et de fin (minutes depuis 1970), triées par chaîne puis par heure. */
    val starts: IntArray
    val stops: IntArray
    val infos: IntArray

    private val infoIntsAt: Int
    private val offsetsAt: Int
    private val infoShortsAt: Int
    private val infoBytesAt: Int
    private val blobAt: Int

    init {
        if (data.capacity() < 36 || data.getInt(0) != MAGIC || data.getInt(4) != VERSION) throw IOException("Instantané illisible")
        builtAt = (data.getInt(8).toLong() shl 32) or (data.getInt(12).toLong() and 0xFFFFFFFFL)
        channelCount = data.getInt(16)
        programmeCount = data.getInt(20)
        infoCount = data.getInt(24)
        stringCount = data.getInt(28)
        val blobSize = data.getInt(32)
        var at = 36
        channelIdsAt = at
        at += channelCount * 4
        channelNamesAt = at
        at += channelCount * 4
        channelLogosAt = at
        at += channelCount * 4
        first = readInts(at, channelCount + 1)
        at += (channelCount + 1) * 4
        starts = readInts(at, programmeCount)
        at += programmeCount * 4
        stops = readInts(at, programmeCount)
        at += programmeCount * 4
        infos = readInts(at, programmeCount)
        at += programmeCount * 4
        infoIntsAt = at
        at += infoCount * GuideBuilder.INFO_INTS * 4
        offsetsAt = at
        at += (stringCount + 1) * 4
        infoShortsAt = at
        at += infoCount * GuideBuilder.INFO_SHORTS * 2
        infoBytesAt = at
        at += infoCount * GuideBuilder.INFO_BYTES
        blobAt = at
        if (data.capacity() < at + blobSize) throw IOException("Instantané tronqué")
    }

    private fun readInts(at: Int, count: Int): IntArray {
        val out = IntArray(count)
        val view = data.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        view.position(at)
        view.asIntBuffer().get(out)
        return out
    }

    fun channelId(channel: Int): String = string(data.getInt(channelIdsAt + channel * 4))
    fun channelName(channel: Int): String = string(data.getInt(channelNamesAt + channel * 4))
    fun channelLogo(channel: Int): String = string(data.getInt(channelLogosAt + channel * 4))
    fun firstProgramme(channel: Int): Int = first[channel]
    fun endProgramme(channel: Int): Int = first[channel + 1]

    fun title(info: Int): String = string(int(info, GuideBuilder.I_TITLE))

    /** Identifiant commun à tous les programmes de même titre dans ce guide. */
    fun titleId(info: Int): Int = int(info, GuideBuilder.I_FOLDED)
    fun foldedTitle(info: Int): String = string(titleId(info))
    fun episodeTitle(info: Int): String = string(episodeTitleId(info))
    internal fun episodeTitleId(info: Int): Int = int(info, GuideBuilder.I_EPISODE_TITLE)
    fun description(info: Int): String = string(int(info, GuideBuilder.I_DESCRIPTION))
    fun hasDescription(info: Int): Boolean = int(info, GuideBuilder.I_DESCRIPTION) != 0
    fun image(info: Int): String = string(int(info, GuideBuilder.I_IMAGE))
    fun hasImage(info: Int): Boolean = int(info, GuideBuilder.I_IMAGE) != 0
    fun labels(info: Int): String = string(int(info, GuideBuilder.I_LABELS))
    fun country(info: Int): String = string(int(info, GuideBuilder.I_COUNTRY))
    fun directors(info: Int): String = string(int(info, GuideBuilder.I_DIRECTORS))
    fun actors(info: Int): String = string(int(info, GuideBuilder.I_ACTORS))
    fun writers(info: Int): String = string(int(info, GuideBuilder.I_WRITERS))
    fun presenters(info: Int): String = string(int(info, GuideBuilder.I_PRESENTERS))
    internal fun peopleId(info: Int): Int = int(info, GuideBuilder.I_PEOPLE)

    fun season(info: Int): Int = short(info, GuideBuilder.S_SEASON)
    fun episode(info: Int): Int = short(info, GuideBuilder.S_EPISODE)
    fun year(info: Int): Int = short(info, GuideBuilder.S_YEAR)
    fun genre(info: Int): Genre = Genre.of(byte(info, GuideBuilder.B_GENRE))
    fun age(info: Int): Int = byte(info, GuideBuilder.B_AGE)
    fun stars(info: Int): Int = byte(info, GuideBuilder.B_STARS)
    fun isRerun(info: Int): Boolean = byte(info, GuideBuilder.B_FLAGS) and GuideBuilder.FLAG_RERUN != 0
    fun isPremiere(info: Int): Boolean = byte(info, GuideBuilder.B_FLAGS) and GuideBuilder.FLAG_PREMIERE != 0
    fun isLive(info: Int): Boolean = byte(info, GuideBuilder.B_FLAGS) and GuideBuilder.FLAG_LIVE != 0
    fun isFiller(info: Int): Boolean = byte(info, GuideBuilder.B_FLAGS) and GuideBuilder.FLAG_FILLER != 0

    private fun int(info: Int, field: Int): Int = data.getInt(infoIntsAt + (info * GuideBuilder.INFO_INTS + field) * 4)
    private fun short(info: Int, field: Int): Int = data.getShort(infoShortsAt + (info * GuideBuilder.INFO_SHORTS + field) * 2).toInt()
    private fun byte(info: Int, field: Int): Int = data.get(infoBytesAt + info * GuideBuilder.INFO_BYTES + field).toInt()

    fun string(id: Int): String {
        if (id == 0) return ""
        val from = data.getInt(offsetsAt + id * 4)
        val bytes = ByteArray(data.getInt(offsetsAt + id * 4 + 4) - from)
        val view = data.duplicate()
        view.position(blobAt + from)
        view.get(bytes)
        return String(bytes, Charsets.UTF_8)
    }

    /** Cherche [needle] dans un texte sans le décoder. Renvoie la position en octets, ou -1. */
    internal fun indexIn(id: Int, needle: ByteArray): Int {
        if (id == 0) return -1
        val from = blobAt + data.getInt(offsetsAt + id * 4)
        val to = blobAt + data.getInt(offsetsAt + id * 4 + 4) - needle.size
        val head = needle[0]
        var i = from
        while (i <= to) {
            if (data.get(i) == head) {
                var k = 1
                while (k < needle.size && data.get(i + k) == needle[k]) k++
                if (k == needle.size) return i - from
            }
            i++
        }
        return -1
    }

    /** Compare le début d'un texte sans le décoder. */
    internal fun startsWith(id: Int, prefix: ByteArray): Boolean {
        val from = blobAt + data.getInt(offsetsAt + id * 4)
        if (blobAt + data.getInt(offsetsAt + id * 4 + 4) - from < prefix.size) return false
        for (i in prefix.indices) if (data.get(from + i) != prefix[i]) return false
        return true
    }

    internal fun byteAt(id: Int, position: Int): Byte = data.get(blobAt + data.getInt(offsetsAt + id * 4) + position)
    internal fun byteLength(id: Int): Int = data.getInt(offsetsAt + id * 4 + 4) - data.getInt(offsetsAt + id * 4)

    /** Programme à l'antenne à la minute donnée, ou celui qui suit s'il y a un trou ; -1 au-delà du guide. */
    fun programmeAt(channel: Int, minute: Int): Int {
        var low = first[channel]
        val end = first[channel + 1]
        var high = end
        while (low < high) {
            val middle = (low + high) ushr 1
            if (stops[middle] <= minute) low = middle + 1 else high = middle
        }
        return if (low < end) low else -1
    }

    companion object {
        const val MAGIC = 0x47545631
        const val VERSION = 3

        fun open(file: File): GuideSnapshot {
            RandomAccessFile(file, "r").use { f ->
                val map = f.channel.map(FileChannel.MapMode.READ_ONLY, 0, f.length())
                map.order(ByteOrder.LITTLE_ENDIAN)
                return GuideSnapshot(map)
            }
        }
    }
}
