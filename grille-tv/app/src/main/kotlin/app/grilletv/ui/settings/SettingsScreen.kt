package app.grilletv.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.grilletv.BuildConfig
import app.grilletv.core.catalogue.Country
import app.grilletv.core.catalogue.Theme
import app.grilletv.core.source.GuideSource
import app.grilletv.core.streaming.Region
import app.grilletv.core.sync.SourceStatus
import app.grilletv.data.CardStyle
import app.grilletv.data.Density
import app.grilletv.data.GuideMode
import app.grilletv.ui.Format
import app.grilletv.ui.Links
import app.grilletv.ui.LocalLayout
import app.grilletv.ui.MainViewModel
import app.grilletv.ui.components.IconAction
import app.grilletv.ui.components.MainButton
import app.grilletv.ui.components.Segmented
import app.grilletv.ui.components.pressable
import app.grilletv.ui.theme.Icons
import app.grilletv.ui.theme.Palette
import app.grilletv.ui.theme.Type
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Réglages, état des guides et crédits. */
@Composable
fun SettingsScreen(model: MainViewModel, onDisplay: () -> Unit, onBack: () -> Unit) {
    val settings by model.settings.collectAsStateWithLifecycle()
    val status by model.status.collectAsStateWithLifecycle()
    val schedule by model.schedule.collectAsStateWithLifecycle()
    val layout = LocalLayout.current
    val context = LocalContext.current
    val sources by produceState(emptyMap<GuideSource, SourceStatus>(), status) {
        value = withContext(Dispatchers.IO) { GuideSource.values().associateWith { model.graph.guides.sourceStatus(it) } }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = layout.top, bottom = layout.bottom + 32.dp)) {
        item {
            Row(Modifier.padding(start = 6.dp, top = 6.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconAction(Icons.Back, "Retour", onBack)
                Text("Réglages", style = Type.page, color = Palette.Screen)
            }
        }
        item {
            Group("Affichage") {
                Line("Guide", "${settings.guideMode.label} · ${settings.density.label}", onClick = onDisplay) { Icon(Icons.Forward, null, Modifier.size(15.dp), tint = Palette.Dim) }
                Line("Ce soir, À venir, Streaming") { Segmented(CardStyle.values().toList(), settings.cardStyle, { it.label }, { v -> model.change { it.copy(cardStyle = v) } }) }
                Line("Pays placé en premier") { Segmented(Country.values().toList(), settings.firstCountry, { it.label }, { v -> model.change { it.copy(firstCountry = v) } }) }
                Line("Plateformes de streaming") { Segmented(Region.values().toList(), settings.streamingRegion, { it.label }, { model.chooseRegion(it) }) }
            }
        }
        item {
            Group("Chaînes") {
                Toggle("Chaînes sans programme annoncé", "Leur diffuseur ne publie pas de guide", settings.showEmpty) { v -> model.change { it.copy(showEmpty = v) } }
                Toggle("Chaînes pour adultes", "", settings.showAdult) { v -> model.change { it.copy(showAdult = v, theme = it.theme.takeIf { t -> v || t != Theme.ADULT }) } }
                HiddenChannels(model)
            }
        }
        item {
            Group("Mises à jour") {
                Toggle("En arrière-plan", "Toutes les heures, en Wi-Fi", settings.backgroundUpdates) { v -> model.change { it.copy(backgroundUpdates = v) } }
                Toggle("En données mobiles", "À l’ouverture de l’application, 20 Mo au plus", settings.mobileData) { v ->
                    model.change { it.copy(mobileData = v) }
                    if (v) model.refreshGuides()
                }
                for (source in GuideSource.values()) {
                    val s = sources[source]
                    val progress = status.downloads[source]
                    Line(
                        source.title,
                        when {
                            progress != null -> "Téléchargement… ${(progress * 100).toInt()} %"
                            s == null || s.checkedAt == 0L -> "Pas encore téléchargé"
                            else -> "Publié " + Format.ago(s.changedAt) + " · vérifié " + Format.ago(s.checkedAt)
                        },
                    )
                }
                MainButton(if (status.checking) "Vérification…" else "Tout vérifier maintenant", { model.refreshGuides() }, Modifier.fillMaxWidth().padding(16.dp), Icons.Refresh, primary = false)
            }
        }
        item {
            Group("Contenu du guide") {
                Line("Chaînes", trailing = { Text(schedule.channels.count { it.programmeCount > 0 }.toString(), style = Type.card, color = Palette.Amber) })
                Line("Programmes annoncés", trailing = { Text("%,d".format(java.util.Locale.FRENCH, schedule.programmeCount), style = Type.card, color = Palette.Amber) })
            }
        }
        item {
            Group("Sources et remerciements") {
                Text(
                    "Grille TV est une application personnelle, sans publicité ni suivi. Vos réglages restent sur cet appareil. Les programmes, logos, affiches et notes appartiennent à leurs ayants droit et viennent de ces sources :",
                    style = Type.label.copy(lineHeight = Type.body.lineHeight),
                    color = Palette.Dim,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
                for ((name, what, url) in CREDITS) Line(name, what, onClick = { Links.open(context, url) }) { Icon(Icons.External, null, Modifier.size(16.dp), tint = Palette.Faint) }
            }
        }
        item { Licences() }
        item { Text("Grille TV " + BuildConfig.VERSION_NAME, style = Type.small, color = Palette.Faint, modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) }
    }
}

private val CREDITS = listOf(
    Triple("AGENCE BUZZLE", "Guide des chaînes françaises", GuideSource.FRANCE.homepage),
    Triple("dobleM", "Guide des chaînes espagnoles", GuideSource.SPAIN.homepage),
    Triple("i.mjh.nz", "Chaînes gratuites en ligne", GuideSource.PLUTO_SPAIN.homepage),
    Triple("JustWatch", "Affiches, notes, distribution, plateformes", "https://www.justwatch.com"),
    Triple("TVmaze", "Calendrier des séries (CC BY-SA)", "https://www.tvmaze.com"),
    Triple("tv-logo/tv-logos", "Logos des chaînes", "https://github.com/tv-logo/tv-logos"),
)

@Composable
private fun Group(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = Type.section, color = Palette.Screen, modifier = Modifier.padding(start = 4.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Palette.Stage).padding(vertical = 4.dp), content = content)
    }
}

@Composable
private fun Line(title: String, detail: String = "", onClick: (() -> Unit)? = null, trailing: @Composable () -> Unit = {}) {
    Row(
        (if (onClick != null) Modifier.pressable(onClick) else Modifier).fillMaxWidth().padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(title, style = Type.card, color = Palette.Screen)
            if (detail.isNotEmpty()) Text(detail, style = Type.small, color = Palette.Faint)
        }
        trailing()
    }
}

@Composable
private fun Toggle(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Type.card, color = Palette.Screen)
            if (detail.isNotEmpty()) Text(detail, style = Type.small, color = Palette.Faint)
        }
        Switch(
            checked,
            null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Palette.Night,
                checkedTrackColor = Palette.Amber,
                uncheckedThumbColor = Palette.Dim,
                uncheckedTrackColor = Palette.Seat,
                uncheckedBorderColor = Palette.Rail,
            ),
        )
    }
}

@Composable
private fun HiddenChannels(model: MainViewModel) {
    val settings by model.settings.collectAsStateWithLifecycle()
    val schedule by model.schedule.collectAsStateWithLifecycle()
    if (settings.hidden.isEmpty()) return
    var open by remember { mutableStateOf(false) }
    Line("Chaînes masquées", "${settings.hidden.size}, toucher pour les revoir", onClick = { open = !open }) { Icon(Icons.Down, null, Modifier.size(15.dp), tint = Palette.Dim) }
    if (open) {
        for (key in settings.hidden) {
            Line(schedule.channel(key)?.name ?: key.substringAfter(':')) {
                Text("Afficher", style = Type.label, color = Palette.Amber, modifier = Modifier.pressable({ model.graph.settings.setHidden(key, false) }).padding(6.dp))
            }
        }
    }
}

@Composable
private fun Licences() {
    var open by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val text by produceState("", open) {
        if (open) value = withContext(Dispatchers.IO) { context.assets.open("licences.txt").bufferedReader().use { it.readText() } }
    }
    Group("Licences") {
        Line("Polices et bibliothèques libres", "Bricolage Grotesque, Inter, Jetpack Compose, OkHttp, Coil", onClick = { open = !open }) { Icon(Icons.Down, null, Modifier.size(15.dp), tint = Palette.Dim) }
        if (open && text.isNotEmpty()) Text(text, style = Type.small, color = Palette.Dim, modifier = Modifier.padding(16.dp))
    }
}
