package app.grilletv.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.grilletv.core.schedule.Channel
import app.grilletv.core.schedule.Programme
import app.grilletv.core.schedule.SearchHit
import app.grilletv.core.schedule.TvClock
import app.grilletv.data.CardStyle
import app.grilletv.ui.Format
import app.grilletv.ui.LocalLayout
import app.grilletv.ui.MainViewModel
import app.grilletv.ui.components.Card
import app.grilletv.ui.components.ChannelLogo
import app.grilletv.ui.components.EmptyState
import app.grilletv.ui.components.IconAction
import app.grilletv.ui.components.PageHeader
import app.grilletv.ui.components.Picture
import app.grilletv.ui.components.SectionHeader
import app.grilletv.ui.components.pressable
import app.grilletv.ui.components.shelf
import app.grilletv.ui.components.toCard
import app.grilletv.ui.kindLine
import app.grilletv.ui.theme.Icons
import app.grilletv.ui.theme.Palette
import app.grilletv.ui.theme.Type
import java.time.LocalDate

/** Un seul champ pour tout : chaînes, programmes, acteurs, et titres des plateformes. */
@Composable
fun SearchScreen(model: MainViewModel, onOpen: (Card) -> Unit, onProgramme: (Programme) -> Unit, onChannel: (Channel) -> Unit) {
    val state by model.search.collectAsStateWithLifecycle()
    val evening by model.evening.collectAsStateWithLifecycle()
    val now by model.now.collectAsStateWithLifecycle()
    val layout = LocalLayout.current
    val today = remember(now / 60) { TvClock.today(Format.zone) }
    val list = rememberLazyListState()
    val keyboard = LocalSoftwareKeyboardController.current
    Column(Modifier.fillMaxSize().padding(top = layout.top)) {
        if (!layout.short) PageHeader("Recherche")
        SearchField(state.query, model::search)
        // Parcourir les résultats range le clavier, qui en cache la moitié.
        LaunchedEffect(list.isScrollInProgress) { if (list.isScrollInProgress) keyboard?.hide() }
        LazyColumn(Modifier.fillMaxSize(), list, PaddingValues(bottom = layout.bottom + 24.dp)) {
            val result = state.result
            if (state.query.trim().length < 2) {
                val ideas = evening?.headline.orEmpty()
                if (ideas.isNotEmpty()) shelf("idées", "À l’affiche ce soir", ideas.map { it.toCard(now, model.title(it.programme)) }, CardStyle.POSTERS, onOpen)
                else item("aide") { EmptyState(Icons.Search, "Que cherchez-vous ?", "Un film, une série, un match, une chaîne ou un acteur, sur toutes les chaînes et toutes les plateformes.") }
                return@LazyColumn
            }
            if (result.channels.isNotEmpty()) {
                item("chaînes") {
                    SectionHeader("Chaînes", Modifier.padding(top = 14.dp, bottom = 8.dp))
                    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(result.channels, key = { it.key }) { channel ->
                            Column(Modifier.width(92.dp).pressable({ onChannel(channel) }, label = "Voir la chaîne"), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                ChannelLogo(channel, 92.dp, 58.dp)
                                Text(channel.name, style = Type.small, color = Palette.Dim, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
            if (result.hits.isNotEmpty()) {
                item("programmes") { SectionHeader("À la télévision", Modifier.padding(top = 22.dp, bottom = 4.dp)) }
                items(result.hits, key = { "p-" + it.programme.key }) { HitRow(it, now, onProgramme) }
            }
            if (state.titles.isNotEmpty()) shelf("titres", "Films et séries", state.titles.map { it.toCard(today) }, CardStyle.POSTERS, onOpen, hint = "cinéma et plateformes")
            if (result.isEmpty && state.titles.isEmpty()) {
                if (state.searching) item("attente") { Text("Recherche…", style = Type.body, color = Palette.Dim, modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp)) }
                else item("rien") { EmptyState(Icons.Search, "Aucun résultat", "Rien ne correspond à « ${state.query.trim()} » dans les prochains jours.") }
            }
        }
    }
}

@Composable
private fun SearchField(initial: String, onChange: (String) -> Unit) {
    val keyboard = LocalSoftwareKeyboardController.current
    // Le champ garde lui-même son texte : même une frappe très rapide ne perd aucune lettre.
    val field = rememberTextFieldState(initial)
    val report by rememberUpdatedState(onChange)
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect { report(it) } }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp).height(50.dp).clip(RoundedCornerShape(16.dp)).background(Palette.Seat).padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Search, null, Modifier.size(20.dp), tint = Palette.Amber)
        BasicTextField(
            field,
            Modifier.weight(1f),
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = Type.body.copy(color = Palette.Screen),
            cursorBrush = SolidColor(Palette.Amber),
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
            onKeyboardAction = { keyboard?.hide() },
            decorator = { text ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (field.text.isEmpty()) Text("Titre, acteur, chaîne…", style = Type.body, color = Palette.Faint, maxLines = 1)
                    text()
                }
            },
        )
        if (field.text.isNotEmpty()) IconAction(Icons.Close, "Effacer", { field.clearText() }, tint = Palette.Dim, size = 40.dp)
    }
}

@Composable
private fun HitRow(hit: SearchHit, now: Int, onProgramme: (Programme) -> Unit) {
    val p = hit.programme
    Row(
        Modifier.fillMaxWidth().pressable({ onProgramme(p) }, label = "Ouvrir la fiche").padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Picture(p.image, Modifier.width(108.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp)), Palette.of(p.genre))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(p.title, style = Type.card, color = Palette.Screen, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                ChannelLogo(p.channel, 34.dp, 20.dp)
                Text(if (p.isAiring(now)) "En ce moment" else Format.moment(p.start, now), style = Type.overline, color = if (p.isAiring(now)) Palette.Coral else Palette.Amber, maxLines = 1)
            }
            val more = listOf(p.kindLine(), if (hit.airingCount > 1) "${hit.airingCount} diffusions" else "").filter { it.isNotEmpty() }.joinToString(" · ")
            Text(more, style = Type.small, color = Palette.Faint, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
