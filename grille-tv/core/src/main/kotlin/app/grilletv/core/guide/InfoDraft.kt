package app.grilletv.core.guide

/** Description d'un programme sous une forme commune à toutes les sources, avant son enregistrement. */
class InfoDraft {
    var title = ""
    var episodeTitle = ""
    var description = ""
    var image = ""
    var country = ""
    var genre = Genre.OTHER
    var labels = ""
    var season = 0
    var episode = 0
    var year = 0

    /** Âge conseillé, -1 si le guide ne le précise pas. */
    var age = -1

    /** Note sur 100, 0 si inconnue. */
    var stars = 0
    var rerun = false
    var premiere = false
    var live = false

    /** Programme de remplissage : « Fin des programmes », « Pas de diffusion »… */
    var filler = false
    val categories = ArrayList<String>()
    var directors = ""
    var actors = ""
    var writers = ""
    var presenters = ""

    fun clear() {
        title = ""
        episodeTitle = ""
        description = ""
        image = ""
        country = ""
        genre = Genre.OTHER
        labels = ""
        season = 0
        episode = 0
        year = 0
        age = -1
        stars = 0
        rerun = false
        premiere = false
        live = false
        filler = false
        categories.clear()
        directors = ""
        actors = ""
        writers = ""
        presenters = ""
    }
}
