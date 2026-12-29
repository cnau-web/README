package app.grilletv.ui.guide

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.grilletv.core.catalogue.Country
import app.grilletv.core.catalogue.Theme
import app.grilletv.core.schedule.Channel
import app.grilletv.core.schedule.Programme
import app.grilletv.core.schedule.TvClock
import app.grilletv.data.GuideMode
import app.grilletv.data.GuideStatus
import app.grilletv.data.Settings
import app.grilletv.ui.Format
import app.grilletv.ui.GuideContent
import app.grilletv.ui.LocalLayout
import app.grilletv.ui.MainViewModel
import app.grilletv.ui.components.Collapsing
import app.grilletv.ui.components.CollapsingState
import app.grilletv.ui.components.EmptyState
import app.grilletv.ui.components.IconAction
import app.grilletv.ui.components.LiveDot
import app.grilletv.ui.components.PageHeader
import app.grilletv.ui.components.Pill
import app.grilletv.ui.components.ProgressLine
import app.grilletv.ui.components.Segmented
import app.grilletv.ui.components.UpdateLine
import app.grilletv.ui.components.fadingEnd
import app.grilletv.ui.components.rememberCollapsingState
import app.grilletv.ui.theme.Icons
import app.grilletv.ui.theme.Palette
import app.grilletv.ui.theme.Type
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.abs

/** Tout le guide : quatre façons de le regarder, un même choix de chaînes. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuideScreen(
    model: MainViewModel,
    onProgramme: (Programme) -> Unit,
    onChannel: (Channel) -> Unit,
    onChannelMenu: (Channel) -> Unit,
    onDisplay: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val content by model.guide.collectAsStateWithLifecycle()
    val settings by model.settings.collectAsStateWithLifecycle()
    val status by model.status.collectAsStateWithLifecycle()
    val now by model.now.collectAsStateWithLifecycle()
    val timeline = model.timeline
    val moment by model.moment.collectAsStateWithLifecycle()
    val collapsing = rememberCollapsingState()
    val scope = rememberCoroutineScope()
    val layout = LocalLayout.current
    val favourites = remember(settings.favourites) { settings.favourites.toHashSet() }

    Column(modifier.fillMaxSize().padding(top = layout.top)) {
        Collapsing(collapsing) {
            Column {
                if (!layout.short) {
                    val waiting = status.postponed > 0 && !status.checking && status.progress == null
                    PageHeader("Guide", status = statusText(status, now), onStatus = { model.refreshGuides() }, statusColor = if (waiting) Palette.Amber else Palette.Faint) {
                        ModeButton(settings.guideMode, onDisplay)
                        IconAction(Icons.Settings, "Réglages", onSettings)
                    }
                }
                FilterBar(settings, model) {
                    if (layout.short) {
                        ModeButton(settings.guideMode, onDisplay)
                        IconAction(Icons.Settings, "Réglages", onSettings)
                    }
                }
            }
        }
        val days = remember(content?.schedule, now / 60) { guideDays(content, now) }
        if (settings.guideMode.isTimeline) {
            TimelineBar(timeline, days, now) { minute -> scope.launch { timeline.jumpTo(minute) } }
        } else {
            MomentBar(moment, days, model::showMoment)
        }
        UpdateLine(status.progress, status.checking)

        val shown = content
        val refreshing = remember { mutableStateOf(false) }
        LaunchedEffect(status.checking, status.downloads) { if (!status.checking && status.downloads.isEmpty()) refreshing.value = false }
        val pull = rememberPullToRefreshState()
        PullToRefreshBox(
            refreshing.value,
            {
                refreshing.value = true
                model.refreshGuides()
            },
            Modifier.fillMaxSize(),
            pull,
            indicator = { PullToRefreshDefaults.Indicator(pull, refreshing.value, Modifier.align(Alignment.TopCenter), containerColor = Palette.Seat, color = Palette.Amber) },
        ) {
            when {
                shown == null || (status.opening && shown.schedule.isEmpty) -> Unit
                shown.schedule.isEmpty -> FirstDownload(status) { model.refreshGuides() }
                shown.channels.isEmpty() -> NoChannel(settings, model)
                else -> GuideBody(shown, settings, model, timeline, moment, now, favourites, collapsing, onProgramme, onChannel, onChannelMenu)
            }
        }
    }
}

@Composable
private fun GuideBody(
    content: GuideContent,
    settings: Settings,
    model: MainViewModel,
    timeline: TimelineState,
    moment: Moment,
    now: Int,
    favourites: Set<String>,
    collapsing: CollapsingState,
    onProgramme: (Programme) -> Unit,
    onChannel: (Channel) -> Unit,
    onChannelMenu: (Channel) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val layout = LocalLayout.current
    val items = remember(content) { gridItems(content) }
    val list = rememberLazyListState()
    val grid = rememberLazyGridState()
    val columns = rememberLazyListState()
    // Un autre choix de chaînes se lit depuis le début.
    var shownFilter by remember { mutableStateOf(content.filter) }
    LaunchedEffect(content.filter) {
        if (shownFilter != content.filter) {
            shownFilter = content.filter
            list.scrollToItem(0)
            grid.scrollToItem(0)
            columns.scrollToItem(0)
            collapsing.show()
        }
    }
    // Le guide d'un pays arrive avant l'autre : tant que rien n'a défilé, on reste au début de la liste.
    remember(items) {
        Snapshot.withoutReadObservation {
            if (list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset == 0) list.requestScrollToItem(0)
            if (grid.firstVisibleItemIndex == 0 && grid.firstVisibleItemScrollOffset == 0) grid.requestScrollToItem(0)
            if (columns.firstVisibleItemIndex == 0 && columns.firstVisibleItemScrollOffset == 0) columns.requestScrollToItem(0)
        }
    }
    LaunchedEffect(content.channels) {
        val end = content.channels.maxOfOrNull { it.guideEnd } ?: 0
        if (end > timeline.origin) timeline.end = maxOf(end, now + 24 * 60)
    }
    val bottom = layout.bottom + 16.dp
    val scrolling = Modifier.fillMaxSize().nestedScroll(collapsing.connection)
    Box(Modifier.fillMaxSize()) {
        when (settings.guideMode) {
            GuideMode.GRID -> GridView(items, timeline, list, now, settings.density, favourites, onProgramme, onChannel, onChannelMenu, scrolling, bottom)
            GuideMode.LIST -> LiveList(items, moment, list, now, settings.density, onProgramme, onChannel, onChannelMenu, scrolling, bottom)
            GuideMode.MOSAIC -> MosaicView(items, moment, grid, now, settings.density, onProgramme, onChannel, onChannelMenu, scrolling, bottom)
            GuideMode.COLUMNS -> ColumnsView(content.channels, timeline, columns, now, settings.density, onProgramme, onChannel, onChannelMenu, Modifier.fillMaxSize(), layout.bottom)
        }
        if (settings.guideMode.isTimeline) {
            val away by remember(timeline, now) { derivedStateOf { now < timeline.firstMinute || now > timeline.firstMinute + timeline.visibleMinutes } }
            AnimatedVisibility(
                away && timeline.viewport > 0f,
                Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = layout.bottom + 16.dp),
                enter = fadeIn() + scaleIn(initialScale = 0.8f),
                exit = fadeOut() + scaleOut(targetScale = 0.8f),
            ) { NowButton { scope.launch { timeline.jumpTo(now) } } }
        }
    }
}

val GuideMode.isTimeline: Boolean get() = this == GuideMode.GRID || this == GuideMode.COLUMNS

val GuideMode.icon
    get() = when (this) {
        GuideMode.GRID -> Icons.Guide
        GuideMode.LIST -> Icons.List
        GuideMode.MOSAIC -> Icons.Mosaic
        GuideMode.COLUMNS -> Icons.Columns
    }

private fun statusText(status: GuideStatus, now: Int): String {
    val progress = status.progress
    return when {
        progress != null -> "Mise à jour… ${(progress * 100).toInt()} %"
        status.checking -> "Recherche de nouveautés…"
        status.postponed > 0 -> "Actualiser (${Format.megabytes(status.postponed)})"
        status.problem != null -> status.problem + (if (status.checkedAt > 0) " · guide " + Format.stamp(status.checkedAt) else "")
        status.checkedAt > 0 -> "À jour · vérifié " + Format.ago(status.checkedAt, maxOf(now * 60_000L, status.checkedAt))
        else -> ""
    }
}

@Composable
private fun ModeButton(mode: GuideMode, onClick: () -> Unit) {
    Row(
        Modifier.height(34.dp).clip(CircleShape).background(Palette.Seat).clickable(role = Role.Button, onClickLabel = "Changer l’affichage", onClick = onClick).padding(start = 12.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Icon(mode.icon, null, Modifier.size(17.dp), tint = Palette.Amber)
        Text(mode.label, style = Type.label, color = Palette.Screen, maxLines = 1)
        Icon(Icons.Down, null, Modifier.size(12.dp), tint = Palette.Dim)
    }
}

/** Pays, favoris et bouquets sur une seule ligne. */
@Composable
private fun FilterBar(settings: Settings, model: MainViewModel, trailing: @Composable () -> Unit) {
    val row = rememberLazyListState()
    val themes = remember(settings.country, settings.showAdult) {
        Theme.values().filter { theme ->
            (settings.showAdult || theme != Theme.ADULT) && when (settings.country) {
                Country.FRANCE -> theme != Theme.TDT && theme != Theme.MOVISTAR
                Country.SPAIN -> theme != Theme.TNT && theme != Theme.CANAL_PLUS && theme != Theme.OVERSEAS && theme != Theme.FRANCOPHONE
                null -> true
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        LazyRow(
            Modifier.weight(1f).then(if (LocalLayout.current.short) Modifier.fadingEnd() else Modifier).padding(vertical = 5.dp),
            row,
            PaddingValues(start = 20.dp, end = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item("pays") { CountrySwitch(settings.country) { country -> model.change { s -> s.copy(country = country, theme = s.theme.takeIf { it.fits(country) }) } } }
            item("favoris") {
                Pill("Favoris", settings.favouritesOnly, { model.change { it.copy(favouritesOnly = !it.favouritesOnly, theme = null) } }, icon = Icons.StarFilled)
            }
            items(themes, key = { it.name }) { theme ->
                val chosen = !settings.favouritesOnly && settings.theme == theme
                Pill(theme.label, chosen, { model.change { it.copy(theme = if (chosen) null else theme, favouritesOnly = false) } })
            }
        }
        trailing()
        if (LocalLayout.current.short) Spacer(Modifier.size(12.dp))
    }
}

private fun Theme?.fits(country: Country?): Boolean = when (country) {
    Country.FRANCE -> this != Theme.TDT && this != Theme.MOVISTAR
    Country.SPAIN -> this != Theme.TNT && this != Theme.CANAL_PLUS && this != Theme.OVERSEAS && this != Theme.FRANCOPHONE
    null -> true
}

/** France, Espagne ou les deux. */
@Composable
fun CountrySwitch(country: Country?, modifier: Modifier = Modifier, onChange: (Country?) -> Unit) {
    Segmented(
        listOf(null, Country.FRANCE, Country.SPAIN),
        country,
        { it?.label ?: "Tout" },
        onChange,
        modifier,
    )
}

private fun guideDays(content: GuideContent?, now: Int): List<LocalDate> {
    val today = Format.day(now)
    val end = content?.channels?.maxOfOrNull { it.guideEnd } ?: return emptyList()
    val last = Format.day(end - 120)
    return generateSequence(today) { it.plusDays(1) }.takeWhile { !it.isAfter(last) }.take(16).toList()
}

/** Sauts dans le temps au-dessus de la grille. */
@Composable
private fun TimelineBar(timeline: TimelineState, days: List<LocalDate>, now: Int, onJump: (Int) -> Unit) {
    val row = rememberLazyListState()
    val today = Format.day(now)
    val shownDay by remember(timeline) { derivedStateOf { Format.day((timeline.firstMinute + timeline.visibleMinutes * 0.3f).toInt()) } }
    val tonight = TvClock.minute(TvClock.eveningDay(now), LocalTime.of(20, 50))
    val isNow by remember(timeline, now) { derivedStateOf { now >= timeline.firstMinute && now <= timeline.firstMinute + timeline.visibleMinutes } }
    val isTonight by remember(timeline, now, tonight) {
        derivedStateOf {
            val shown = timeline.firstMinute + timeline.visibleMinutes * TimelineState.LEAD
            abs(shown - tonight) < minOf(20f, abs(shown - now))
        }
    }
    LaunchedEffect(timeline, days) {
        snapshotFlow { shownDay }.collect { day ->
            val index = days.indexOf(day)
            if (index > 0) row.animateScrollToItem(index) else if (index == 0) row.animateScrollToItem(0)
        }
    }
    LazyRow(
        Modifier.fillMaxWidth().padding(vertical = 5.dp),
        row,
        PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item("maintenant") { Pill("Maintenant", isNow && !isTonight, { onJump(now) }, dot = Palette.Coral) }
        item("soir") { Pill("Ce soir", isTonight, { onJump(tonight) }) }
        items(days.drop(1), key = { it.toString() }) { day ->
            Pill(if (day == today.plusDays(1)) "Demain" else Format.shortDay(day), !isNow && !isTonight && shownDay == day, {
                // On garde l'heure regardée : comparer deux soirées ne demande qu'un geste.
                val time = TvClock.time((timeline.firstMinute + timeline.visibleMinutes * TimelineState.LEAD).toInt(), Format.zone)
                onJump(TvClock.minute(day, time, Format.zone))
            })
        }
    }
}

/** Instants proposés par la liste et la mosaïque. */
@Composable
private fun MomentBar(moment: Moment, days: List<LocalDate>, onChange: (Moment) -> Unit) {
    val today = days.firstOrNull() ?: TvClock.today(Format.zone)
    LazyRow(
        Modifier.fillMaxWidth().padding(vertical = 5.dp),
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item("maintenant") { Pill("Maintenant", moment == Moment.Now, { onChange(Moment.Now) }, dot = Palette.Coral) }
        item("soir") { Pill("Ce soir", moment == Moment.Evening(today), { onChange(Moment.Evening(today)) }) }
        item("tard") { Pill("2e partie", moment == Moment.Late(today), { onChange(Moment.Late(today)) }) }
        items(days.drop(1), key = { it.toString() }) { day ->
            Pill(if (day == today.plusDays(1)) "Demain soir" else Format.shortDay(day), moment == Moment.Evening(day), { onChange(Moment.Evening(day)) })
        }
    }
}

@Composable
private fun NowButton(onClick: () -> Unit) {
    Row(
        Modifier
            .shadow(12.dp, CircleShape)
            .clip(CircleShape)
            .background(Palette.Screen)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LiveDot(size = 8.dp)
        Text("Maintenant", style = Type.strong, color = Palette.Night)
    }
}

/** Premier lancement : le guide arrive. */
@Composable
private fun FirstDownload(status: GuideStatus, onRetry: () -> Unit) {
    val progress = status.progress
    if (status.problem != null && progress == null && !status.checking) {
        EmptyState(
            Icons.Refresh,
            "Le guide n’est pas encore là",
            "${status.problem}. Une connexion est nécessaire la première fois ; ensuite, le guide reste consultable hors ligne.",
            action = "Réessayer",
            onAction = onRetry,
        )
        return
    }
    Column(Modifier.fillMaxSize().padding(32.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        Text(if (progress == null) "…" else "${(progress * 100).toInt()} %", style = Type.rank, color = Palette.Amber)
        Spacer(Modifier.height(8.dp))
        Text("Premier chargement du guide", style = Type.title, color = Palette.Screen, textAlign = TextAlign.Center)
        Text("Toutes les chaînes de France et d’Espagne", style = Type.body, color = Palette.Dim, textAlign = TextAlign.Center)
        Box(Modifier.padding(top = 22.dp).size(220.dp, 4.dp)) {
            ProgressLine(progress ?: 0.02f, Modifier.fillMaxWidth(), Palette.Amber, 4.dp)
        }
    }
}

@Composable
private fun NoChannel(settings: Settings, model: MainViewModel) {
    if (settings.favouritesOnly) {
        EmptyState(
            Icons.Star,
            "Aucune chaîne favorite",
            "Appuyez longuement sur une chaîne, dans n’importe quel affichage, pour l’ajouter ici.",
            action = "Voir toutes les chaînes",
            onAction = { model.change { it.copy(favouritesOnly = false) } },
        )
    } else {
        EmptyState(
            Icons.Tv,
            "Aucune chaîne à afficher",
            "Ce bouquet n’a pas de chaîne avec un programme dans le pays choisi.",
            action = "Tout afficher",
            onAction = { model.change { it.copy(country = null, theme = null) } },
        )
    }
}
