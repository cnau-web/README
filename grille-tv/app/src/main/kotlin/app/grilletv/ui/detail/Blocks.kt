package app.grilletv.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.grilletv.core.schedule.Programme
import app.grilletv.core.streaming.Offer
import app.grilletv.core.streaming.OfferKind
import app.grilletv.core.streaming.Person
import app.grilletv.core.streaming.Scores
import app.grilletv.core.streaming.Trailer
import app.grilletv.ui.Format
import app.grilletv.ui.components.ChannelLogo
import app.grilletv.ui.components.IconAction
import app.grilletv.ui.components.Picture
import app.grilletv.ui.components.PlatformIcon
import app.grilletv.ui.components.pressable
import app.grilletv.ui.theme.Icons
import app.grilletv.ui.theme.Palette
import app.grilletv.ui.theme.Type
import java.time.LocalDate

private val Veil = Brush.verticalGradient(0f to Color(0x66141823), 0.3f to Color(0x00141823), 0.55f to Color(0x00141823), 1f to Palette.Stage)

/** Grande image de la fiche, avec la lecture de la bande-annonce au centre quand il y en a une. */
@Composable
internal fun SheetImage(image: String, tint: Color, title: String, onPlay: (() -> Unit)?, onBack: (() -> Unit)?, onClose: () -> Unit) {
    Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).heightIn(max = 340.dp)) {
        Picture(image, Modifier.fillMaxSize(), tint, if (image.isEmpty()) title else "", Type.page)
        Box(Modifier.fillMaxSize().background(Veil))
        Spacer(Modifier.align(Alignment.TopCenter).padding(top = 10.dp).size(38.dp, 4.dp).clip(CircleShape).background(Palette.Screen.copy(alpha = 0.55f)))
        if (onPlay != null) {
            Box(
                Modifier
                    .align(Alignment.Center)
                    .pressable(onPlay, label = "Voir la bande-annonce")
                    .size(66.dp)
                    .clip(CircleShape)
                    .background(Color(0xB80B0D14))
                    .border(1.5.dp, Palette.Screen.copy(alpha = 0.7f), CircleShape)
                    .semantics { contentDescription = "Voir la bande-annonce" },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.PlayFilled, null, Modifier.size(30.dp), tint = Palette.Screen) }
        }
        val shade = Color(0x990B0D14)
        if (onBack != null) IconAction(Icons.Back, "Retour", onBack, Modifier.align(Alignment.TopStart).padding(12.dp), background = shade, size = 38.dp)
        IconAction(Icons.Close, "Fermer", onClose, Modifier.align(Alignment.TopEnd).padding(12.dp), background = shade, size = 38.dp)
    }
}

@Composable
internal fun BlockTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = Type.section, color = Palette.Screen, modifier = modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 10.dp))
}

/** Notes du public et de la critique. */
@Composable
internal fun ScoreRow(scores: Scores?, stars: Int, modifier: Modifier = Modifier) {
    val known = scores ?: Scores()
    if (known.imdb <= 0f && known.tmdb <= 0f && known.tomatoes <= 0 && stars <= 0) return
    Row(modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (known.imdb > 0f) ScoreTile("IMDb", Format.score(known.imdb), "/10", if (known.imdbVotes > 0) Format.votes(known.imdbVotes) else "", Color(0xFFF5C518))
        if (known.tomatoes > 0) ScoreTile("Rotten Tomatoes", "${known.tomatoes}", " %", "critiques favorables", Color(0xFFFA5B45))
        if (known.tmdb > 0f) ScoreTile("TMDB", Format.score(known.tmdb), "/10", "", Color(0xFF3CC9B0))
        if (known.imdb <= 0f && known.tmdb <= 0f && stars > 0) ScoreTile("Note du guide", Format.score(stars / 10f), "/10", "", Palette.Amber)
    }
}

@Composable
private fun ScoreTile(source: String, value: String, unit: String, note: String, color: Color) {
    Row(
        Modifier.clip(RoundedCornerShape(12.dp)).background(Palette.Seat).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = Type.title, color = color)
            Text(unit, style = Type.small, color = Palette.Dim, modifier = Modifier.padding(bottom = 2.dp))
        }
        Column {
            Text(source, style = Type.tiny, color = Palette.Screen)
            if (note.isNotEmpty()) Text(note, style = Type.tiny.copy(fontWeight = Type.small.fontWeight), color = Palette.Faint)
        }
    }
}

/** Résumé, replié s'il est long. */
@Composable
internal fun Synopsis(text: String, modifier: Modifier = Modifier) {
    if (text.isEmpty()) return
    var open by remember(text) { mutableStateOf(false) }
    var long by remember(text) { mutableStateOf(false) }
    Column(modifier.padding(horizontal = 20.dp)) {
        Text(
            text,
            style = Type.body,
            color = Palette.Screen.copy(alpha = 0.9f),
            maxLines = if (open) Int.MAX_VALUE else 7,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (!open) long = it.hasVisualOverflow },
        )
        if (long && !open) Text("Lire la suite", style = Type.label, color = Palette.Amber, modifier = Modifier.pressable({ open = true }).padding(vertical = 6.dp))
    }
}

/** Distribution : portrait, nom, rôle. */
@Composable
internal fun CastRail(people: List<Person>, modifier: Modifier = Modifier) {
    LazyRow(modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(people) { person ->
            Column(Modifier.width(82.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Portrait(person)
                Spacer(Modifier.height(4.dp))
                Text(person.name, style = Type.small.copy(fontWeight = Type.strong.fontWeight), color = Palette.Screen, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (person.role.isNotEmpty()) Text(person.role, style = Type.small, color = Palette.Faint, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun Portrait(person: Person) {
    Box(Modifier.size(72.dp).clip(CircleShape).background(Palette.Seat), contentAlignment = Alignment.Center) {
        val initials = remember(person.name) { person.name.split(' ').filter { it.isNotEmpty() }.let { words -> listOfNotNull(words.firstOrNull(), words.drop(1).lastOrNull()) }.joinToString("") { it.take(1) } }
        Text(initials, style = Type.section, color = Palette.Dim)
        if (person.portrait.isNotEmpty()) coil3.compose.AsyncImage(person.portrait, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop, alignment = Alignment.TopCenter)
    }
}

/** « Nom (rôle), Nom » : le guide donne parfois le personnage entre parenthèses. */
internal fun people(text: String): List<Person> {
    if (text.isEmpty()) return emptyList()
    val out = ArrayList<Person>()
    var depth = 0
    var from = 0
    for (i in 0..text.length) {
        val c = if (i < text.length) text[i] else ','
        if (c == '(') depth++
        if (c == ')') depth--
        if (i == text.length || (c == ',' && depth <= 0)) {
            val part = text.substring(from, i).trim()
            from = i + 1
            if (part.isEmpty()) continue
            val open = part.indexOf('(')
            out.add(if (open > 0) Person(part.substring(0, open).trim(), part.substring(open + 1).trimEnd(')', ' ')) else Person(part))
        }
    }
    return out
}

@Composable
internal fun FactTable(facts: List<Pair<String, String>>, modifier: Modifier = Modifier) {
    val shown = facts.filter { it.second.isNotEmpty() }
    Column(modifier.padding(horizontal = 20.dp).clip(RoundedCornerShape(14.dp)).background(Palette.Seat.copy(alpha = 0.6f)).padding(horizontal = 14.dp, vertical = 4.dp)) {
        shown.forEachIndexed { index, (name, value) ->
            if (index > 0) Spacer(Modifier.fillMaxWidth().height(1.dp).background(Palette.Rail.copy(alpha = 0.6f)))
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(name, style = Type.label, color = Palette.Faint, modifier = Modifier.width(104.dp))
                Text(value, style = Type.label.copy(lineHeight = Type.card.lineHeight), color = Palette.Screen, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
internal fun TrailerRail(trailers: List<Trailer>, onOpen: (Trailer) -> Unit, modifier: Modifier = Modifier) {
    LazyRow(modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(trailers, key = { it.url }) { trailer ->
            val shape = RoundedCornerShape(12.dp)
            Column(Modifier.width(200.dp).pressable({ onOpen(trailer) }, label = "Lire la vidéo"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(shape)) {
                    Picture(trailer.thumbnail, Modifier.fillMaxSize(), Palette.Coral)
                    Box(Modifier.align(Alignment.Center).size(42.dp).clip(CircleShape).background(Color(0xB80B0D14)), contentAlignment = Alignment.Center) {
                        Icon(Icons.PlayFilled, null, Modifier.size(20.dp), tint = Palette.Screen)
                    }
                }
                Text(trailer.name.ifEmpty { "Bande-annonce" }, style = Type.small, color = Palette.Dim, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Où le regarder : abonnement d'abord, location et achat ensuite. */
@Composable
internal fun OfferList(offers: List<Offer>, today: LocalDate, onOpen: (Offer) -> Unit, modifier: Modifier = Modifier) {
    val shown = remember(offers) { offers.sortedBy { it.kind.order }.distinctBy { it.platform } }
    Column(modifier.padding(horizontal = 12.dp)) {
        for (offer in shown.take(8)) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).pressable({ if (offer.url.isNotEmpty()) onOpen(offer) }, label = "Ouvrir " + offer.platform).padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PlatformIcon(offer.platform, offer.icon, 42.dp)
                Column(Modifier.weight(1f)) {
                    Text(offer.platform, style = Type.card, color = Palette.Screen, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val leaving = Format.date(offer.until)?.takeIf { !it.isBefore(today) && it.isBefore(today.plusDays(60)) }
                    val since = Format.date(offer.since)?.takeIf { it.isAfter(today.minusDays(45)) && !it.isAfter(today) }
                    Text(
                        offer.kind.label + when {
                            leaving != null -> " · jusqu’au " + Format.fullDate(leaving)
                            since != null -> " · depuis le " + Format.fullDate(since)
                            else -> ""
                        },
                        style = Type.small,
                        color = if (leaving != null) Palette.Coral else Palette.Faint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (offer.url.isNotEmpty()) Icon(Icons.External, null, Modifier.size(18.dp), tint = Palette.Dim)
            }
        }
    }
}

private val OfferKind.order: Int
    get() = when (this) {
        OfferKind.SUBSCRIPTION -> 0
        OfferKind.FREE -> 1
        OfferKind.ADS -> 2
        OfferKind.CINEMA -> 3
        OfferKind.RENT -> 4
        OfferKind.BUY -> 5
    }

/** Diffusions à la télévision. */
@Composable
internal fun AiringList(programmes: List<Programme>, now: Int, onOpen: (Programme) -> Unit, modifier: Modifier = Modifier) {
    var all by remember(programmes) { mutableStateOf(programmes.size <= 7) }
    Column(modifier.padding(horizontal = 12.dp)) {
        for (p in if (all) programmes else programmes.take(6)) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).pressable({ onOpen(p) }, label = "Ouvrir la fiche").padding(horizontal = 8.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ChannelLogo(p.channel, 52.dp, 32.dp)
                Column(Modifier.weight(1f)) {
                    Text(if (p.isAiring(now)) "En ce moment, jusqu’à " + Format.time(p.stop) else Format.moment(p.start, now), style = Type.label, color = if (p.isAiring(now)) Palette.Coral else Palette.Screen, maxLines = 1)
                    val more = listOf(p.channel.name, p.episodeCode, p.episodeTitle).filter { it.isNotEmpty() }.joinToString(" · ")
                    Text(more, style = Type.small, color = Palette.Faint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Icon(Icons.Forward, null, Modifier.size(14.dp), tint = Palette.Faint)
            }
        }
        if (!all) Text("Voir les ${programmes.size} diffusions", style = Type.label, color = Palette.Amber, modifier = Modifier.pressable({ all = true }).padding(horizontal = 8.dp, vertical = 10.dp))
    }
}
