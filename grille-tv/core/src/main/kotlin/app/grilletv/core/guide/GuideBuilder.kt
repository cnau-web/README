package app.grilletv.core.guide

import app.grilletv.core.source.Dialect
import app.grilletv.core.xmltv.RawInfo
import app.grilletv.core.xmltv.XmltvReader
import app.grilletv.core.xmltv.XmltvTime
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel

/**
 * Construit l'instantané binaire d'un guide pendant sa lecture.
 *
 * La moitié des programmes d'un guide sont des rediffusions à la description identique : chaque
 * description n'est donc analysée et enregistrée qu'une fois, repérée par l'empreinte de ses octets.
 */
class GuideBuilder(
    private val dialect: Dialect,
    /** Les programmes terminés avant cette minute sont ignorés. */
    private val keepAfter: Int = Int.MIN_VALUE,
    private val fallbackGenre: (id: String, name: String) -> Genre = { _, _ -> Genre.OTHER },
    private val accept: (id: String) -> Boolean = { true },
) : XmltvReader.Handler {

    private val strings = StringPool()

    private val channelIndex = HashMap<String, Int>()
    private val channelIds = ArrayList<String>()
    private val channelNames = ArrayList<String>()
    private val channelLogos = ArrayList<String>()
    private val channelGenres = ArrayList<Genre>()

    private var progChannel = IntArray(1 shl 16)
    private var progStart = IntArray(1 shl 16)
    private var progStop = IntArray(1 shl 16)
    private var progInfo = IntArray(1 shl 16)
    private var progCount = 0

    private var infoInts = IntArray(INFO_INTS shl 14)
    private var infoShorts = ShortArray(INFO_SHORTS shl 14)
    private var infoBytes = ByteArray(INFO_BYTES shl 14)
    private var infoCount = 0
    private val known = LongIntMap()

    private val raw = RawInfo()
    private val draft = InfoDraft()

    val programmeCount: Int get() = progCount

    override fun onChannel(id: String, name: String, logo: String) {
        if (!accept(id)) return
        val existing = channelIndex[id]
        if (existing != null) {
            if (channelLogos[existing].isEmpty()) channelLogos[existing] = logo
            return
        }
        register(id, name, logo)
    }

    private fun register(id: String, name: String, logo: String): Int {
        val index = channelIds.size
        channelIndex[id] = index
        channelIds.add(id)
        channelNames.add(name)
        channelLogos.add(logo)
        channelGenres.add(fallbackGenre(id, name))
        return index
    }

    override fun onProgramme(channelId: String, start: Int, stop: Int, buffer: ByteArray, from: Int, to: Int) {
        if (stop != XmltvTime.NONE && (stop <= start || stop <= keepAfter)) return
        if (stop == XmltvTime.NONE && start + 180 < keepAfter) return
        val channel = channelIndex[channelId] ?: if (accept(channelId)) register(channelId, "", "") else return

        val hash = fingerprint(buffer, from, to)
        var info = known.get(hash)
        if (info < 0) {
            raw.parse(buffer, from, to)
            draft.clear()
            dialect.read(raw, channelId, channelNames[channel], draft)
            if (draft.title.isEmpty()) return
            val minutes = if (stop == XmltvTime.NONE) 0 else stop - start
            GenreRules.classify(draft, minutes, channelGenres[channel])
            info = store(draft)
            known.put(hash, info)
        }
        if (progCount == progStart.size) {
            val n = progCount * 2
            progChannel = progChannel.copyOf(n)
            progStart = progStart.copyOf(n)
            progStop = progStop.copyOf(n)
            progInfo = progInfo.copyOf(n)
        }
        progChannel[progCount] = channel
        progStart[progCount] = start
        progStop[progCount] = stop
        progInfo[progCount] = info
        progCount++
    }

    private fun store(d: InfoDraft): Int {
        val i = infoCount++
        if (i * INFO_INTS + INFO_INTS > infoInts.size) {
            infoInts = infoInts.copyOf(infoInts.size * 2)
            infoShorts = infoShorts.copyOf(infoShorts.size * 2)
            infoBytes = infoBytes.copyOf(infoBytes.size * 2)
        }
        val people = listOf(d.directors, d.actors, d.presenters, d.writers).filter { it.isNotEmpty() }.joinToString(" ")
        val a = i * INFO_INTS
        infoInts[a + I_TITLE] = strings.add(d.title)
        infoInts[a + I_FOLDED] = strings.add(Folding.fold(d.title))
        infoInts[a + I_EPISODE_TITLE] = strings.add(d.episodeTitle)
        infoInts[a + I_DESCRIPTION] = strings.add(d.description)
        infoInts[a + I_IMAGE] = strings.add(d.image)
        infoInts[a + I_LABELS] = strings.add(d.labels)
        infoInts[a + I_COUNTRY] = strings.add(Countries.french(d.country))
        infoInts[a + I_DIRECTORS] = strings.add(d.directors)
        infoInts[a + I_ACTORS] = strings.add(d.actors)
        infoInts[a + I_WRITERS] = strings.add(d.writers)
        infoInts[a + I_PRESENTERS] = strings.add(d.presenters)
        infoInts[a + I_PEOPLE] = if (people.isEmpty()) 0 else strings.add(Folding.fold(people))
        val s = i * INFO_SHORTS
        infoShorts[s + S_SEASON] = d.season.toShort()
        infoShorts[s + S_EPISODE] = d.episode.toShort()
        infoShorts[s + S_YEAR] = d.year.toShort()
        val b = i * INFO_BYTES
        infoBytes[b + B_GENRE] = d.genre.ordinal.toByte()
        infoBytes[b + B_AGE] = d.age.toByte()
        infoBytes[b + B_STARS] = d.stars.toByte()
        infoBytes[b + B_FLAGS] = (
            (if (d.rerun) FLAG_RERUN else 0) or (if (d.premiere) FLAG_PREMIERE else 0) or
                (if (d.live) FLAG_LIVE else 0) or (if (d.filler) FLAG_FILLER else 0)
            ).toByte()
        return i
    }

    /** Écrit l'instantané dans [target], de façon atomique : un guide n'est jamais visible à moitié écrit. */
    fun write(target: File, builtAt: Long) {
        harmonise()
        val order = sortedProgrammes()
        val n = order.size
        val channels = channelIds.size
        val first = IntArray(channels + 1)
        val starts = IntArray(n)
        val stops = IntArray(n)
        val infos = IntArray(n)
        var kept = 0
        var p = 0
        for (c in 0 until channels) {
            first[c] = kept
            val rangeStart = kept
            while (p < n && progChannel[order[p]] == c) {
                val at = order[p++]
                val start = progStart[at]
                var stop = progStop[at]
                if (stop == XmltvTime.NONE) {
                    val next = if (p < n && progChannel[order[p]] == c) progStart[order[p]] else start + 30
                    stop = if (next > start) next else start + 30
                }
                if (kept > rangeStart) {
                    val previous = kept - 1
                    if (starts[previous] == start) {
                        // Deux versions du même créneau : on garde la description la plus complète.
                        if (richness(progInfo[at]) > richness(infos[previous])) {
                            stops[previous] = stop
                            infos[previous] = progInfo[at]
                        }
                        continue
                    }
                    if (stops[previous] > start) stops[previous] = start
                }
                starts[kept] = start
                stops[kept] = stop
                infos[kept] = progInfo[at]
                kept++
            }
        }
        first[channels] = kept

        val ids = IntArray(channels) { strings.add(channelIds[it]) }
        val names = IntArray(channels) { strings.add(channelNames[it]) }
        val logos = IntArray(channels) { strings.add(channelLogos[it]) }

        val temporary = File(target.parentFile, target.name + ".tmp")
        try {
            FileOutputStream(temporary).use { stream ->
                val out = Output(stream.channel)
                out.int(GuideSnapshot.MAGIC)
                out.int(GuideSnapshot.VERSION)
                out.int((builtAt ushr 32).toInt())
                out.int(builtAt.toInt())
                out.int(channels)
                out.int(kept)
                out.int(infoCount)
                out.int(strings.size)
                out.int(strings.byteCount)
                out.ints(ids, channels)
                out.ints(names, channels)
                out.ints(logos, channels)
                out.ints(first, channels + 1)
                out.ints(starts, kept)
                out.ints(stops, kept)
                out.ints(infos, kept)
                out.ints(infoInts, infoCount * INFO_INTS)
                out.ints(strings.offsetsArray(), strings.size + 1)
                out.shorts(infoShorts, infoCount * INFO_SHORTS)
                out.bytes(infoBytes, infoCount * INFO_BYTES)
                out.bytes(strings.bytes(), strings.byteCount)
                out.flush()
                stream.fd.sync()
            }
            if (!temporary.renameTo(target)) {
                target.delete()
                if (!temporary.renameTo(target)) throw IOException("Impossible d'enregistrer ${target.name}")
            }
        } finally {
            temporary.delete()
        }
    }

    /**
     * Le même film passe sur plusieurs chaînes, décrit plus ou moins complètement selon la source :
     * on complète les fiches les unes par les autres. Pour une série, seule l'image est partagée.
     */
    private fun harmonise() {
        val film = Genre.FILM.ordinal.toByte()
        val series = Genre.SERIES.ordinal.toByte()
        val uncertain = setOf(Genre.OTHER.ordinal.toByte(), Genre.DOCUMENTARY.ordinal.toByte(), Genre.MAGAZINE.ordinal.toByte())
        val films = HashMap<Int, IntArray>()
        val images = HashMap<Int, Int>()
        for (i in 0 until infoCount) {
            val a = i * INFO_INTS
            val title = infoInts[a + I_FOLDED]
            val genre = infoBytes[i * INFO_BYTES + B_GENRE]
            if (genre == film) {
                val best = films.getOrPut(title) { IntArray(FILM_FIELDS.size + 1) }
                for ((k, field) in FILM_FIELDS.withIndex()) {
                    val candidate = infoInts[a + field]
                    if (strings.length(candidate) > strings.length(best[k])) best[k] = candidate
                }
                val year = infoShorts[i * INFO_SHORTS + S_YEAR].toInt()
                // Deux années différentes : ce sont deux films homonymes, on ne mélange rien.
                if (year > 0) best[FILM_FIELDS.size] = if (best[FILM_FIELDS.size] == 0 || best[FILM_FIELDS.size] == year) year else -1
            } else if (genre == series && infoInts[a + I_IMAGE] != 0) {
                if (title !in images) images[title] = infoInts[a + I_IMAGE]
            }
        }
        for (i in 0 until infoCount) {
            val a = i * INFO_INTS
            val b = i * INFO_BYTES
            val title = infoInts[a + I_FOLDED]
            val genre = infoBytes[b + B_GENRE]
            if (genre == series) {
                if (infoInts[a + I_IMAGE] == 0) images[title]?.let { infoInts[a + I_IMAGE] = it }
                continue
            }
            if (genre != film && genre !in uncertain) continue
            val best = films[title] ?: continue
            if (best[FILM_FIELDS.size] == -1) continue
            if (genre != film) {
                // Une diffusion mal rangée d'un film : il faut le reconnaître à son résumé.
                if (infoShorts[i * INFO_SHORTS + S_EPISODE] != 0.toShort() || !sameStory(infoInts[a + I_DESCRIPTION], best[0])) continue
                infoBytes[b + B_GENRE] = film
            }
            for ((k, field) in FILM_FIELDS.withIndex()) if (infoInts[a + field] == 0) infoInts[a + field] = best[k]
            if (infoInts[a + I_PEOPLE] == 0) {
                val people = strings.text(infoInts[a + I_DIRECTORS]) + " " + strings.text(infoInts[a + I_ACTORS])
                if (people.length > 1) infoInts[a + I_PEOPLE] = strings.add(Folding.fold(people))
            }
            if (infoShorts[i * INFO_SHORTS + S_YEAR] == 0.toShort()) infoShorts[i * INFO_SHORTS + S_YEAR] = best[FILM_FIELDS.size].toShort()
        }
    }

    private fun sameStory(a: Int, b: Int): Boolean {
        if (a == 0 || b == 0) return false
        val left = Folding.fold(strings.text(a)).split(' ').filter { it.length > 4 }.toSet()
        val right = Folding.fold(strings.text(b)).split(' ').filter { it.length > 4 }.toSet()
        return left.count { it in right } >= 4
    }

    private fun richness(info: Int): Int {
        val a = info * INFO_INTS
        return strings.length(infoInts[a + I_DESCRIPTION]) + (if (infoInts[a + I_IMAGE] != 0) 80 else 0)
    }

    /** Indices des programmes, par chaîne puis par heure. Les guides sont presque triés : un tri par comptage suffit. */
    private fun sortedProgrammes(): IntArray {
        val counts = IntArray(channelIds.size + 1)
        for (i in 0 until progCount) counts[progChannel[i] + 1]++
        for (c in 0 until channelIds.size) counts[c + 1] += counts[c]
        val next = counts.copyOf()
        val order = IntArray(progCount)
        for (i in 0 until progCount) order[next[progChannel[i]]++] = i
        for (c in 0 until channelIds.size) {
            for (i in counts[c] + 1 until counts[c + 1]) {
                val v = order[i]
                val key = progStart[v]
                var k = i - 1
                while (k >= counts[c] && progStart[order[k]] > key) {
                    order[k + 1] = order[k]
                    k--
                }
                order[k + 1] = v
            }
        }
        return order
    }

    private fun fingerprint(b: ByteArray, from: Int, to: Int): Long {
        var h = -3750763034362895579L
        for (i in from until to) h = (h xor b[i].toLong()) * 1099511628211L
        h = h xor (h ushr 32)
        return if (h == 0L) 1L else h
    }

    private class Output(private val channel: FileChannel) {
        private val buffer = ByteBuffer.allocate(1 shl 16).order(ByteOrder.LITTLE_ENDIAN)

        fun int(v: Int) {
            if (buffer.remaining() < 4) flush()
            buffer.putInt(v)
        }

        fun ints(values: IntArray, count: Int) {
            for (i in 0 until count) int(values[i])
        }

        fun shorts(values: ShortArray, count: Int) {
            for (i in 0 until count) {
                if (buffer.remaining() < 2) flush()
                buffer.putShort(values[i])
            }
        }

        fun bytes(values: ByteArray, count: Int) {
            var at = 0
            while (at < count) {
                if (!buffer.hasRemaining()) flush()
                val n = minOf(buffer.remaining(), count - at)
                buffer.put(values, at, n)
                at += n
            }
        }

        fun flush() {
            buffer.flip()
            while (buffer.hasRemaining()) channel.write(buffer)
            buffer.clear()
        }
    }

    internal companion object {
        /** Description, image, pays, réalisateurs, acteurs, auteurs. */
        private val FILM_FIELDS = intArrayOf(3, 4, 6, 7, 8, 9)
        const val INFO_INTS = 12
        const val I_TITLE = 0
        const val I_FOLDED = 1
        const val I_EPISODE_TITLE = 2
        const val I_DESCRIPTION = 3
        const val I_IMAGE = 4
        const val I_LABELS = 5
        const val I_COUNTRY = 6
        const val I_DIRECTORS = 7
        const val I_ACTORS = 8
        const val I_WRITERS = 9
        const val I_PRESENTERS = 10
        const val I_PEOPLE = 11
        const val INFO_SHORTS = 3
        const val S_SEASON = 0
        const val S_EPISODE = 1
        const val S_YEAR = 2
        const val INFO_BYTES = 4
        const val B_GENRE = 0
        const val B_AGE = 1
        const val B_STARS = 2
        const val B_FLAGS = 3
        const val FLAG_RERUN = 1
        const val FLAG_PREMIERE = 2
        const val FLAG_LIVE = 4
        const val FLAG_FILLER = 8
    }
}

/** Table de correspondance entre empreintes et indices, sans boîte ni objet par entrée. */
internal class LongIntMap {
    private var keys = LongArray(1 shl 15)
    private var values = IntArray(1 shl 15)
    private var size = 0

    fun get(key: Long): Int {
        val mask = keys.size - 1
        var slot = (key xor (key ushr 29)).toInt() and mask
        while (true) {
            val k = keys[slot]
            if (k == 0L) return -1
            if (k == key) return values[slot]
            slot = (slot + 1) and mask
        }
    }

    fun put(key: Long, value: Int) {
        if (size * 2 > keys.size) {
            val oldKeys = keys
            val oldValues = values
            keys = LongArray(oldKeys.size * 2)
            values = IntArray(oldKeys.size * 2)
            for (i in oldKeys.indices) if (oldKeys[i] != 0L) insert(oldKeys[i], oldValues[i])
        }
        insert(key, value)
        size++
    }

    private fun insert(key: Long, value: Int) {
        val mask = keys.size - 1
        var slot = (key xor (key ushr 29)).toInt() and mask
        while (keys[slot] != 0L && keys[slot] != key) slot = (slot + 1) and mask
        keys[slot] = key
        values[slot] = value
    }
}
