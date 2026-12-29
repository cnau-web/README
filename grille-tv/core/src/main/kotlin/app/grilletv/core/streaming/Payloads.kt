package app.grilletv.core.streaming

import kotlinx.serialization.Serializable

// Réponses de JustWatch, réduites aux champs demandés. Tout est facultatif : un champ absent ne bloque rien.

@Serializable
internal class Reply(val data: Data? = null, val errors: List<ReplyError>? = null)

@Serializable
internal class ReplyError(val message: String? = null)

@Serializable
internal class Data(
    val popularTitles: Connection? = null,
    val newTitles: Connection? = null,
    val node: Node? = null,
    val packages: List<Package>? = null,
)

@Serializable
internal class Connection(val edges: List<Edge>? = null, val totalCount: Int? = null, val pageInfo: PageInfo? = null)

@Serializable
internal class PageInfo(val hasNextPage: Boolean? = null, val endCursor: String? = null)

@Serializable
internal class Edge(val node: Node? = null, val newOffer: OfferNode? = null)

@Serializable
internal class Node(
    val id: String? = null,
    val objectType: String? = null,
    val content: Content? = null,
    /** Mêmes textes en français, demandés en plus pour le catalogue espagnol. */
    val french: Content? = null,
    val spanishClips: Content? = null,
    val englishClips: Content? = null,
    val streamingCharts: Charts? = null,
    val totalSeasonCount: Int? = null,
    val totalEpisodeCount: Int? = null,
    /** Saisons d'une série, la plus récente en premier. */
    val seasons: List<Node>? = null,
    val offers: List<OfferNode>? = null,
    val show: Node? = null,
)

@Serializable
internal class Content(
    val title: String? = null,
    val originalTitle: String? = null,
    val originalReleaseYear: Int? = null,
    val originalReleaseDate: String? = null,
    val runtime: Int? = null,
    val shortDescription: String? = null,
    val fullPath: String? = null,
    val genres: List<GenreNode>? = null,
    val ageCertification: String? = null,
    val productionCountries: List<String>? = null,
    val posterUrl: String? = null,
    val backdrops: List<Backdrop>? = null,
    val scoring: Scoring? = null,
    val seasonNumber: Int? = null,
    val clips: List<Clip>? = null,
    val dailymotion: List<Clip>? = null,
    val credits: List<Credit>? = null,
    val upcomingReleases: List<Upcoming>? = null,
)

@Serializable
internal class GenreNode(val shortName: String? = null, val translation: String? = null)

@Serializable
internal class Backdrop(val backdropUrl: String? = null)

@Serializable
internal class Scoring(
    val imdbScore: Double? = null,
    val imdbVotes: Double? = null,
    val tmdbPopularity: Double? = null,
    val tmdbScore: Double? = null,
    val tomatoMeter: Double? = null,
    val jwRating: Double? = null,
)

@Serializable
internal class Clip(val sourceUrl: String? = null, val externalId: String? = null, val provider: String? = null, val name: String? = null)

@Serializable
internal class Credit(val role: String? = null, val name: String? = null, val characterName: String? = null, val portraitUrl: String? = null)

@Serializable
internal class Upcoming(
    val releaseDate: String? = null,
    val releaseType: String? = null,
    val label: String? = null,
    @kotlinx.serialization.SerialName("package") val platform: Package? = null,
)

@Serializable
internal class Charts(val edges: List<ChartEdge>? = null)

@Serializable
internal class ChartEdge(val streamingChartInfo: ChartInfo? = null)

@Serializable
internal class ChartInfo(val rank: Int? = null, val trend: String? = null, val daysInTop10: Int? = null)

@Serializable
internal class OfferNode(
    val monetizationType: String? = null,
    val standardWebURL: String? = null,
    val availableTo: String? = null,
    val dateCreated: String? = null,
    @kotlinx.serialization.SerialName("package") val platform: Package? = null,
)

@Serializable
internal class Package(
    val packageId: Int? = null,
    val clearName: String? = null,
    val technicalName: String? = null,
    val shortName: String? = null,
    val icon: String? = null,
)
