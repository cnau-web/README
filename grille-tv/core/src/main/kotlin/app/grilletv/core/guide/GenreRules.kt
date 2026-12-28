package app.grilletv.core.guide

import java.util.EnumSet
import java.util.concurrent.ConcurrentHashMap

/**
 * Les guides emploient plus de deux mille rubriques différentes, en quatre langues. On en tire
 * deux choses : la famille du programme ([Genre]) et une ou deux précisions en français
 * (« Policier », « Football », « Nature »…).
 */
object GenreRules {

    private class Facts(
        val genre: Genre?,
        /** « Drame » ou « Action » seuls : fiction, sans dire s'il s'agit d'un film ou d'une série. */
        val fiction: Boolean,
        /** « Histoire », « Voyage » : un sujet, qui désigne un documentaire sauf si une autre rubrique parle de fiction. */
        val subject: Boolean,
        val child: Boolean,
        /** « Série d'animation » : pour enfants ou pour adultes, selon la chaîne et l'âge conseillé. */
        val cartoon: Boolean,
        val labels: List<String>,
    )

    private val cache = ConcurrentHashMap<String, Facts>()

    fun classify(info: InfoDraft, minutes: Int, fallback: Genre) {
        val kinds = EnumSet.noneOf(Genre::class.java)
        var fiction = false
        var documentary = false
        var child = false
        var cartoon = false
        val labels = LinkedHashSet<String>()
        for (category in info.categories) {
            val f = facts(category)
            f.genre?.let { kinds.add(it) }
            fiction = fiction || f.fiction
            documentary = documentary || (f.genre == Genre.DOCUMENTARY && !f.subject)
            child = child || f.child
            cartoon = cartoon || f.cartoon
            labels.addAll(f.labels)
        }
        val hasEpisode = info.season > 0 || info.episode > 0
        val serial = hasEpisode || info.episodeTitle.isNotEmpty()
        val genre = when {
            Genre.ADULT in kinds -> Genre.ADULT
            documentary -> Genre.DOCUMENTARY
            Genre.DOCUMENTARY in kinds && Genre.FILM !in kinds && !(fiction && !serial && minutes >= 85) -> Genre.DOCUMENTARY
            Genre.FILM in kinds -> when {
                hasEpisode && minutes < 70 -> if (child) Genre.KIDS else Genre.SERIES
                minutes in 1..34 && "Court métrage" !in labels -> if (child) Genre.KIDS else Genre.MAGAZINE
                else -> Genre.FILM
            }
            Genre.KIDS in kinds && Genre.SERIES in kinds -> if (child) Genre.KIDS else Genre.SERIES
            Genre.KIDS in kinds && cartoon && !child && (info.age >= 10 || fallback == Genre.SERIES) -> Genre.SERIES
            Genre.KIDS in kinds -> if (!child && fiction && !serial && minutes >= 70) Genre.FILM else Genre.KIDS
            Genre.SERIES in kinds -> Genre.SERIES
            Genre.SPORT in kinds -> Genre.SPORT
            Genre.NEWS in kinds -> Genre.NEWS
            Genre.MUSIC in kinds -> Genre.MUSIC
            fiction && Genre.ENTERTAINMENT !in kinds -> if (!serial && minutes in 70..230) Genre.FILM else Genre.SERIES
            Genre.ENTERTAINMENT in kinds -> Genre.ENTERTAINMENT
            Genre.MAGAZINE in kinds -> Genre.MAGAZINE
            else -> fallback
        }
        info.genre = if (genre == Genre.OTHER) fallback else genre
        labels.remove(info.genre.label)
        info.labels = labels.take(3).joinToString(", ")
    }

    private fun facts(category: String): Facts = cache.getOrPut(category) { analyse(category) }

    private fun analyse(category: String): Facts {
        val text = " " + Folding.fold(category) + " "
        fun has(vararg words: String) = words.any { text.contains(it) }

        val child = has(" jeunesse ", " enfant", " infantil", " children ", " kids ", " preescolar", " dessin", " dibujos", "favorite heroes", " juvenil ", " learn ", " tout petits ")
        val magazine = has(" mag ", " magazine", " magacin ", " magazin ", " magazines ", " programa ", " programas ", " emission ", " emissions ")
        val cartoon = has(" animation ", " animacion ", " animated ", " anime ", " manga")
        var subject = false
        val genre = when {
            text == " culture infos " -> null
            has("pornogra", " erotis", " erotic", " erotiq", " adulte ", " adultos ", " charme ", " xxx ") -> Genre.ADULT
            has(" documenta", " doc ", " docu", " dokument", " true crime ", " reportaje", " reportage") -> Genre.DOCUMENTARY
            has(" programa de cine ", " mag cinema ", " magazine cinema ", " magazine du cinema ", " making of ") -> Genre.MAGAZINE
            has(" film", " cinema ", " cine ", " pelicula", " movie", " telefilm", " tele film", " largometraje", " cortometraje", " court metrage ", " courts metrages ") -> Genre.FILM
            has(" serie ", " series ", " feuilleton", " telenovela", " sitcom", " soap ", " novela") ->
                if (child || has(" animation ")) (if (has(" animacion ") && !child) Genre.SERIES else Genre.KIDS) else Genre.SERIES
            has(
                " sport", " deport", " desport", " futbol", " futebol", " football", " soccer", " fussball", " rugby", " tennis", " tenis ", " basket", " baloncesto",
                " cyclisme", " ciclismo", " cycling", " automobilisme", " automovilismo", " motorsport", " motociclismo", " motocyclisme", " golf ", " boxe", " boxing", " handball",
                " balonmano", " volley", " natation", " natacion", " athletisme", " atletismo", " ski ", " skiing", " esqui", " equitation", " equitacion", " hippi", " voile ",
                " vela ", " nauti", " surf", " lucha ", " arts martiaux ", " artes marciales ", " combat", " mma ", " poker", " e sport", " esports", " snooker", " billar",
                " patinage", " patinaje", " triathlon", " triatlon", " biathlon", " cricket", " hockey", " formula one ", " formule 1 ", " darts ", " multisports ", " moteur ", " fitness ",
                " olimpic", " olymp", " saltos de esqui", " skateboard", " footvolley", " padel ", " wrestling", " horse racing ",
            ) -> Genre.SPORT
            has(" fait divers ", " faits divers ") -> Genre.DOCUMENTARY
            has(
                " journal", " info ", " infos ", " information", " informativo", " informacion", " noticias", " news ", " actualite", " actualidad", " meteo", " meteorolog",
                " current affairs ", " politique ", " politica ", " debat politique ", " jt ",
            ) -> Genre.NEWS
            has(" anime ", " manga", " animation ", " animated ") || child -> Genre.KIDS
            has(" musi", " clips", " concert", " concierto", " opera ", " jazz ", " classique ", " clasica ", " danse", " danza", " ballet", " blues ", " pop rock ", " hip hop ", " chanson", " karaoke") -> Genre.MUSIC
            has(
                " divertissement", " jeu ", " jeux ", " tele realite ", " telerealite ", " telerrealidad ", " reality", " entretenimiento", " entertainment ", " concurso", " varietes ",
                " variedades ", " humour ", " humor ", " talk ", " spectacle", " espectaculo", " game show ", " stand up ", " zapping ", " tertulia ", " late night ", " fails ", " dating show ", " toros ",
            ) -> Genre.ENTERTAINMENT
            has(" nature ", " naturaleza ", " histoire ", " historia ", " historico ", " decouverte", " animalier", " animales ", " science ", " sciences ", " ciencia ", " cientific", " voyage", " viajes ", " travel ", " antropologia ") && !has(" fiction ", " ficcion ") -> {
                subject = true
                Genre.DOCUMENTARY
            }
            has(
                " culture", " cultural", " art ", " arts ", " arte ", " cuisine", " culinaire ", " gastronomie ", " cocina ", " cooking ", " mode ", " moda ", " sante ", " salud ", " religi", " societe ", " sociedad ", " economi",
                " loisirs ", " ocio ", " estilo de vida ", " lifestyle ", " services ", " shopping ", " televenta ", " teletienda ", " teleachat ", " justice ", " emploi ", " education ", " entrevista", " interview", " debat", " debate ",
                " jardin", " decoration ", " decoracion ", " human interest ", " consumer ",
            ) || magazine -> Genre.MAGAZINE
            else -> null
        }
        val fiction = genre == null && has(
            " comedie", " comedia", " comedy", " comedies ", " drame", " drama", " thriller", " action ", " accion ", " policier", " policia", " western", " oeste ", " horreur", " horror", " terror",
            " romance", " romanti", " sentimental", " fantas", " suspense ", " aventure", " aventura", " adventure ", " fiction", " ficcion ", " crime ", " crimen ", " guerre ", " belico ", " biopic ", " biographie ", " biografia ", " mystery ",
            " paranormal ", " zombies ", " slashers", " dramedy ", " b movie ", " blockbuster",
        )
        return Facts(genre, fiction, subject, child, cartoon, LABELS.filter { rule -> rule.words.any { text.contains(it) } && rule.unless.none { text.contains(it) } }.map { it.label }.distinct().take(2))
    }

    private class LabelRule(val label: String, val words: List<String>, val unless: List<String>)

    private fun rule(label: String, words: String, unless: String = ""): LabelRule =
        LabelRule(label, words.split('|').map { " $it" }, if (unless.isEmpty()) emptyList() else unless.split('|').map { " $it" })

    // L'ordre compte : les précisions les plus parlantes d'abord.
    private val LABELS = listOf(
        rule("Comédie dramatique", "comedie dramatique|comedia dramatica|dramedy"),
        rule("Comédie romantique", "comedie romantique|comedie sentimentale|comedia romantica|romantic comedy"),
        rule("Comédie musicale", "comedie musicale|cine musical|film musical"),
        rule("Policier", "policier|policia|serie policiere|crimen |crime |polar", "true crime"),
        rule("Affaires criminelles", "true crime|faits divers|justice"),
        rule("Science-fiction", "science fiction|ciencia ficcion|sci fi"),
        rule("Fantastique", "fantas"),
        rule("Horreur", "horreur|horror|terror|epouvante|zombies|slashers"),
        rule("Thriller", "thriller|suspense"),
        rule("Western", "western|oeste "),
        rule("Guerre", "guerre|belico"),
        rule("Aventure", "aventure|aventura|adventure"),
        rule("Action", "action |accion |films d action"),
        rule("Comédie", "comedie |comedies |comedia |comedy |humour |humor |humoristique|sitcom", "comedie dramatique|comedia dramatica|comedie romantique|comedia romantica|comedie musicale|comedie sentimentale"),
        rule("Drame", "drame|drama |dramatique|dramatica|dramas ", "comedie dramatique|comedia dramatica"),
        rule("Romance", "romance|romanti|sentimental", "comedie romantique|comedia romantica|romantic comedy|comedie sentimentale"),
        rule("Biopic", "biopic|biograph|biograf"),
        rule("Famille", "familial|familiar|family "),
        rule("Telenovela", "telenovela|novela"),
        rule("Feuilleton", "feuilleton|soap"),
        rule("Court métrage", "court metrage|courts metrages|cortometraje"),
        rule("Téléfilm", "telefilm|tele film"),
        rule("Dessin animé", "dessin|dibujos"),
        rule("Animation", "animation|animacion|animated|anime |manga", "dessin"),
        rule("Football", "football |futbol|futebol|soccer|fussball", "football americain|american football|futbol americano"),
        rule("Football américain", "football americain|american football|futbol americano"),
        rule("Rugby", "rugby"),
        rule("Tennis", "tennis|tenis "),
        rule("Padel", "padel"),
        rule("Basket", "basket|baloncesto|basquetebol"),
        rule("Handball", "handball|balonmano"),
        rule("Volley", "volley"),
        rule("Cyclisme", "cyclisme|ciclismo|cycling"),
        rule("Sports mécaniques", "automobilisme|automovilismo|motorsport|motociclismo|motocyclisme|sport mecanique|formula one|formule 1|motor |desportos motorizados"),
        rule("Golf", "golf"),
        rule("Boxe", "boxe|boxing"),
        rule("Sports de combat", "combat|arts martiaux|artes marciales|mma |lucha |wrestling"),
        rule("Sports d’hiver", "ski |skiing|esqui|saltos de esqui|biathlon|patinage|patinaje|hockey|sports d hiver"),
        rule("Équitation", "equitation|equitacion|hippi|horse racing"),
        rule("Sports nautiques", "voile |vela |nauti|surf|sports nautiques|deportes acuaticos"),
        rule("Natation", "natation|natacion"),
        rule("Athlétisme", "athletisme|atletismo|triathlon|triatlon"),
        rule("E-sport", "e sport|esports"),
        rule("Poker", "poker"),
        rule("Billard", "snooker|billar"),
        rule("Corrida", "toros "),
        rule("Nature", "nature |naturaleza|animalier|animales|wildlife"),
        rule("Histoire", "histoire|historia|historico|historique|history"),
        rule("Sciences", "science |sciences |scientifique|ciencia |cientific|tecnolog", "science fiction|ciencia ficcion"),
        rule("Voyage", "voyage|viajes|travel"),
        rule("Découverte", "decouverte"),
        rule("Chasse et pêche", "chasse|caza |peche|pesca"),
        rule("Cuisine", "cuisine|culinaire|gastronomi|cocina|cooking"),
        rule("Santé", "sante |salud|medical|fitness"),
        rule("Jardin", "jardin"),
        rule("Décoration", "decoration|decoracion"),
        rule("Auto-moto", "automobile |auto "),
        rule("Mode", "mode |moda "),
        rule("Religion", "religi"),
        rule("Économie", "economi"),
        rule("Politique", "politique|politica"),
        rule("Météo", "meteo"),
        rule("Débat", "debat|debate|tertulia"),
        rule("Entretien", "entrevista|interview"),
        rule("Reportage", "reportaje|reportage"),
        rule("Société", "societe|sociedad|social "),
        rule("Culture", "culture |cultural|culturel|arte |art |beaux arts|litterair"),
        rule("Jeu", "jeu |jeux |concurso|game show"),
        rule("Téléréalité", "tele realite|telerealite|telerrealidad|reality"),
        rule("Variétés", "varietes|variedades"),
        rule("Talk-show", "talk "),
        rule("Spectacle", "spectacle|espectaculo|stand up"),
        rule("Clips", "clips"),
        rule("Concert", "concert"),
        rule("Classique", "classique|clasica"),
        rule("Opéra", "opera "),
        rule("Jazz", "jazz|blues"),
        rule("Danse", "danse|danza|ballet"),
        rule("Téléachat", "teleachat|televenta|teletienda|shopping"),
    )
}
