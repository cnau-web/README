package app.grilletv.core.streaming

/** Traduit une réponse de JustWatch en [Title], en comblant les manques par ce qui est disponible. */
internal object TitleReader {

    private const val IMAGES = "https://images.justwatch.com"

    fun read(node: Node, region: Region): Title? {
        val id = node.id ?: return null
        val content = node.content ?: return null
        val kind = when (node.objectType) {
            "MOVIE" -> TitleKind.MOVIE
            "SHOW" -> TitleKind.SHOW
            "SHOW_SEASON", "SEASON" -> TitleKind.SEASON
            else -> return null
        }
        val show = node.show?.content
        val name = (if (kind == TitleKind.SEASON) show?.title else null) ?: content.title ?: return null
        val french = node.french
        val chart = node.streamingCharts?.edges?.firstOrNull()?.streamingChartInfo
        val scoring = content.scoring?.takeIf { it.imdbScore != null || it.tmdbPopularity != null } ?: show?.scoring
        val credits = content.credits.orEmpty()

        return Title(
            id = id,
            kind = kind,
            name = name,
            originalName = (content.originalTitle ?: show?.originalTitle).orEmpty().takeIf { it != name }.orEmpty(),
            year = content.originalReleaseYear ?: show?.originalReleaseYear ?: 0,
            releaseDate = content.originalReleaseDate.orEmpty().take(10),
            minutes = content.runtime ?: 0,
            synopsis = clean(french?.shortDescription) ?: clean(content.shortDescription) ?: clean(show?.shortDescription) ?: "",
            genres = genres(french?.genres ?: content.genres ?: show?.genres),
            certification = (content.ageCertification ?: show?.ageCertification).orEmpty(),
            countries = content.productionCountries.orEmpty().map(::country),
            poster = image(content.posterUrl ?: show?.posterUrl, "s718"),
            backdrops = (content.backdrops?.takeIf { it.isNotEmpty() } ?: show?.backdrops).orEmpty().mapNotNull { b -> image(b.backdropUrl, "s1920").takeIf { it.isNotEmpty() } }.take(6),
            scores = Scores(
                imdb = scoring?.imdbScore?.toFloat() ?: 0f,
                imdbVotes = scoring?.imdbVotes?.toInt() ?: 0,
                tmdb = scoring?.tmdbScore?.toFloat() ?: 0f,
                popularity = scoring?.tmdbPopularity?.toFloat() ?: 0f,
                tomatoes = scoring?.tomatoMeter?.toInt() ?: 0,
                justWatch = scoring?.jwRating?.let { Math.round(it * 100).toInt() } ?: 0,
            ),
            seasonNumber = content.seasonNumber ?: 0,
            seasonCount = node.totalSeasonCount ?: 0,
            episodeCount = node.totalEpisodeCount ?: 0,
            showId = node.show?.id.orEmpty(),
            offers = node.offers.orEmpty().mapNotNull(::offer),
            chartRank = chart?.rank ?: 0,
            chartTrend = chart?.trend.orEmpty(),
            daysInTop10 = chart?.daysInTop10 ?: 0,
            releases = content.upcomingReleases.orEmpty().mapNotNull(::release).distinctBy { it.date + it.platform }.sortedBy { it.date },
            trailers = trailers(node, region),
            cast = credits.filter { it.role == "ACTOR" && !it.name.isNullOrBlank() }.distinctBy { it.name }.take(20).map {
                Person(it.name.orEmpty().trim(), it.characterName.orEmpty().trim(), image(it.portraitUrl, "s332"))
            },
            directors = names(credits, "DIRECTOR"),
            writers = names(credits, "SCREENPLAY", "WRITER", "AUTHOR"),
            page = content.fullPath?.let { "https://www.justwatch.com$it" }.orEmpty(),
        )
    }

    private fun names(credits: List<Credit>, vararg roles: String): List<String> =
        credits.filter { it.role in roles }.mapNotNull { it.name?.trim()?.takeIf(String::isNotEmpty) }.distinct().take(4)

    fun offer(node: OfferNode): Offer? {
        val platform = node.platform ?: return null
        val kind = when (node.monetizationType) {
            "FLATRATE", "FLATRATE_AND_BUY" -> OfferKind.SUBSCRIPTION
            "FREE" -> OfferKind.FREE
            "ADS" -> OfferKind.ADS
            "RENT" -> OfferKind.RENT
            "BUY" -> OfferKind.BUY
            "CINEMA" -> OfferKind.CINEMA
            else -> return null
        }
        return Offer(
            platform = platform.clearName ?: return null,
            code = platform.shortName.orEmpty(),
            kind = kind,
            icon = image(platform.icon, "s100"),
            url = node.standardWebURL.orEmpty(),
            until = node.availableTo.orEmpty().take(10),
            since = node.dateCreated.orEmpty().take(10),
        )
    }

    private fun release(node: Upcoming): Release? {
        val date = node.releaseDate?.take(10)?.takeIf { it.length == 10 } ?: return null
        return Release(date, node.platform?.clearName.orEmpty(), node.platform?.shortName.orEmpty(), image(node.platform?.icon, "s100"), if (node.releaseType == "THEATRICAL") "Au cinéma" else "")
    }

    /** Bandes-annonces en français d'abord, puis dans la langue du pays, puis en version originale. */
    private fun trailers(node: Node, region: Region): List<Trailer> {
        val byLanguage = listOf(
            "fr" to node.french,
            region.language to node.content,
            "es" to node.spanishClips,
            "en" to node.englishClips,
        )
        val out = LinkedHashMap<String, Trailer>()
        for ((language, content) in byLanguage) {
            for (clip in content?.clips.orEmpty() + content?.dailymotion.orEmpty()) {
                val videoId = clip.externalId?.trim().orEmpty()
                val url = when {
                    clip.provider == "YOUTUBE" && YOUTUBE_ID.matches(videoId) -> "https://www.youtube.com/watch?v=$videoId"
                    clip.provider == "DAILYMOTION" && videoId.isNotEmpty() -> "https://www.dailymotion.com/video/$videoId"
                    clip.sourceUrl.orEmpty().startsWith("https://") -> clip.sourceUrl.orEmpty()
                    else -> continue
                }
                if (url !in out) out[url] = Trailer(clip.name?.trim().orEmpty().ifEmpty { "Bande-annonce" }, clip.provider.orEmpty(), videoId, url, language)
            }
        }
        return out.values.take(8)
    }

    /** Certaines adresses gardent leurs jokers : « /poster/123/{profile}/titre.{format} ». */
    fun image(path: String?, profile: String): String {
        if (path.isNullOrBlank()) return ""
        val filled = path.replace("{profile}", profile).replace("{format}", "jpg")
        return if (filled.startsWith("http")) filled else IMAGES + filled
    }

    private fun clean(text: String?): String? = text?.trim()?.takeIf { it.length > 3 }

    private fun genres(nodes: List<GenreNode>?): List<String> =
        nodes.orEmpty().mapNotNull { FRENCH_GENRES[it.shortName] ?: it.translation }.distinct().take(4)

    private fun country(code: String): String = java.util.Locale("", code).getDisplayCountry(java.util.Locale.FRENCH).ifEmpty { code }

    private val YOUTUBE_ID = Regex("[A-Za-z0-9_-]{11}")

    private val FRENCH_GENRES = mapOf(
        "act" to "Action et aventure", "ani" to "Animation", "cmy" to "Comédie", "crm" to "Policier", "doc" to "Documentaire", "drm" to "Drame", "eur" to "Cinéma européen",
        "fml" to "Famille", "fnt" to "Fantastique", "hrr" to "Horreur", "hst" to "Histoire", "msc" to "Musique", "rly" to "Téléréalité", "rma" to "Romance", "scf" to "Science-fiction",
        "spt" to "Sport", "trl" to "Thriller", "war" to "Guerre", "wsn" to "Western",
    )
}
