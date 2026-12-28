package app.grilletv.core.xmltv

/** Contenu brut d'un `<programme>`, tel que le guide l'écrit. L'objet est réutilisé d'un programme à l'autre. */
class RawInfo {
    var title = ""
    var subTitle = ""
    var description = ""
    var image = ""
    var date = ""
    var country = ""
    var rating = ""
    var starRating = ""

    /** `episode-num` au format `xmltv_ns` ("0.4.0/1", numéroté à partir de zéro). */
    var episodeNs = ""

    /** `episode-num` lisible ("S01E05"). */
    var episodeText = ""
    var rerun = false
    var premiere = false
    val categories = ArrayList<String>()
    val directors = ArrayList<String>()
    val actors = ArrayList<String>()
    val writers = ArrayList<String>()
    val presenters = ArrayList<String>()

    fun parse(buffer: ByteArray, from: Int, to: Int) {
        reset()
        XmlChildren(buffer, from, to).forEach { e ->
            when {
                e.named("title") -> if (title.isEmpty()) title = e.text()
                e.named("sub-title") -> if (subTitle.isEmpty()) subTitle = e.text()
                e.named("desc") -> if (description.isEmpty()) description = e.text()
                e.named("category") -> e.text().let { if (it.isNotEmpty()) categories.add(it) }
                e.named("icon") -> if (image.isEmpty()) image = e.attribute("src")
                e.named("episode-num") -> when (e.attribute("system")) {
                    "xmltv_ns" -> episodeNs = e.text()
                    "onscreen", "" -> episodeText = e.text()
                }
                e.named("date") -> date = e.text()
                e.named("country") -> if (country.isEmpty()) country = e.text()
                e.named("previously-shown") -> rerun = true
                e.named("premiere") || e.named("new") -> premiere = true
                e.named("rating") -> if (rating.isEmpty()) rating = value(e)
                e.named("star-rating") -> if (starRating.isEmpty()) starRating = value(e)
                e.named("credits") -> e.children().forEach { person ->
                    val name = person.text()
                    if (name.isNotEmpty()) when {
                        person.named("director") -> directors.add(name)
                        person.named("actor") || person.named("guest") -> actors.add(name)
                        person.named("writer") || person.named("adapter") -> writers.add(name)
                        person.named("presenter") || person.named("commentator") -> presenters.add(name)
                    }
                }
            }
        }
    }

    private fun value(e: XmlChildren): String {
        var v = ""
        e.children().forEach { if (v.isEmpty() && it.named("value")) v = it.text() }
        return v
    }

    private fun reset() {
        title = ""
        subTitle = ""
        description = ""
        image = ""
        date = ""
        country = ""
        rating = ""
        starRating = ""
        episodeNs = ""
        episodeText = ""
        rerun = false
        premiere = false
        categories.clear()
        directors.clear()
        actors.clear()
        writers.clear()
        presenters.clear()
    }
}
