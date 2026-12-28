package app.grilletv.core.guide

/** Famille d'un programme : elle fixe sa couleur dans la grille et la rubrique où il peut être mis en avant. */
enum class Genre(val label: String) {
    OTHER("Programme"),
    FILM("Film"),
    SERIES("Série"),
    SPORT("Sport"),
    NEWS("Info"),
    DOCUMENTARY("Documentaire"),
    ENTERTAINMENT("Divertissement"),
    KIDS("Jeunesse"),
    MUSIC("Musique"),
    MAGAZINE("Magazine"),
    ADULT("Adulte"),
    ;

    companion object {
        private val ALL = values()
        fun of(ordinal: Int): Genre = ALL.getOrElse(ordinal) { OTHER }
    }
}
