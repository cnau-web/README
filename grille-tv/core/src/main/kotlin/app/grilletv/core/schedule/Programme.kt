package app.grilletv.core.schedule

import app.grilletv.core.guide.Genre
import app.grilletv.core.guide.GuideSnapshot

/** Un programme à l'antenne. Objet léger : les textes ne sont lus sur le disque qu'à la demande. */
class Programme(
    val channel: Channel,
    internal val guide: GuideSnapshot,
    internal val index: Int,
) {
    internal val info: Int = guide.infos[index]

    /** Début et fin, en minutes depuis le 1er janvier 1970. */
    val start: Int = guide.starts[index]
    val stop: Int = guide.stops[index]
    val minutes: Int get() = stop - start

    // Ni « lazy » ni délégué : une sélection crée des dizaines de milliers de ces objets.
    private var knownTitle: String? = null
    private var knownBilling: Billing? = null

    val title: String get() = knownTitle ?: guide.title(info).also { knownTitle = it }
    val foldedTitle: String get() = guide.foldedTitle(info)
    internal val titleId: Int get() = guide.titleId(info)
    val episodeTitle: String get() = guide.episodeTitle(info)
    internal val episodeTitleId: Int get() = guide.episodeTitleId(info)

    private val billing: Billing
        get() = knownBilling ?: (if (genre == Genre.SPORT) Billing.of(title, episodeTitle) else Billing(title, episodeTitle)).also { knownBilling = it }

    /** Ce qu'on annonce : l'affiche d'un match, le titre pour tout le reste. */
    val headline: String get() = billing.headline

    /** Ce qui l'accompagne : la compétition d'un match, le titre de l'épisode sinon. */
    val context: String get() = billing.context
    val description: String get() = guide.description(info)
    val hasDescription: Boolean get() = guide.hasDescription(info)
    val image: String get() = guide.image(info)
    val hasImage: Boolean get() = guide.hasImage(info)
    val genre: Genre get() = guide.genre(info)

    /** Précisions de genre en français : « Policier, Drame ». */
    val labels: String get() = guide.labels(info)
    val country: String get() = guide.country(info)
    val directors: String get() = guide.directors(info)
    val actors: String get() = guide.actors(info)
    val writers: String get() = guide.writers(info)
    val presenters: String get() = guide.presenters(info)
    val season: Int get() = guide.season(info)
    val episode: Int get() = guide.episode(info)
    val year: Int get() = guide.year(info)

    /** Âge conseillé, -1 s'il n'est pas précisé. */
    val age: Int get() = guide.age(info)

    /** Note du guide sur 100, 0 si inconnue. */
    val stars: Int get() = guide.stars(info)
    val isRerun: Boolean get() = guide.isRerun(info)
    val isPremiere: Boolean get() = guide.isPremiere(info)
    val isLive: Boolean get() = guide.isLive(info)
    val isFiller: Boolean get() = guide.isFiller(info)

    /** « Cine », « Film » : la chaîne réserve la case sans dire encore quel film elle passera. */
    val isUnnamed: Boolean get() = genre == Genre.FILM && foldedTitle in UNNAMED

    /** Clé stable d'un affichage à l'autre, même après une mise à jour du guide. */
    val key: String get() = channel.key + "@" + start

    fun isAiring(minute: Int): Boolean = minute in start until stop

    fun progress(minute: Int): Float = ((minute - start).toFloat() / maxOf(1, minutes)).coerceIn(0f, 1f)

    /** « Saison 4, épisode 12 », « Épisode 3 », ou vide. */
    val episodeLabel: String
        get() = when {
            season > 0 && episode > 0 -> "Saison $season, épisode $episode"
            season > 0 -> "Saison $season"
            episode > 0 -> "Épisode $episode"
            else -> ""
        }

    /** « S4 É12 », pour les emplacements étroits. */
    val episodeCode: String
        get() = when {
            season > 0 && episode > 0 -> "S$season É$episode"
            season > 0 -> "Saison $season"
            episode > 0 -> "Ép. $episode"
            else -> ""
        }

    override fun equals(other: Any?): Boolean = other is Programme && other.start == start && other.channel.key == channel.key && other.info == info && other.guide === guide
    override fun hashCode(): Int = channel.key.hashCode() * 31 + start
    override fun toString(): String = "$key $title"

    private companion object {
        val UNNAMED = setOf("cine", "cinema", "pelicula", "film", "gran cine", "cine de tarde", "cine de noche", "sesion de cine")
    }
}
