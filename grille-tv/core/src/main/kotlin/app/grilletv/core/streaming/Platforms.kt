package app.grilletv.core.streaming

import app.grilletv.core.guide.Folding

/** Une plateforme proposée en filtre dans le menu Streaming. */
class Platform(
    val label: String,
    /** Couleur de marque, pour l'étiquette. */
    val color: Long,
    val regions: Set<Region>,
    /** Codes JustWatch connus, utilisés si la liste officielle ne peut être consultée. */
    val codes: List<String>,
    private val names: Regex,
) {
    fun matches(clearName: String): Boolean = names.matches(Folding.fold(clearName))

    override fun toString(): String = label
}

object Platforms {
    private val BOTH = setOf(Region.FRANCE, Region.SPAIN)
    private val FR = setOf(Region.FRANCE)
    private val ES = setOf(Region.SPAIN)

    val ALL = listOf(
        Platform("Netflix", 0xFFE50914, BOTH, listOf("nfx"), Regex("netflix(?: (?:basic|standard) with ads)?")),
        Platform("Prime Video", 0xFF00A8E1, BOTH, listOf("prv", "amp"), Regex("amazon prime video(?: with ads)?")),
        Platform("Disney+", 0xFF1F5FE0, BOTH, listOf("dnp"), Regex("disney plus")),
        Platform("HBO Max", 0xFF8A5CF6, BOTH, listOf("mxx"), Regex("(?:hbo )?max")),
        Platform("Apple TV+", 0xFFB8BCC4, BOTH, listOf("atp"), Regex("apple tv(?: plus)?")),
        Platform("Paramount+", 0xFF0A6CFF, FR, listOf("pmp"), Regex("paramount plus(?: (?:essential|premium|basic with ads))?")),
        Platform("SkyShowtime", 0xFF7B4DFF, ES, listOf("sst"), Regex("skyshowtime")),
        Platform("Canal+", 0xFFDADDE3, FR, listOf("cpd"), Regex("canal(?: plus)?(?: series)?")),
        Platform("Movistar Plus+", 0xFF19B5FE, ES, listOf("mvs"), Regex("movistar plus(?: ficcion total)?")),
        Platform("Crunchyroll", 0xFFF47521, BOTH, listOf("cru"), Regex("crunchyroll")),
        Platform("Filmin", 0xFF35C28B, ES, listOf("fil"), Regex("filmin(?: plus)?")),
        Platform("atresplayer", 0xFFFF6B2C, ES, listOf("atr"), Regex("atres ?player")),
        Platform("RTVE Play", 0xFFFF9A3C, ES, listOf("rtv"), Regex("rtve(?: play)?")),
        Platform("Arte", 0xFFFA481C, FR, listOf("art"), Regex("arte")),
        Platform("france.tv", 0xFF4F8DFF, FR, listOf("ftv"), Regex("france ?tv(?:slash)?")),
        Platform("TF1+", 0xFF3D6BFF, FR, listOf("tf1"), Regex("tf1(?: plus)?")),
        Platform("M6+", 0xFFE8C34A, FR, listOf("m6p"), Regex("m6(?: plus)?|6play")),
        Platform("ADN", 0xFF2AA9FF, FR, listOf("adn"), Regex("animation digital network")),
    )

    fun of(region: Region): List<Platform> = ALL.filter { region in it.regions }
}
