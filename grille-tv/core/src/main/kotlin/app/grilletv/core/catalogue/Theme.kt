package app.grilletv.core.catalogue

import app.grilletv.core.guide.Genre

enum class Country(val label: String) {
    FRANCE("France"),
    SPAIN("Espagne"),
}

/** Bouquets proposés en filtre au-dessus de la grille, dans leur ordre d'affichage. */
enum class Theme(val label: String, val defaultGenre: Genre = Genre.OTHER) {
    TNT("TNT"),
    TDT("TDT"),
    CANAL_PLUS("Canal+"),
    MOVISTAR("Movistar Plus+"),
    CINEMA("Cinéma & séries", Genre.SERIES),
    SPORT("Sport", Genre.SPORT),
    NEWS("Info", Genre.NEWS),
    KIDS("Jeunesse", Genre.KIDS),
    DISCOVERY("Découverte", Genre.DOCUMENTARY),
    MUSIC("Musique", Genre.MUSIC),
    REGIONS("Régions"),
    LOCAL("Locales"),
    OVERSEAS("Outre-mer"),
    FRANCOPHONE("Belgique, Suisse, Monaco"),
    INTERNATIONAL("International"),
    ONLINE("Gratuites en ligne"),
    ADULT("Adultes", Genre.ADULT),
    ;

    val bit: Int get() = 1 shl ordinal
}
