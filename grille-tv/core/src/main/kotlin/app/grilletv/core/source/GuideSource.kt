package app.grilletv.core.source

import app.grilletv.core.catalogue.ChannelCatalogue
import app.grilletv.core.catalogue.ChannelIdentity
import app.grilletv.core.catalogue.Country
import app.grilletv.core.catalogue.SpanishChannels

/** Guides téléchargés par l'application : où les prendre, comment les lire, quelles chaînes ils décrivent. */
enum class GuideSource(
    val id: String,
    val title: String,
    val provider: String,
    val homepage: String,
    val country: Country,
    /** Adresses équivalentes, essayées dans l'ordre. */
    val urls: List<String>,
    /** Délai minimal entre deux vérifications automatiques. */
    val checkEveryMinutes: Int,
    /** Taille approximative du téléchargement, pour la barre de progression. */
    val expectedBytes: Long,
) {
    FRANCE(
        id = "fr",
        title = "Chaînes françaises",
        provider = "AGENCE BUZZLE",
        homepage = "https://github.com/AGENCE-BUZZLE/epg",
        country = Country.FRANCE,
        urls = listOf(
            "https://raw.githubusercontent.com/AGENCE-BUZZLE/epg/data/fr/xmltv.xml.gz",
            "https://cdn.jsdelivr.net/gh/AGENCE-BUZZLE/epg@data/fr/xmltv.xml.gz",
        ),
        checkEveryMinutes = 10,
        expectedBytes = 12_000_000,
    ),
    SPAIN(
        id = "es",
        title = "Chaînes espagnoles",
        provider = "dobleM",
        homepage = "https://github.com/davidmuma/EPG_dobleM",
        country = Country.SPAIN,
        urls = listOf(
            "https://raw.githubusercontent.com/davidmuma/EPG_dobleM/master/guiafanart_sincolor.xml.gz",
            "https://cdn.jsdelivr.net/gh/davidmuma/EPG_dobleM@master/guiafanart_sincolor.xml.gz",
        ),
        checkEveryMinutes = 10,
        expectedBytes = 5_600_000,
    ),
    SAMSUNG_SPAIN("es-samsung", "Samsung TV Plus Espagne", "i.mjh.nz", ONLINE_PAGE, Country.SPAIN, onlineUrls("SamsungTVPlus"), 60, 950_000),
    PLUTO_SPAIN("es-pluto", "Pluto TV Espagne", "i.mjh.nz", ONLINE_PAGE, Country.SPAIN, onlineUrls("PlutoTV"), 60, 430_000),
    PLEX_SPAIN("es-plex", "Plex Espagne", "i.mjh.nz", ONLINE_PAGE, Country.SPAIN, onlineUrls("Plex"), 60, 850_000),
    ;

    fun dialect(): Dialect = when (this) {
        FRANCE -> FrenchDialect()
        SPAIN -> SpanishDialect()
        else -> OnlineDialect()
    }

    fun identify(id: String, name: String, logo: String): ChannelIdentity = when (this) {
        FRANCE -> ChannelCatalogue.french(id, name, logo)
        SPAIN -> ChannelCatalogue.spanish(id, name, logo)
        SAMSUNG_SPAIN -> ChannelCatalogue.online(id, name, logo, country, "Samsung TV Plus")
        PLUTO_SPAIN -> ChannelCatalogue.online(id, name, logo, country, "Pluto TV")
        PLEX_SPAIN -> ChannelCatalogue.online(id, name, logo, country, "Plex")
    }

    fun accepts(id: String): Boolean = this != SPAIN || SpanishChannels.accepts(id)
}

private const val ONLINE_PAGE = "https://github.com/matthuisman/i.mjh.nz"

private fun onlineUrls(service: String): List<String> = listOf(
    "https://raw.githubusercontent.com/matthuisman/i.mjh.nz/master/$service/es.xml.gz",
    "https://cdn.jsdelivr.net/gh/matthuisman/i.mjh.nz@master/$service/es.xml.gz",
)
