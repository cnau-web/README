package app.grilletv.data

import android.content.Context
import android.content.SharedPreferences
import app.grilletv.core.catalogue.Country
import app.grilletv.core.catalogue.Theme
import app.grilletv.core.streaming.Region
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.TimeZone

/** Façons d'afficher le guide. */
enum class GuideMode(val label: String, val hint: String) {
    GRID("Grille", "Chaînes et horaires, à faire glisser"),
    LIST("En direct", "Ce qui passe et ce qui suit"),
    MOSAIC("Mosaïque", "Les programmes en images"),
    COLUMNS("Colonnes", "Comme un magazine télé"),
}

/** Taille des cases. */
enum class Density(val label: String) { COMPACT("Compact"), COMFORT("Confort"), LARGE("Grand") }

/** Présentation des menus Ce soir, À venir et Streaming. */
enum class CardStyle(val label: String) { POSTERS("Affiches"), LIST("Liste") }

data class Settings(
    /** Pays affiché, ou les deux. */
    val country: Country? = null,
    val theme: Theme? = null,
    val favouritesOnly: Boolean = false,
    /** Pays placé en tête quand les deux sont affichés. */
    val firstCountry: Country = Country.FRANCE,
    val favourites: List<String> = emptyList(),
    val hidden: Set<String> = emptySet(),
    val guideMode: GuideMode = GuideMode.GRID,
    val density: Density = Density.COMFORT,
    val cardStyle: CardStyle = CardStyle.POSTERS,
    val showAdult: Boolean = false,
    val showEmpty: Boolean = false,
    /** À l'ouverture de l'application, télécharge aussi les guides en données mobiles. */
    val mobileData: Boolean = true,
    val backgroundUpdates: Boolean = true,
    val streamingRegion: Region = Region.FRANCE,
)

/** Réglages, conservés d'un lancement à l'autre et observables. */
class SettingsStore(context: Context) {

    private val preferences: SharedPreferences = context.getSharedPreferences("reglages", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(read())
    val state: StateFlow<Settings> = _state.asStateFlow()
    val value: Settings get() = _state.value

    @Synchronized
    fun update(change: (Settings) -> Settings) {
        val next = change(_state.value)
        if (next == _state.value) return
        _state.value = next
        write(next)
    }

    fun toggleFavourite(key: String) = update { s -> s.copy(favourites = if (key in s.favourites) s.favourites - key else s.favourites + key) }

    fun setHidden(key: String, hidden: Boolean) = update { s -> s.copy(hidden = if (hidden) s.hidden + key else s.hidden - key) }

    private fun read(): Settings {
        val p = preferences
        val spanish = Locale.getDefault().language == "es" || TimeZone.getDefault().id.startsWith("Europe/Madrid") || TimeZone.getDefault().id.startsWith("Atlantic/Canary")
        return Settings(
            country = p.enum<Country>("pays"),
            theme = p.enum<Theme>("bouquet"),
            favouritesOnly = p.getBoolean("favoris-seuls", false),
            firstCountry = p.enum<Country>("premier-pays") ?: if (spanish) Country.SPAIN else Country.FRANCE,
            favourites = p.getString("favoris", null)?.split('\n')?.filter { it.isNotEmpty() }.orEmpty(),
            hidden = p.getStringSet("masquees", null)?.toSet().orEmpty(),
            guideMode = p.enum<GuideMode>("affichage-guide") ?: GuideMode.GRID,
            density = p.enum<Density>("densite") ?: Density.COMFORT,
            cardStyle = p.enum<CardStyle>("affichage-cartes") ?: CardStyle.POSTERS,
            showAdult = p.getBoolean("adultes", false),
            showEmpty = p.getBoolean("sans-programme", false),
            mobileData = p.getBoolean("donnees-mobiles", true),
            backgroundUpdates = p.getBoolean("arriere-plan", true),
            streamingRegion = p.enum<Region>("streaming-pays") ?: if (spanish) Region.SPAIN else Region.FRANCE,
        )
    }

    private fun write(s: Settings) {
        preferences.edit()
            .putString("pays", s.country?.name)
            .putString("bouquet", s.theme?.name)
            .putBoolean("favoris-seuls", s.favouritesOnly)
            .putString("premier-pays", s.firstCountry.name)
            .putString("favoris", s.favourites.joinToString("\n"))
            .putStringSet("masquees", s.hidden)
            .putString("affichage-guide", s.guideMode.name)
            .putString("densite", s.density.name)
            .putString("affichage-cartes", s.cardStyle.name)
            .putBoolean("adultes", s.showAdult)
            .putBoolean("sans-programme", s.showEmpty)
            .putBoolean("donnees-mobiles", s.mobileData)
            .putBoolean("arriere-plan", s.backgroundUpdates)
            .putString("streaming-pays", s.streamingRegion.name)
            .apply()
    }

    private inline fun <reified T : Enum<T>> SharedPreferences.enum(key: String): T? {
        val name = getString(key, null) ?: return null
        return enumValues<T>().firstOrNull { it.name == name }
    }
}
