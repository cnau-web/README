package app.grilletv.core.guide

/** Noms de pays, traduits de l'espagnol et harmonisés. */
internal object Countries {
    private val NAMES = mapOf(
        "espana" to "Espagne", "estados unidos" to "États-Unis", "reino unido" to "Royaume-Uni", "francia" to "France", "japon" to "Japon",
        "alemania" to "Allemagne", "italia" to "Italie", "mexico" to "Mexique", "paises bajos" to "Pays-Bas", "belgica" to "Belgique",
        "suecia" to "Suède", "suiza" to "Suisse", "corea del sur" to "Corée du Sud", "corea" to "Corée du Sud", "rusia" to "Russie", "dinamarca" to "Danemark",
        "turquia" to "Turquie", "noruega" to "Norvège", "irlanda" to "Irlande", "brasil" to "Brésil", "polonia" to "Pologne", "grecia" to "Grèce",
        "nueva zelanda" to "Nouvelle-Zélande", "sudafrica" to "Afrique du Sud", "finlandia" to "Finlande", "islandia" to "Islande", "hungria" to "Hongrie",
        "republica checa" to "Tchéquie", "chequia" to "Tchéquie", "singapur" to "Singapour", "tailandia" to "Thaïlande", "argentina" to "Argentine",
        "canada" to "Canada", "australia" to "Australie", "cuba" to "Cuba", "portugal" to "Portugal", "india" to "Inde", "venezuela" to "Venezuela",
        "indonesia" to "Indonésie", "nigeria" to "Nigeria", "senegal" to "Sénégal", "bulgaria" to "Bulgarie", "malta" to "Malte", "chipre" to "Chypre",
        "republica dominicana" to "République dominicaine", "puerto rico" to "Porto Rico", "paraguay" to "Paraguay", "uruguay" to "Uruguay", "bolivia" to "Bolivie",
        "arabia saudi" to "Arabie saoudite", "iran" to "Iran", "vietnam" to "Vietnam", "kenia" to "Kenya", "hong kong" to "Hong Kong", "macedonia del norte" to "Macédoine du Nord",
        "chile" to "Chili", "peru" to "Pérou", "colombia" to "Colombie", "austria" to "Autriche", "china" to "Chine", "israel" to "Israël",
        "rumania" to "Roumanie", "ucrania" to "Ukraine", "luxemburgo" to "Luxembourg", "marruecos" to "Maroc", "egipto" to "Égypte", "taiwan" to "Taïwan",
        "emiratos arabes unidos" to "Émirats arabes unis", "andorra" to "Andorre", "croacia" to "Croatie", "serbia" to "Serbie", "estonia" to "Estonie",
        "letonia" to "Lettonie", "lituania" to "Lituanie", "malasia" to "Malaisie", "filipinas" to "Philippines", "eslovenia" to "Slovénie",
        "eslovaquia" to "Slovaquie", "georgia" to "Géorgie", "tunez" to "Tunisie", "argelia" to "Algérie", "libano" to "Liban", "jordania" to "Jordanie",
        "etats unis d amerique" to "États-Unis", "usa" to "États-Unis", "us" to "États-Unis", "uk" to "Royaume-Uni", "gb" to "Royaume-Uni", "fr" to "France", "es" to "Espagne",
    )
    private val SEPARATOR = Regex("""\s*(?:,|/| y | e | et )\s*""")

    fun french(text: String): String {
        if (text.isEmpty()) return text
        return text.split(SEPARATOR).filter { it.isNotBlank() }.map { NAMES[Folding.fold(it)] ?: it.trim() }.distinct().take(3).joinToString(", ")
    }
}
