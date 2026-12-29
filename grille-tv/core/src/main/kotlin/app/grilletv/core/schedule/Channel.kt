package app.grilletv.core.schedule

import app.grilletv.core.catalogue.ChannelIdentity
import app.grilletv.core.catalogue.Country
import app.grilletv.core.catalogue.Theme
import app.grilletv.core.guide.Folding
import app.grilletv.core.guide.GuideSnapshot
import app.grilletv.core.source.GuideSource

/** Une chaîne et l'accès à ses programmes. */
class Channel(
    val source: GuideSource,
    val id: String,
    val identity: ChannelIdentity,
    private val guide: GuideSnapshot,
    private val index: Int,
) {
    /** Identifiant stable, utilisé pour les favoris. */
    val key: String = source.id + ":" + id
    val name: String get() = identity.name
    val country: Country get() = identity.country
    val logo: String get() = identity.logo
    val number: Int get() = identity.number
    val platform: String get() = identity.platform

    private val foldedName: ByteArray by lazy(LazyThreadSafetyMode.PUBLICATION) { Folding.fold(name).toByteArray(Charsets.UTF_8) }

    private val first = guide.firstProgramme(index)
    private val end = guide.endProgramme(index)

    val programmeCount: Int get() = end - first
    val guideEnd: Int get() = if (first < end) guide.stops[end - 1] else 0

    fun hasTheme(theme: Theme): Boolean = identity.themeBits and theme.bit != 0

    fun programme(position: Int): Programme = Programme(this, guide, first + position)

    /** Position du programme à l'antenne à [minute] (ou du suivant s'il y a un trou), -1 au-delà du guide. */
    fun positionAt(minute: Int): Int {
        val at = guide.programmeAt(index, minute)
        return if (at < 0) -1 else at - first
    }

    /** Programme à l'antenne à cette minute, ou null si le guide n'en annonce pas. */
    fun airing(minute: Int): Programme? {
        val at = guide.programmeAt(index, minute)
        return if (at < 0 || guide.starts[at] > minute) null else Programme(this, guide, at)
    }

    /** Premier programme qui commence après cette minute. */
    fun nextAfter(minute: Int): Programme? {
        var at = guide.programmeAt(index, minute)
        if (at < 0) return null
        if (guide.starts[at] <= minute) at++
        return if (at < end) Programme(this, guide, at) else null
    }

    /** Programmes qui recouvrent l'intervalle [from, to[. */
    fun between(from: Int, to: Int): List<Programme> {
        var at = guide.programmeAt(index, from)
        if (at < 0) return emptyList()
        val out = ArrayList<Programme>()
        while (at < end && guide.starts[at] < to) out.add(Programme(this, guide, at++))
        return out
    }

    fun startOf(position: Int): Int = guide.starts[first + position]
    fun stopOf(position: Int): Int = guide.stops[first + position]

    /** « M+ Deportes 4 », hors antenne, n'annonce que son propre nom, parfois suivi d'un numéro. */
    internal fun isNamedLikeStation(p: Programme): Boolean =
        guide.startsWith(p.titleId, foldedName) && p.foldedTitle.length <= String(foldedName, Charsets.UTF_8).length + 2

    override fun toString(): String = key
}
