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
        // « Saison 2 » ne dit pas de quelle série il s'agit : à défaut du titre local, on prend l'original.
        val name = (if (kind == TitleKind.SEASON) show?.title ?: show?.originalTitle ?: return null else content.title)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        // Une saison sans date n'est pas forcément sortie : seules les saisons datées font foi.
        val seasons = node.seasons.orEmpty().mapNotNull { s ->
            val number = s.content?.seasonNumber?.takeIf { it > 0 } ?: return@mapNotNull null
            val date = s.content.originalReleaseDate?.take(10)?.takeIf { it.length == 10 } ?: return@mapNotNull null
            Season(number, date, s.totalEpisodeCount ?: 0)
        }.sortedByDescending { it.date }.take(4)
        val french = node.french
        val chart = node.streamingCharts?.edges?.firstOrNull()?.streamingChartInfo
        val scoring = content.scoring?.takeIf { it.imdbScore != null || it.tmdbPopularity != null } ?: show?.scoring
        val credits = content.credits.orEmpty()

        return Title(
            id = id,
            kind = kind,
            name = name,
            originalName = (content.originalTitle ?: show?.originalTitle).orEmpty().trim().takeIf { it != name }.orEmpty(),
            year = content.originalReleaseYear ?: show?.originalReleaseYear ?: 0,
            releaseDate = content.originalReleaseDate.orEmpty().take(10),
            minutes = content.runtime ?: 0,
            synopsis = synopsis(clean(french?.shortDescription) ?: clean(content.shortDescription), clean(show?.shortDescription)),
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
            episodeCount = node.totalEpisodeCount ?: node.seasons.orEmpty().sumOf { it.totalEpisodeCount ?: 0 },
            seasons = seasons,
            showId = node.show?.id.orEmpty(),
            offers = Platforms.tidy(node.offers.orEmpty().mapNotNull(::offer)),
            chartRank = chart?.rank ?: 0,
            chartTrend = chart?.trend.orEmpty(),
            daysInTop10 = chart?.daysInTop10 ?: 0,
            releases = releases(content.upcomingReleases.orEmpty().mapNotNull(::release)),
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
            platform = Platforms.label(platform.clearName ?: return null),
            code = platform.shortName.orEmpty(),
            kind = kind,
            icon = image(platform.icon, "s100"),
            url = node.standardWebURL.orEmpty(),
            until = node.availableTo.orEmpty().take(10),
            since = node.dateCreated.orEmpty().take(10),
        )
    }

    /** Une date précise l'emporte sur une période ; un revendeur s'efface devant la plateforme elle-même. */
    private fun releases(all: List<Release>): List<Release> {
        val direct = all.filter { " via " !in it.platform }.mapTo(HashSet()) { it.platform }
        return all.filter { " via " !in it.platform || it.platform.substringBefore(" via ") !in direct }
            .sortedWith(compareBy({ !it.isDated }, { it.date }))
            .distinctBy { it.platform + it.cinema }
            .sortedBy { it.date }
    }

    /** « En 2027 », « Au printemps 2027 », « En mars 2027 » : l'annonce ne donne pas toujours le jour. */
    private fun period(label: String, date: String): String {
        val year = date.take(4)
        return when (label) {
            "YEAR" -> "En $year"
            "SPRING" -> "Au printemps $year"
            "SUMMER" -> "À l’été $year"
            "FALL", "AUTUMN" -> "À l’automne $year"
            "WINTER" -> "En hiver $year"
            "QUARTER" -> "Au ${(date.substring(5, 7).toIntOrNull() ?: 1).minus(1) / 3 + 1}e trimestre $year".replace("1e ", "1er ")
            "MONTH" -> "En " + (MONTHS.getOrNull((date.substring(5, 7).toIntOrNull() ?: 0) - 1) ?: return "En $year") + " $year"
            else -> ""
        }
    }

    private val MONTHS = listOf("janvier", "février", "mars", "avril", "mai", "juin", "juillet", "août", "septembre", "octobre", "novembre", "décembre")

    private fun release(node: Upcoming): Release? {
        val date = node.releaseDate?.take(10)?.takeIf { it.length == 10 } ?: return null
        return Release(date, node.platform?.clearName?.let(Platforms::label).orEmpty(), node.platform?.shortName.orEmpty(), image(node.platform?.icon, "s100"), period(node.label.orEmpty(), date), node.releaseType == "THEATRICAL")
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
        val title = node.content?.title.orEmpty()
        for ((language, content) in byLanguage) {
            for (clip in content?.clips.orEmpty() + content?.dailymotion.orEmpty()) {
                val videoId = clip.externalId?.trim().orEmpty()
                val url = when {
                    clip.provider == "YOUTUBE" && YOUTUBE_ID.matches(videoId) -> "https://www.youtube.com/watch?v=$videoId"
                    clip.provider == "DAILYMOTION" && videoId.isNotEmpty() -> "https://www.dailymotion.com/video/$videoId"
                    clip.sourceUrl.orEmpty().startsWith("https://") -> clip.sourceUrl.orEmpty()
                    else -> continue
                }
                if (url !in out) out[url] = Trailer(clip.name?.trim().orEmpty().takeIf { it.isNotEmpty() && !it.equals(title, ignoreCase = true) } ?: "Bande-annonce", clip.provider.orEmpty(), videoId, url, language)
            }
        }
        return out.values.take(8)
    }

    /** Certaines adresses gardent leurs jokers : « /poster/123/{profile}/titre.{format} ». */
    fun image(path: String?, profile: String): String {
        if (path.isNullOrBlank()) return ""
        // WebP : deux fois plus léger que le JPEG, et lisible partout. L'AVIF des portraits ne l'est que depuis Android 12.
        val filled = path.replace("{profile}", profile).replace("{format}", "webp").replace(FORMAT, ".webp")
        return if (filled.startsWith("http")) filled else IMAGES + filled
    }

    /** Le résumé d'une saison arrive en anglais tant qu'il n'est pas traduit : celui de la série vaut alors mieux. */
    private fun synopsis(own: String?, show: String?): String = when {
        own == null -> show.orEmpty()
        show != null && isEnglish(own) && !isEnglish(show) -> show
        else -> own
    }

    internal fun isEnglish(text: String): Boolean {
        val padded = " " + text.lowercase() + " "
        return ENGLISH.count { padded.contains(it) } >= 2 && LATIN.none { padded.contains(it) }
    }

    private val ENGLISH = listOf(" the ", " and ", " of ", " his ", " her ", " their ", " with ", " who ", " from ", " to ", " is ", " are ", " for ", " a ")
    private val LATIN = listOf(" les ", " des ", " une ", " dans ", " est ", " et ", " du ", " el ", " los ", " las ", " una ", " del ", " por ", " que ", " su ", " y ")

    private fun clean(text: String?): String? = text?.trim()?.takeIf { it.length > 3 }

    private fun genres(nodes: List<GenreNode>?): List<String> =
        nodes.orEmpty().mapNotNull { FRENCH_GENRES[it.shortName] ?: it.translation }.distinct().take(4)

    private fun country(code: String): String = java.util.Locale("", code).getDisplayCountry(java.util.Locale.FRENCH).ifEmpty { code }

    private val YOUTUBE_ID = Regex("[A-Za-z0-9_-]{11}")
    private val FORMAT = Regex("""\.(?:avif|jpe?g)$""")

    private val FRENCH_GENRES = mapOf(
        "act" to "Action et aventure", "ani" to "Animation", "cmy" to "Comédie", "crm" to "Policier", "doc" to "Documentaire", "drm" to "Drame", "eur" to "Cinéma européen",
        "fml" to "Famille", "fnt" to "Fantastique", "hrr" to "Horreur", "hst" to "Histoire", "msc" to "Musique", "rly" to "Téléréalité", "rma" to "Romance", "scf" to "Science-fiction",
        "spt" to "Sport", "trl" to "Thriller", "war" to "Guerre", "wsn" to "Western",
    )
}
