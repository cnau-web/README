package app.grilletv.core.schedule

import app.grilletv.core.catalogue.Country
import app.grilletv.core.catalogue.FrenchChannels
import app.grilletv.core.catalogue.Theme
import app.grilletv.core.guide.Folding
import app.grilletv.core.guide.GuideSnapshot
import app.grilletv.core.source.GuideSource
import java.util.BitSet

/**
 * Toute la programmation connue à un instant donné, toutes sources réunies.
 * L'objet est immuable : une mise à jour du guide en crée un nouveau, que l'interface adopte d'un coup.
 */
class Schedule private constructor(
    private val guides: Map<GuideSource, GuideSnapshot>,
    /** Chaînes dans l'ordre d'affichage : grands bouquets d'abord, France puis Espagne dans chacun. */
    val channels: List<Channel>,
) {
    private val byKey: Map<String, Channel> = channels.associateBy { it.key }

    val isEmpty: Boolean get() = channels.isEmpty()
    val programmeCount: Int get() = channels.sumOf { it.programmeCount }

    fun channel(key: String): Channel? = byKey[key]

    fun builtAt(source: GuideSource): Long? = guides[source]?.builtAt

    /** Retrouve un programme après une mise à jour du guide. */
    fun programme(key: String): Programme? {
        val at = key.lastIndexOf('@')
        if (at < 0) return null
        val start = key.substring(at + 1).toIntOrNull() ?: return null
        return byKey[key.substring(0, at)]?.airing(start)
    }

    /** Autres diffusions du même titre, à partir de [after]. */
    fun otherAirings(programme: Programme, after: Int, limit: Int = 40): List<Programme> {
        val title = programme.foldedTitle
        if (title.isEmpty()) return emptyList()
        val out = ArrayList<Programme>()
        for ((source, guide) in guides) {
            val wanted = titles(guide) { guide.string(it) == title }
            if (wanted.isEmpty) continue
            collect(source, guide, wanted, after) { p -> if (p.start != programme.start || p.channel.key != programme.channel.key) out.add(p) }
        }
        out.sortBy { it.start }
        return if (out.size > limit) out.subList(0, limit) else out
    }

    /**
     * Recherche par titre, puis par nom d'acteur, de réalisateur ou d'animateur.
     * Les réponses sont groupées par titre et triées par pertinence puis par heure.
     */
    fun search(query: String, now: Int, limit: Int = 80): SearchResult {
        val folded = Folding.fold(query)
        if (folded.length < 2) return SearchResult(emptyList(), emptyList())
        val needle = folded.toByteArray(Charsets.UTF_8)

        val foundChannels = channels.filter { it.programmeCount > 0 }.mapNotNull { c ->
            val name = Folding.fold(c.name)
            val at = name.indexOf(folded)
            when {
                at < 0 -> null
                name == folded -> c to 0
                at == 0 -> c to 1
                name[at - 1] == ' ' -> c to 2
                else -> null
            }
        }.sortedBy { it.second }.map { it.first }.take(24)

        class Group(val score: Int) {
            val airings = ArrayList<Programme>()
        }

        val groups = LinkedHashMap<String, Group>()
        for ((source, guide) in guides) {
            val scores = HashMap<Int, Int>()
            val byTitle = titles(guide) { id ->
                val at = guide.indexIn(id, needle)
                if (at < 0) return@titles false
                val whole = guide.byteLength(id) == needle.size
                val start = at == 0
                val word = at > 0 && guide.byteAt(id, at - 1) == ' '.code.toByte()
                if (!start && !word && needle.size < 4) return@titles false
                scores[id] = if (whole) 0 else if (start) 1 else if (word) 2 else 3
                true
            }
            val byPeople = BitSet()
            if (needle.size >= 4) {
                for (info in 0 until guide.infoCount) {
                    val at = guide.indexIn(guide.peopleId(info), needle)
                    if (at == 0 || (at > 0 && guide.byteAt(guide.peopleId(info), at - 1) == ' '.code.toByte())) byPeople.set(info)
                }
            }
            if (byTitle.isEmpty && byPeople.isEmpty) continue
            for (channel in channels) {
                if (channel.source != source) continue
                var position = channel.positionAt(now)
                if (position < 0) continue
                while (position < channel.programmeCount) {
                    val p = channel.programme(position++)
                    val score = scores[guide.titleId(p.info)] ?: if (byPeople.get(p.info)) 5 else continue
                    groups.getOrPut(p.foldedTitle) { Group(score) }.airings.add(p)
                }
            }
        }
        val hits = groups.values.map { g ->
            g.airings.sortWith(compareBy({ it.channel.identity.echo }, { it.start }))
            val next = g.airings.minByOrNull { it.start }!!
            SearchHit(g.airings[0], g.airings.sortedBy { it.start }.take(12), g.airings.size, g.score, next.start)
        }.sortedWith(compareBy({ it.score }, { it.programme.channel.identity.echo }, { it.firstStart })).take(limit)
        return SearchResult(foundChannels, hits)
    }

    private inline fun titles(guide: GuideSnapshot, keep: (Int) -> Boolean): BitSet {
        val seen = BitSet()
        val out = BitSet()
        for (info in 0 until guide.infoCount) {
            val id = guide.titleId(info)
            if (seen.get(id)) continue
            seen.set(id)
            if (keep(id)) out.set(id)
        }
        return out
    }

    private inline fun collect(source: GuideSource, guide: GuideSnapshot, titles: BitSet, after: Int, action: (Programme) -> Unit) {
        for (channel in channels) {
            if (channel.source != source) continue
            var position = channel.positionAt(after)
            if (position < 0) continue
            while (position < channel.programmeCount) {
                val p = channel.programme(position++)
                if (titles.get(guide.titleId(p.info))) action(p)
            }
        }
    }

    companion object {
        val EMPTY = Schedule(emptyMap(), emptyList())

        fun of(guides: Map<GuideSource, GuideSnapshot>, firstCountry: Country = Country.FRANCE): Schedule {
            val channels = ArrayList<Channel>()
            for ((source, guide) in guides) {
                val full = HashSet<String>()
                if (source == GuideSource.FRANCE) {
                    for (c in 0 until guide.channelCount) if (guide.firstProgramme(c) < guide.endProgramme(c)) full.add(guide.channelId(c))
                }
                for (c in 0 until guide.channelCount) {
                    val id = guide.channelId(c)
                    if (source == GuideSource.FRANCE) {
                        if (id in FrenchChannels.HIDDEN) continue
                        val main = FrenchChannels.DUPLICATES[id]
                        if (main != null && main in full) continue
                    }
                    channels.add(Channel(source, id, source.identify(id, guide.channelName(c), guide.channelLogo(c)), guide, c))
                }
            }
            channels.sortWith(
                compareBy<Channel>(
                    { it.identity.themes[0].ordinal },
                    { if (it.country == firstCountry) 0 else 1 },
                    { if (it.programmeCount == 0) 1 else 0 },
                    { it.identity.rank },
                ).thenComparator { a, b -> naturalOrder(a.name, b.name) },
            )
            return Schedule(guides, channels)
        }

        /** « Eurosport 360 2 » avant « Eurosport 360 10 ». */
        private fun naturalOrder(a: String, b: String): Int {
            var i = 0
            var k = 0
            while (i < a.length && k < b.length) {
                if (a[i].isDigit() && b[k].isDigit()) {
                    var x = 0L
                    var y = 0L
                    while (i < a.length && a[i].isDigit()) x = x * 10 + (a[i++] - '0')
                    while (k < b.length && b[k].isDigit()) y = y * 10 + (b[k++] - '0')
                    if (x != y) return x.compareTo(y)
                } else {
                    val d = a[i].lowercaseChar().compareTo(b[k].lowercaseChar())
                    if (d != 0) return d
                    i++
                    k++
                }
            }
            return (a.length - i) - (b.length - k)
        }
    }
}

class SearchHit(
    /** Diffusion mise en avant : de préférence sur la chaîne d'origine plutôt que sur une reprise. */
    val programme: Programme,
    val airings: List<Programme>,
    val airingCount: Int,
    internal val score: Int,
    internal val firstStart: Int,
)

class SearchResult(val channels: List<Channel>, val hits: List<SearchHit>) {
    val isEmpty: Boolean get() = channels.isEmpty() && hits.isEmpty()
}

/** Filtre appliqué à la liste des chaînes. */
data class ChannelFilter(
    val country: Country? = null,
    val theme: Theme? = null,
    val favouritesOnly: Boolean = false,
    val showAdult: Boolean = false,
    val showEmpty: Boolean = false,
) {
    fun apply(channels: List<Channel>, favourites: List<String>, hidden: Set<String>): List<Channel> {
        if (favouritesOnly) {
            val byKey = channels.associateBy { it.key }
            return favourites.mapNotNull { byKey[it] }.filter { country == null || it.country == country }
        }
        return channels.filter { c ->
            (country == null || c.country == country) &&
                (theme == null || c.hasTheme(theme)) &&
                (showEmpty || c.programmeCount > 0) &&
                (showAdult || !c.hasTheme(Theme.ADULT)) &&
                c.key !in hidden
        }
    }
}
