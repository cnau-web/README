package app.grilletv.core.streaming

import app.grilletv.core.picks.TitleFacts
import kotlinx.serialization.Serializable

/** Pays dont on consulte le catalogue, avec la langue de ses titres. */
enum class Region(val code: String, val language: String, val label: String) {
    FRANCE("FR", "fr", "France"),
    SPAIN("ES", "es", "Espagne"),
}

@Serializable
enum class TitleKind { MOVIE, SHOW, SEASON }

@Serializable
enum class OfferKind(val label: String) {
    SUBSCRIPTION("Abonnement"),
    FREE("Gratuit"),
    ADS("Gratuit avec publicité"),
    CINEMA("Au cinéma"),
    RENT("Location"),
    BUY("Achat"),
}

@Serializable
data class Offer(
    val platform: String,
    val code: String,
    val kind: OfferKind,
    val icon: String = "",
    val url: String = "",
    /** Date de retrait annoncée, "2027-01-31", ou vide. */
    val until: String = "",
    /** Date d'arrivée sur la plateforme, ou vide. */
    val since: String = "",
)

@Serializable
data class Trailer(
    val name: String,
    val provider: String,
    val videoId: String,
    val url: String,
    val language: String,
) {
    val thumbnail: String get() = if (provider == "YOUTUBE") "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" else ""
}

@Serializable
data class Person(val name: String, val role: String = "", val portrait: String = "")

@Serializable
data class Season(val number: Int, val date: String, val episodes: Int = 0)

/** Sortie annoncée, au cinéma ou sur une plateforme. */
@Serializable
data class Release(
    val date: String,
    val platform: String = "",
    val code: String = "",
    val icon: String = "",
    /** « Au printemps 2027 », « En 2027 » quand le jour n'est pas encore fixé ; vide sinon. */
    val period: String = "",
    val cinema: Boolean = false,
) {
    /** Vrai si le jour exact est connu. */
    val isDated: Boolean get() = period.isEmpty()
}

@Serializable
data class Scores(
    val imdb: Float = 0f,
    val imdbVotes: Int = 0,
    val tmdb: Float = 0f,
    val popularity: Float = 0f,
    /** Part de critiques favorables sur Rotten Tomatoes, en %. */
    val tomatoes: Int = 0,
    /** Part d'avis favorables sur JustWatch, en %. */
    val justWatch: Int = 0,
)

/** Un film ou une série, tel que le décrit JustWatch. Sert aux affiches comme aux fiches complètes. */
@Serializable
data class Title(
    val id: String,
    val kind: TitleKind,
    val name: String,
    val originalName: String = "",
    override val year: Int = 0,
    val releaseDate: String = "",
    val minutes: Int = 0,
    val synopsis: String = "",
    val genres: List<String> = emptyList(),
    val certification: String = "",
    val countries: List<String> = emptyList(),
    val poster: String = "",
    val backdrops: List<String> = emptyList(),
    val scores: Scores = Scores(),
    val seasonNumber: Int = 0,
    val seasonCount: Int = 0,
    val episodeCount: Int = 0,
    /** Dernières saisons datées d'une série, la plus récente en premier ; certaines peuvent être à venir. */
    val seasons: List<Season> = emptyList(),
    /** Série dont cette saison fait partie. */
    val showId: String = "",
    val offers: List<Offer> = emptyList(),
    /** Place dans le classement des titres les plus regardés du pays, 0 si absent. */
    val chartRank: Int = 0,
    val chartTrend: String = "",
    val daysInTop10: Int = 0,
    val releases: List<Release> = emptyList(),
    val trailers: List<Trailer> = emptyList(),
    val cast: List<Person> = emptyList(),
    val directors: List<String> = emptyList(),
    val writers: List<String> = emptyList(),
    /** Page du titre sur justwatch.com. */
    val page: String = "",
) : TitleFacts {
    override val imdbScore: Float get() = scores.imdb
    override val imdbVotes: Int get() = scores.imdbVotes
    override val popularity: Float get() = scores.popularity

    val backdrop: String get() = backdrops.firstOrNull().orEmpty()

    /** Où le voir sans payer à l'unité, une plateforme n'étant citée qu'une fois. */
    val streaming: List<Offer>
        get() = offers.filter { it.kind == OfferKind.SUBSCRIPTION || it.kind == OfferKind.FREE || it.kind == OfferKind.ADS }.distinctBy { it.platform }
}

/** La même affiche en version allégée, suffisante dans les rangées et les listes. */
fun smallPoster(url: String): String = url.replace("/s718/", "/s592/")
