package app.grilletv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.grilletv.core.schedule.Channel
import app.grilletv.core.schedule.Programme
import app.grilletv.core.streaming.Announcement
import app.grilletv.core.streaming.Title
import app.grilletv.ui.channel.ChannelScreen
import app.grilletv.ui.components.Card
import app.grilletv.ui.components.NavigationScrim
import app.grilletv.ui.components.Target
import app.grilletv.ui.detail.AnnouncementSheet
import app.grilletv.ui.detail.ProgrammeSheet
import app.grilletv.ui.detail.TitleSheet
import app.grilletv.ui.evening.EveningScreen
import app.grilletv.ui.guide.GuideScreen
import app.grilletv.ui.search.SearchScreen
import app.grilletv.ui.settings.ChannelMenu
import app.grilletv.ui.settings.DisplaySheet
import app.grilletv.ui.settings.SettingsScreen
import app.grilletv.ui.streaming.StreamingScreen
import app.grilletv.ui.theme.Icons
import app.grilletv.ui.theme.Palette
import app.grilletv.ui.theme.Type
import app.grilletv.ui.upcoming.UpcomingScreen
import kotlinx.coroutines.launch

enum class Tab(val label: String, val icon: ImageVector) {
    GUIDE("Guide", Icons.Guide),
    EVENING("Ce soir", Icons.Moon),
    UPCOMING("À venir", Icons.Calendar),
    STREAMING("Streaming", Icons.Play),
    SEARCH("Recherche", Icons.Search),
}

/** Contenu d'une feuille montant du bas de l'écran. */
private sealed interface Sheet {
    class Broadcast(val programme: Programme) : Sheet
    class Catalogue(val title: Title) : Sheet
    class Coming(val announcement: Announcement) : Sheet
    class Menu(val channel: Channel) : Sheet
    data object Display : Sheet
}

private const val SETTINGS = "réglages"

@Composable
fun GrilleTvApp(model: MainViewModel, start: Tab = Tab.GUIDE) {
    var tab by rememberSaveable { mutableStateOf(start) }
    // Écrans empilés par-dessus les onglets : une chaîne, les réglages.
    var pages by rememberSaveable { mutableStateOf(ArrayList<String>()) }
    val sheets = remember { mutableStateListOf<Sheet>() }
    val saved = rememberSaveableStateHolder()
    val lifecycle = LocalLifecycleOwner.current

    LaunchedEffect(lifecycle) { lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { model.whileVisible() } }

    fun push(page: String) {
        if (pages.lastOrNull() != page) pages = ArrayList(pages + page)
    }

    fun pop() {
        pages = ArrayList(pages.dropLast(1))
    }

    fun openChannel(channel: Channel) {
        sheets.clear()
        push(channel.key)
    }

    fun open(card: Card) {
        sheets.add(
            when (val target = card.target) {
                is Target.Broadcast -> Sheet.Broadcast(target.programme)
                is Target.Catalogue -> Sheet.Catalogue(target.title)
                is Target.Coming -> Sheet.Coming(target.announcement)
            },
        )
    }

    BackHandler(tab != Tab.GUIDE && pages.isEmpty()) { tab = Tab.GUIDE }
    BackHandler(pages.isNotEmpty()) { pop() }

    BoxWithConstraints(Modifier.fillMaxSize().background(Palette.Night)) {
        val bars = WindowInsets.systemBars.union(WindowInsets.displayCutout)
        val insets = bars.asPaddingValues()
        val short = maxHeight < 480.dp
        val rail = maxWidth >= 720.dp || (short && maxWidth >= 560.dp)
        val layout = ScreenLayout(
            top = insets.calculateTopPadding(),
            bottom = insets.calculateBottomPadding() + if (rail) 0.dp else BAR,
            short = short,
            wide = maxWidth >= 600.dp,
            height = maxHeight,
        )
        CompositionLocalProvider(LocalLayout provides layout) {
            Row(Modifier.fillMaxSize()) {
                if (rail) {
                    NavigationRail(tab, Modifier.windowInsetsPadding(bars.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical))) {
                        pages = ArrayList()
                        tab = it
                    }
                }
                Box(Modifier.weight(1f).fillMaxHeight().windowInsetsPadding(bars.only(if (rail) WindowInsetsSides.End else WindowInsetsSides.Horizontal))) {
                    val shown = pages.lastOrNull()
                    AnimatedContent(shown ?: tab.name, transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) }, label = "écran") { screen ->
                        saved.SaveableStateProvider(screen) {
                            when (screen) {
                                Tab.GUIDE.name -> GuideScreen(model, { sheets.add(Sheet.Broadcast(it)) }, ::openChannel, { sheets.add(Sheet.Menu(it)) }, { sheets.add(Sheet.Display) }, { push(SETTINGS) })
                                Tab.EVENING.name -> EveningScreen(model, ::open, { sheets.add(Sheet.Broadcast(it)) }, ::openChannel)
                                Tab.UPCOMING.name -> UpcomingScreen(model, ::open)
                                Tab.STREAMING.name -> StreamingScreen(model, ::open)
                                Tab.SEARCH.name -> SearchScreen(model, ::open, { sheets.add(Sheet.Broadcast(it)) }, ::openChannel)
                                SETTINGS -> SettingsScreen(model, { sheets.add(Sheet.Display) }, ::pop)
                                else -> ChannelScreen(screen, model, { sheets.add(Sheet.Broadcast(it)) }, ::pop)
                            }
                        }
                    }
                }
            }
            if (rail) {
                NavigationScrim(Palette.Night)
            } else {
                NavigationBar(tab, insets.calculateBottomPadding(), Modifier.align(Alignment.BottomCenter)) {
                    pages = ArrayList()
                    tab = it
                }
            }
            Sheets(sheets, model, ::openChannel)
        }
    }
}

private val BAR = 64.dp

@Composable
private fun NavigationBar(selected: Tab, inset: Dp, modifier: Modifier, onSelect: (Tab) -> Unit) {
    Column(modifier.fillMaxWidth()) {
        // Le contenu s'éteint doucement avant la barre.
        Box(Modifier.fillMaxWidth().height(18.dp).background(Brush.verticalGradient(listOf(Color.Transparent, Palette.Night))))
        Row(
            Modifier
                .fillMaxWidth()
                .background(Palette.Night)
                // La barre arrête les gestes : on ne touche pas ce qui défile dessous.
                .clickable(remember { MutableInteractionSource() }, indication = null) {}
                .padding(start = 6.dp, end = 6.dp, bottom = inset)
                .height(BAR),
            verticalAlignment = Alignment.CenterVertically,
        ) { for (tab in Tab.values()) NavigationItem(tab, tab == selected, Modifier.weight(1f)) { onSelect(tab) } }
    }
}

@Composable
private fun NavigationRail(selected: Tab, modifier: Modifier, onSelect: (Tab) -> Unit) {
    Column(modifier.fillMaxHeight().width(84.dp).verticalScroll(rememberScrollState()).padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)) {
        for (tab in Tab.values()) NavigationItem(tab, tab == selected, Modifier.fillMaxWidth()) { onSelect(tab) }
    }
}

@Composable
private fun NavigationItem(tab: Tab, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val color by animateColorAsState(if (selected) Palette.Amber else Palette.Faint, label = "onglet")
    val glow by animateColorAsState(if (selected) Palette.Amber.copy(alpha = 0.16f) else Color.Transparent, label = "onglet")
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected }
            .testTag(tab.name)
            .padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(Modifier.size(54.dp, 28.dp).clip(CircleShape).background(glow), contentAlignment = Alignment.Center) {
            Icon(tab.icon, null, Modifier.size(21.dp), tint = color)
        }
        // Cinq onglets côte à côte : en très gros caractères, leurs noms se toucheraient.
        val screen = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(screen.density, screen.fontScale.coerceAtMost(1.15f))) {
            Text(tab.label, style = Type.tiny, color = if (selected) Palette.Screen else Palette.Faint, maxLines = 1, softWrap = false)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Sheets(sheets: MutableList<Sheet>, model: MainViewModel, onChannel: (Channel) -> Unit) {
    val current = sheets.lastOrNull() ?: return
    val layout = LocalLayout.current
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    fun close() {
        scope.launch { state.hide() }.invokeOnCompletion { sheets.clear() }
    }
    ModalBottomSheet(
        onDismissRequest = { sheets.clear() },
        // L'écran d'où l'on vient reste visible en haut.
        modifier = Modifier.padding(top = layout.top + if (layout.short) 6.dp else 26.dp),
        sheetState = state,
        sheetMaxWidth = 680.dp,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        containerColor = Palette.Stage,
        contentColor = Palette.Screen,
        scrimColor = Color(0xB3000000),
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        val back: (() -> Unit)? = if (sheets.size > 1) ({ sheets.removeAt(sheets.lastIndex) }) else null
        BackHandler(back != null) { back?.invoke() }
        val openProgramme: (Programme) -> Unit = { sheets.add(Sheet.Broadcast(it)) }
        Box {
            when (current) {
                is Sheet.Broadcast -> key(current.programme.key) { ProgrammeSheet(current.programme, model, openProgramme, onChannel, back, ::close) }
                is Sheet.Catalogue -> key(current.title.id) { TitleSheet(current.title, model, openProgramme, back, ::close) }
                is Sheet.Coming -> AnnouncementSheet(current.announcement, model, openProgramme, back, ::close)
                is Sheet.Menu -> ChannelMenu(current.channel, model, { onChannel(current.channel) }, ::close)
                Sheet.Display -> DisplaySheet(model)
            }
            NavigationScrim(Palette.Stage)
        }
    }
}
