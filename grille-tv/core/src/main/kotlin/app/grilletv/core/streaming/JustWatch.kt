package app.grilletv.core.streaming

import app.grilletv.core.net.Http.postJson
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import java.io.IOException
import java.time.LocalDate

/** Ordre de classement d'une recherche dans le catalogue. */
enum class Ranking { POPULAR, TRENDING, IMDB_SCORE, TMDB_POPULARITY, RELEASE_YEAR }

/**
 * Accès au service utilisé par le site justwatch.com : catalogues des plateformes, affiches,
 * bandes-annonces, distributions et notes. Usage personnel et non commercial.
 */
class JustWatch(
    private val client: OkHttpClient,
    private val endpoint: String = "https://apis.justwatch.com/graphql",
) {
    suspend fun titles(
        region: Region,
        packages: List<String> = emptyList(),
        kinds: Set<TitleKind> = setOf(TitleKind.MOVIE, TitleKind.SHOW),
        minYear: Int = 0,
        ranking: Ranking = Ranking.POPULAR,
        first: Int = 40,
        offset: Int = 0,
    ): List<Title> {
        val variables = base(region, first) {
            put("sort", ranking.name)
            put("offset", offset)
            put("filter", filter(packages, kinds, minYear))
        }
        return read(ask("GetPopularTitles", POPULAR, variables)?.popularTitles, region)
    }

    suspend fun search(text: String, region: Region, kinds: Set<TitleKind>, first: Int = 6): List<Title> {
        val variables = base(region, first) {
            put("sort", Ranking.POPULAR.name)
            put("offset", 0)
            put("filter", filter(emptyList(), kinds, 0, text))
        }
        return read(ask("GetPopularTitles", POPULAR, variables)?.popularTitles, region)
    }

    /** Titres ajoutés aux plateformes à une date donnée. */
    suspend fun added(date: LocalDate, region: Region, packages: List<String>, first: Int = 40): List<Title> {
        val variables = base(region, first) {
            put("date", date.toString())
            put("filter", filter(packages, emptySet(), 0))
        }
        val edges = ask("GetNewTitles", NEW, variables)?.newTitles?.edges.orEmpty()
        return edges.mapNotNull { edge ->
            val title = edge.node?.let { TitleReader.read(it, region) } ?: return@mapNotNull null
            val offer = edge.newOffer?.let { TitleReader.offer(it) } ?: return@mapNotNull title
            title.copy(offers = listOf(offer.copy(since = offer.since.ifEmpty { date.toString() })) + title.offers.filter { it.platform != offer.platform })
        }
    }

    /** Prochaines arrivées annoncées par les plateformes, de la plus proche à la plus lointaine. */
    suspend fun upcoming(region: Region, packages: List<String>, today: LocalDate, pages: Int = 3): List<Title> {
        val out = ArrayList<Title>()
        var after: String? = null
        repeat(pages) {
            val variables = base(region, 100) {
                put("date", today.toString())
                put("filter", filter(packages, emptySet(), 0))
                if (after != null) put("after", after)
            }
            val page = ask("GetUpcomingTitles", UPCOMING, variables)?.newTitles
            out += read(page, region)
            if (page?.pageInfo?.hasNextPage != true) return out
            after = page.pageInfo.endCursor ?: return out
        }
        return out
    }

    suspend fun details(id: String, region: Region): Title? {
        val variables = base(region, 1) { put("id", id) }
        val node = ask("GetNodeTitleDetails", DETAILS, variables)?.node ?: return null
        return TitleReader.read(node, region)
    }

    /** Plateformes référencées dans le pays : nom affiché et code. */
    suspend fun packages(region: Region): Map<String, String> {
        val variables = buildJsonObject { put("country", region.code) }
        return ask("GetPackages", PACKAGES, variables)?.packages.orEmpty().mapNotNull { p ->
            val name = p.clearName ?: return@mapNotNull null
            val code = p.shortName ?: return@mapNotNull null
            name to code
        }.toMap()
    }

    private fun read(connection: Connection?, region: Region): List<Title> =
        connection?.edges.orEmpty().mapNotNull { edge -> edge.node?.let { TitleReader.read(it, region) } }

    private inline fun base(region: Region, first: Int, more: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit): JsonObject = buildJsonObject {
        put("country", region.code)
        put("language", region.language)
        put("first", first)
        more()
    }

    private fun filter(packages: List<String>, kinds: Set<TitleKind>, minYear: Int, text: String? = null): JsonObject = buildJsonObject {
        if (packages.isNotEmpty()) put("packages", JsonArray(packages.map { JsonPrimitive(it) }))
        if (kinds.isNotEmpty()) put("objectTypes", JsonArray(kinds.map { JsonPrimitive(if (it == TitleKind.SEASON) "SHOW_SEASON" else it.name) }))
        if (minYear > 0) put("releaseYear", buildJsonObject { put("min", minYear) })
        if (text != null) put("searchQuery", text)
    }

    private suspend fun ask(operation: String, query: String, variables: JsonObject): Data? {
        val body = buildJsonObject {
            put("operationName", operation)
            put("variables", variables)
            put("query", query)
        }
        val reply = json.decodeFromString(Reply.serializer(), client.postJson(endpoint, body.toString()))
        if (reply.data == null && !reply.errors.isNullOrEmpty()) throw IOException("JustWatch : ${reply.errors[0].message}")
        return reply.data
    }

    internal companion object {
        val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
            explicitNulls = false
        }

        private const val CONTENT = """
            title originalReleaseYear originalReleaseDate runtime shortDescription fullPath
            genres { shortName translation(language: ${'$'}language) }
            posterUrl(profile: S718, format: JPG)
            backdrops(profile: S1920, format: JPG) { backdropUrl }
            scoring { imdbScore imdbVotes tmdbPopularity tmdbScore tomatoMeter jwRating }
        """

        private const val OFFERS = """
            offers(country: ${'$'}country, platform: WEB, filter: { bestOnly: true }) {
                monetizationType standardWebURL availableTo dateCreated
                package { packageId clearName technicalName shortName icon(profile: S100, format: PNG) }
            }
        """

        private const val CHARTS = """
            streamingCharts(country: ${'$'}country) { edges { streamingChartInfo { rank trend daysInTop10 } } }
        """

        private const val SEASONS = """
            seasons(sortDirection: DESC) {
                totalEpisodeCount
                content(country: ${'$'}country, language: ${'$'}language) { seasonNumber originalReleaseYear originalReleaseDate }
            }
        """

        private const val CARD = """
            fragment Card on MovieOrShowOrSeason {
                id objectType
                content(country: ${'$'}country, language: ${'$'}language) {
                    $CONTENT
                    ... on MovieOrShowContent { originalTitle ageCertification }
                    ... on SeasonContent { seasonNumber }
                }
                $CHARTS
                $OFFERS
                ... on Show { totalSeasonCount $SEASONS }
                ... on Season {
                    totalEpisodeCount
                    show { id objectType content(country: ${'$'}country, language: ${'$'}language) { $CONTENT originalTitle ageCertification } }
                }
            }
        """

        val POPULAR = """
            query GetPopularTitles(${'$'}country: Country!, ${'$'}language: Language!, ${'$'}first: Int!, ${'$'}offset: Int, ${'$'}sort: PopularTitlesSorting!, ${'$'}filter: TitleFilter) {
                popularTitles(country: ${'$'}country, filter: ${'$'}filter, first: ${'$'}first, offset: ${'$'}offset, sortBy: ${'$'}sort, sortRandomSeed: 0) {
                    totalCount
                    edges { node { ...Card } }
                }
            }
            $CARD
        """.trimIndent()

        val NEW = """
            query GetNewTitles(${'$'}country: Country!, ${'$'}language: Language!, ${'$'}first: Int!, ${'$'}date: Date!, ${'$'}filter: TitleFilter) {
                newTitles(country: ${'$'}country, date: ${'$'}date, filter: ${'$'}filter, first: ${'$'}first, pageType: NEW, priceDrops: false) {
                    totalCount
                    edges {
                        newOffer(platform: WEB) {
                            monetizationType standardWebURL availableTo dateCreated
                            package { packageId clearName technicalName shortName icon(profile: S100, format: PNG) }
                        }
                        node { ...Card }
                    }
                }
            }
            $CARD
        """.trimIndent()

        val UPCOMING = """
            query GetUpcomingTitles(${'$'}country: Country!, ${'$'}language: Language!, ${'$'}first: Int!, ${'$'}after: String, ${'$'}date: Date!, ${'$'}filter: TitleFilter) {
                newTitles(country: ${'$'}country, date: ${'$'}date, filter: ${'$'}filter, first: ${'$'}first, after: ${'$'}after, pageType: UPCOMING, priceDrops: false) {
                    pageInfo { hasNextPage endCursor }
                    edges {
                        node {
                            ... on MovieOrShowOrSeason {
                                content(country: ${'$'}country, language: ${'$'}language) {
                                    upcomingReleases(releaseTypes: [DIGITAL]) { releaseDate releaseType label package { packageId clearName shortName icon(profile: S100, format: PNG) } }
                                }
                            }
                            ...Card
                        }
                    }
                }
            }
            $CARD
        """.trimIndent()

        private const val CLIPS = """
            clips { sourceUrl externalId provider name }
            dailymotion: clips(providers: [DAILYMOTION]) { sourceUrl externalId provider name }
        """

        private const val RELEASES = """
            upcomingReleases { releaseDate releaseType label package { packageId clearName shortName icon(profile: S100, format: PNG) } }
        """

        val DETAILS = """
            query GetNodeTitleDetails(${'$'}id: ID!, ${'$'}country: Country!, ${'$'}language: Language!) {
                node(id: ${'$'}id) {
                    ... on MovieOrShowOrSeason {
                        id objectType
                        content(country: ${'$'}country, language: ${'$'}language) {
                            $CONTENT
                            $CLIPS
                            $RELEASES
                            ... on MovieOrShowContent {
                                originalTitle ageCertification productionCountries
                                credits { role name characterName portraitUrl(profile: S332) }
                            }
                            ... on SeasonContent { seasonNumber }
                        }
                        french: content(country: ${'$'}country, language: "fr") { title shortDescription genres { shortName translation(language: "fr") } $CLIPS }
                        spanishClips: content(country: ${'$'}country, language: "es") { $CLIPS }
                        englishClips: content(country: ${'$'}country, language: "en") { $CLIPS }
                        $CHARTS
                        $OFFERS
                    }
                    ... on Show { totalSeasonCount $SEASONS }
                    ... on Season { totalEpisodeCount show { id objectType content(country: ${'$'}country, language: ${'$'}language) { $CONTENT originalTitle ageCertification } } }
                }
            }
        """.trimIndent()

        val PACKAGES = """
            query GetPackages(${'$'}country: Country!) {
                packages(country: ${'$'}country, platform: WEB, includeAddons: false) { packageId clearName technicalName shortName icon(profile: S100, format: PNG) }
            }
        """.trimIndent()
    }
}
