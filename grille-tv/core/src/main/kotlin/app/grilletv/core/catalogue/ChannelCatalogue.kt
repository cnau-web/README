package app.grilletv.core.catalogue

import app.grilletv.core.guide.Folding
import app.grilletv.core.guide.Genre
import app.grilletv.core.xmltv.XmlText

/** Ce que l'on sait d'une chaîne, indépendamment de ses programmes. */
class ChannelIdentity(
    val name: String,
    val country: Country,
    /** Bouquets de la chaîne ; le premier est le principal et fixe sa place dans la liste complète. */
    val themes: List<Theme>,
    /** Position dans son bouquet principal. */
    val rank: Int,
    val logo: String,
    /** Numéro sur la TNT française ou la TDT espagnole, 0 sinon. */
    val number: Int,
    /** Poids de la chaîne dans les sélections : une grande chaîne expose ses programmes phares. */
    val prestige: Int,
    /** Plateforme de diffusion pour les chaînes en ligne ("Pluto TV"…), vide sinon. */
    val platform: String,
    /** Reprise d'une autre antenne (décrochage régional, « +1 ») : ignorée dans les sélections. */
    val echo: Boolean,
) {
    val themeBits: Int = themes.fold(0) { bits, theme -> bits or theme.bit }
}

object ChannelCatalogue {

    private const val LOGOS = "https://raw.githubusercontent.com/tv-logo/tv-logos/main/countries/france/"

    private class Entry(val name: String, val logo: String, val themes: List<Theme>, val rank: Int)

    private val french: Map<String, Entry> by lazy { parse(FrenchChannels.TABLE, withLogo = true) }
    private val spanish: Map<String, Entry> by lazy { parse(SpanishChannels.TABLE, withLogo = false) }

    private fun parse(table: String, withLogo: Boolean): Map<String, Entry> {
        val out = HashMap<String, Entry>()
        var theme = Theme.TNT
        var rank = 0
        for (raw in table.lineSequence()) {
            val line = raw.trim()
            if (line.isEmpty()) continue
            if (line[0] == '#') {
                theme = Theme.valueOf(line.substring(1))
                rank = 0
                continue
            }
            val cells = line.split('|')
            val logo = if (withLogo) cells.getOrElse(2) { "" } else ""
            val extras = cells.getOrElse(if (withLogo) 3 else 2) { "" }.split(',').filter { it.isNotEmpty() }.map { Theme.valueOf(it) }
            out[cells[0]] = Entry(cells.getOrElse(1) { "" }, logo, listOf(theme) + extras, rank++)
        }
        return out
    }

    /** Chaînes phares, par ordre d'exposition. */
    private val PRESTIGE = mapOf(
        "TF1.fr" to 22, "France2.fr" to 20, "M6.fr" to 19, "France3.fr" to 17, "Arte.fr" to 17, "France5.fr" to 13, "France4.fr" to 11, "W9.fr" to 12, "TMC.fr" to 13,
        "NT1.fr" to 10, "Gulli.fr" to 9, "CStar.fr" to 6, "T18.fr" to 8, "NOVO19.fr" to 8, "TF1SeriesFilms.fr" to 10, "6ter.fr" to 9, "Numero23.fr" to 8, "Cherie25.fr" to 7, "RMCDecouverte.fr" to 8,
        "ParisPremiere.fr" to 9, "CanalPlus.fr" to 22, "CanalPlusBoxOffice.fr" to 19, "CanalPlusCinema.fr" to 15, "CanalPlusGrandEcran.fr" to 14, "CanalPlusSeries.fr" to 17, "CinePlusPremier.fr" to 15,
        "CinePlusFrisson.fr" to 12, "CinePlusEmotion.fr" to 11, "CinePlusFamiz.fr" to 11, "CinePlusClub.fr" to 11, "CinePlusClassic.fr" to 9, "PolarPlus.fr" to 10, "CanalPlusSport.fr" to 14, "CanalPlusFoot.fr" to 16,
        "CanalPlusSport360.fr" to 12, "CanalPlusDocs.fr" to 11, "CanalPlusPremierLeague.fr" to 12, "beINSPORTS1.fr" to 16, "beINSPORTS2.fr" to 13, "Ligue1Plus.fr" to 17, "Eurosport1.fr" to 12, "LEquipe21.fr" to 12, "WarnerTV.fr" to 12,
        "13eRue.fr" to 11, "Syfy.fr" to 11, "serieclub.fr" to 9, "Teva.fr" to 9, "RTL9.fr" to 8, "TCM.fr" to 10, "PlanetePlus.fr" to 9, "NationalGeographic.fr" to 10,
        "La 1 HD" to 22, "Antena 3 HD" to 21, "Telecinco HD" to 19, "La Sexta HD" to 17, "Cuatro HD" to 16, "La 2" to 15, "Movistar Plus HD" to 22, "M+ Estrenos HD" to 21, "M+ Originales HD" to 18, "M+ Hits HD" to 15,
        "HBO Max Avances" to 18, "SkyShowtime" to 17, "STAR Channel HD" to 14, "AXN HD" to 14, "AXN Movies HD" to 13, "Warner TV HD" to 13, "Calle 13 HD" to 12, "AMC HD" to 12, "Canal Hollywood HD" to 12, "TCM HD" to 11,
        "SciFi HD" to 11, "Cosmo HD" to 11, "BBC Series" to 10, "M+ Documentales HD" to 12, "M+ LaLiga HD" to 17, "M+ Liga de Campeones HD" to 19, "DAZN LaLiga HD" to 17, "M+ Vamos HD" to 14, "M+ Deportes HD" to 14, "DAZN F1 HD" to 15,
        "DAZN 1 HD" to 14, "Eurosport 1 HD" to 12, "Teledeporte" to 12, "Neox" to 10, "Atreseries" to 9, "FDF" to 8, "Be Mad" to 8, "TRECE" to 8, "DMAX" to 8, "Canal FlixOlé 1" to 9, "TV3" to 11, "Telemadrid" to 9,
        "TVG" to 8, "Canal Sur HD" to 9, "À Punt" to 8, "etb2" to 8, "Aragón TV" to 7, "Clan" to 8, "M+ Drama HD" to 12, "M+ Acción HD" to 12, "M+ Comedia HD" to 12, "M+ Indie HD" to 12, "M+ Clásicos HD" to 10, "M+ Cine Español" to 11,
        "M+ Thriller" to 12, "M+ PopUp" to 11, "M+ PopUp 2" to 10, "M+ Navidad" to 11, "M+ Cero" to 11,
    )

    private fun prestige(id: String, theme: Theme): Int = PRESTIGE[id] ?: when (theme) {
        Theme.CANAL_PLUS, Theme.MOVISTAR -> 9
        Theme.TNT, Theme.TDT, Theme.CINEMA, Theme.SPORT -> 7
        Theme.DISCOVERY, Theme.KIDS, Theme.FRANCOPHONE -> 5
        Theme.NEWS, Theme.MUSIC, Theme.REGIONS -> 3
        else -> 0
    }

    fun french(id: String, guideName: String, guideLogo: String): ChannelIdentity {
        val entry = french[id]
        val name = entry?.name?.ifEmpty { null } ?: tidyName(guideName.ifEmpty { id })
        val platform = when {
            id.startsWith("samsung.") -> "Samsung TV Plus"
            id.startsWith("pluto.") -> "Pluto TV"
            id.startsWith("plex.") -> "Plex"
            else -> ""
        }
        val themes = entry?.themes ?: listOf(
            when {
                platform.isNotEmpty() -> Theme.ONLINE
                id.contains("Eurosport360") -> Theme.SPORT
                FRANCOPHONE.containsMatchIn(id) -> Theme.FRANCOPHONE
                else -> Theme.INTERNATIONAL
            },
        )
        return ChannelIdentity(
            name = name,
            country = Country.FRANCE,
            themes = themes,
            rank = entry?.rank ?: if (platform == "Plex") 3000 else 1000,
            logo = entry?.logo?.takeIf { it.isNotEmpty() }?.let { "$LOGOS$it-fr.png" } ?: guideLogo,
            number = if (entry != null && themes[0] == Theme.TNT && entry.rank < 25) entry.rank + 1 else 0,
            prestige = prestige(id, themes[0]),
            platform = platform,
            echo = themes[0] == Theme.REGIONS || SHIFTED.containsMatchIn(id) || platform.isNotEmpty() || id == "CANAL+.UHD.HDR.fr" || id == "Arte.be",
        )
    }

    fun spanish(id: String, guideName: String, guideLogo: String): ChannelIdentity {
        val entry = spanish[id]
        val name = if (entry != null) entry.name.ifEmpty { id.replace(HD, "") } else tidyName(guideName.ifEmpty { id })
        val themes = entry?.themes ?: SpanishChannels.guess(id)
        return ChannelIdentity(
            name = name,
            country = Country.SPAIN,
            themes = themes,
            rank = entry?.rank ?: 1000,
            logo = guideLogo,
            number = if (entry != null && themes[0] == Theme.TDT && entry.rank < 6) entry.rank + 1 else 0,
            prestige = prestige(id, themes[0]),
            platform = "",
            echo = id.contains("Cataluña") || id.contains("Canarias") || id.contains("Catalunya") || id.contains("euskera") || id.endsWith("HDR") || id.contains(" BAR"),
        )
    }

    fun online(id: String, guideName: String, guideLogo: String, country: Country, platform: String): ChannelIdentity = ChannelIdentity(
        name = tidyName(guideName.ifEmpty { id }),
        country = country,
        themes = listOf(Theme.ONLINE),
        rank = when (platform) {
            "Samsung TV Plus" -> 2000
            "Pluto TV" -> 2400
            else -> 3000
        },
        logo = guideLogo,
        number = 0,
        prestige = 0,
        platform = platform,
        echo = true,
    )

    /** Genre supposé d'un programme sans rubrique, d'après sa chaîne. */
    fun defaultGenre(identity: ChannelIdentity): Genre {
        if (identity.name == "Adult Swim" || identity.name == "Warner TV Next") return Genre.SERIES
        if (Theme.SPORT in identity.themes) return Genre.SPORT
        val main = identity.themes[0]
        if (main == Theme.TNT || main == Theme.TDT) return if (Theme.NEWS in identity.themes) Genre.NEWS else Genre.OTHER
        // Une chaîne de cinéma passe aussi des bandes-annonces et des magazines : on ne préjuge de rien.
        if (main == Theme.CINEMA || main == Theme.CANAL_PLUS || main == Theme.MOVISTAR) return if (Theme.DISCOVERY in identity.themes) Genre.DOCUMENTARY else Genre.OTHER
        return main.defaultGenre
    }

    private val SHIFTED = Regex("""(?i)plus1\.|\+ ?1\b""")
    private val FRANCOPHONE = Regex("""\.(?:be|ch|mc|lu|ca)$""")
    private val HD = Regex("""\s+(?:HD|UHD|FHD)$""")

    private fun tidyName(name: String): String {
        var n = XmlText.clean(name).replace(HD, "").trim()
        if (n.endsWith(".fr")) n = n.removeSuffix(".fr").replace('.', ' ')
        if (n.length > 4 && n.any { it.isLetter() } && n.none { it.isLowerCase() }) {
            n = n.split(' ').joinToString(" ") { word ->
                if (word.length <= 3 || Folding.fold(word) in ACRONYMS) word else word.lowercase().replaceFirstChar { it.uppercase() }
            }
        }
        return n
    }

    private val ACRONYMS = setOf("dsports", "dsports+", "fifa+", "espn", "cnbc", "bbck", "dazn", "tudn", "votv", "ewtn", "cgtn", "wpt", "tnaw", "jail", "cops", "avrupa")
}
