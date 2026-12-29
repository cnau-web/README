package app.grilletv

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import app.grilletv.core.catalogue.Country
import app.grilletv.core.source.GuideSource
import app.grilletv.data.CardStyle
import app.grilletv.data.Density
import app.grilletv.data.GuideMode
import app.grilletv.ui.Tab
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

const val PHONE = "w411dp-h891dp-normal-long-notround-any-420dpi-keyshidden-nonav"
const val SMALL_PHONE = "w360dp-h640dp-normal-long-notround-any-xhdpi-keyshidden-nonav"
const val LANDSCAPE = "w891dp-h411dp-normal-long-notround-land-420dpi-keyshidden-nonav"
const val TABLET = "w1280dp-h800dp-xlarge-notlong-notround-land-xhdpi-keyshidden-nonav"

/** Rendu de chaque écran avec les vrais guides ; ignoré si aucun dossier de données n'est fourni. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
abstract class ScreenTest {
    @get:Rule
    val compose = createEmptyComposeRule()
    protected val stage by lazy { Stage(compose) }

    @After
    fun close() = stage.close()

    protected fun text(text: String, substring: Boolean = false): SemanticsNodeInteraction = compose.onAllNodesWithText(text, substring).onFirst()

    protected fun choose(tab: Tab) = compose.onNodeWithTag(tab.name).performClick()

    protected fun go(tab: Tab) {
        choose(tab)
        stage.waitFor { compose.onAllNodesWithContentDescription("Chargement").fetchSemanticsNodes().isEmpty() }
        stage.settle()
    }

    protected fun tap(text: String, substring: Boolean = false) {
        text(text, substring).performClick()
        stage.settle()
    }

    protected fun tapLabel(label: String) {
        compose.onAllNodesWithContentDescription(label).onFirst().performClick()
        stage.settle()
    }

    protected fun hold(label: String) {
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.OnLongClick) and hasContentDescription(label, substring = true)).onFirst().performSemanticsAction(SemanticsActions.OnLongClick)
        stage.settle()
    }

    protected fun type(text: String) {
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput(text)
        stage.settle()
    }

    /** Fait défiler l'écran ([last] faux) ou la feuille ouverte jusqu'à ce texte. */
    protected fun scrollTo(text: String, last: Boolean = false) {
        val lists = compose.onAllNodes(hasScrollToNodeAction())
        (if (last) lists.onLast() else lists.onFirst()).performScrollToNode(hasText(text, substring = true))
        stage.settle()
    }
}

class GuideScreensTest : ScreenTest() {
    @Test
    fun grille() {
        stage.open()
        stage.shoot("guide-grille")
    }

    @Test
    fun `en direct`() {
        stage.open { it.copy(guideMode = GuideMode.LIST) }
        stage.shoot("guide-direct")
    }

    @Test
    fun mosaïque() {
        stage.open { it.copy(guideMode = GuideMode.MOSAIC) }
        stage.shoot("guide-mosaique")
    }

    @Test
    fun colonnes() {
        stage.open { it.copy(guideMode = GuideMode.COLUMNS) }
        stage.shoot("guide-colonnes")
    }
}

class SpainScreensTest : ScreenTest() {
    @Test
    fun `grille espagnole`() {
        stage.open { it.copy(country = Country.SPAIN) }
        stage.shoot("guide-grille-espagne")
    }

    @Test
    fun `liste espagnole, grand affichage`() {
        stage.open { it.copy(country = Country.SPAIN, guideMode = GuideMode.LIST, density = Density.LARGE) }
        tap("Ce soir")
        stage.shoot("guide-direct-espagne")
    }

    @Test
    fun `soirée espagnole`() {
        stage.open { it.copy(country = Country.SPAIN) }
        go(Tab.EVENING)
        stage.shoot("soir-espagne")
    }
}

class EveningScreensTest : ScreenTest() {
    @Test
    fun affiches() {
        stage.open()
        go(Tab.EVENING)
        stage.shoot("soir-affiches")
        scrollTo("Sport")
        stage.shoot("soir-affiches-2")
        scrollTo("Chaîne par chaîne")
        stage.shoot("soir-chaines")
    }

    @Test
    fun liste() {
        stage.open { it.copy(cardStyle = CardStyle.LIST) }
        go(Tab.EVENING)
        stage.shoot("soir-liste")
    }
}

class UpcomingScreensTest : ScreenTest() {
    @Test
    fun affiches() {
        stage.open()
        go(Tab.UPCOMING)
        stage.shoot("avenir-affiches")
        scrollTo("Dans les prochaines semaines")
        stage.shoot("avenir-semaines")
    }

    @Test
    fun liste() {
        stage.open { it.copy(cardStyle = CardStyle.LIST) }
        go(Tab.UPCOMING)
        stage.shoot("avenir-liste")
    }
}

class StreamingScreensTest : ScreenTest() {
    @Test
    fun affiches() {
        stage.open()
        go(Tab.STREAMING)
        stage.shoot("streaming-affiches")
        scrollTo("Viennent d")
        stage.shoot("streaming-affiches-2")
    }

    @Test
    fun liste() {
        stage.open { it.copy(cardStyle = CardStyle.LIST) }
        go(Tab.STREAMING)
        tap("Netflix")
        stage.shoot("streaming-liste")
    }
}

class SheetScreensTest : ScreenTest() {
    @Test
    fun `fiche d'un film`() {
        stage.open()
        go(Tab.EVENING)
        tap("Mortal Kombat II")
        stage.shoot("fiche-film")
        reach("Acteurs principaux")
        stage.shoot("fiche-film-2")
        reach("Fiche technique")
        stage.shoot("fiche-film-3")
    }

    @Test
    fun `fiche d'une série`() {
        stage.open()
        go(Tab.EVENING)
        scrollTo("The White Lotus")
        tap("The White Lotus")
        stage.shoot("fiche-serie")
    }

    @Test
    fun `fiche d'un titre en streaming`() {
        stage.open()
        go(Tab.STREAMING)
        tap("Dexter - Résurrection")
        stage.shoot("fiche-streaming")
        reach("Où le regarder")
        stage.shoot("fiche-streaming-2")
    }

    @Test
    fun `fiche d'un match`() {
        stage.open()
        go(Tab.EVENING)
        scrollTo("Sport")
        tap("Everton", substring = true)
        stage.shoot("fiche-match")
    }

    /** Fait défiler la feuille ouverte jusqu'à cette rubrique. */
    private fun reach(title: String) {
        compose.onAllNodesWithText(title).onLast().performScrollTo()
        stage.settle()
    }
}

class ToolScreensTest : ScreenTest() {
    @Test
    fun recherche() {
        stage.open()
        go(Tab.SEARCH)
        stage.shoot("recherche")
        type("dune")
        stage.shoot("recherche-dune")
    }

    @Test
    fun affichage() {
        stage.open()
        tap("Grille")
        stage.shoot("affichage")
    }

    @Test
    fun réglages() {
        stage.open()
        tapLabel("Réglages")
        stage.shoot("reglages")
        scrollTo("Contenu du guide")
        stage.shoot("reglages-2")
    }

    @Test
    fun `menu et page d'une chaîne`() {
        stage.open()
        hold("TF1")
        stage.shoot("chaine-menu")
        tap("Voir toute sa programmation")
        stage.shoot("chaine")
    }
}

@Config(application = NewApp::class)
class FirstLaunchTest : ScreenTest() {
    private val app get() = stage.app as NewApp

    @Test
    fun `premier chargement, puis la grille`() {
        stage.open(ready = false)
        stage.waitFor { (app.graph.guides.status.value.progress ?: 0f) > 0.3f }
        stage.shoot("premier-chargement")
        app.gate.countDown()
        stage.waitFor(60) { app.graph.guides.status.value.let { !it.checking && it.downloads.isEmpty() } }
        stage.shoot("premier-guide")
        // La France, plus longue à télécharger, prend quand même sa place en haut de la grille.
        text("TNT · France").assertIsDisplayed()
        for (source in GuideSource.values()) assertTrue(source.title, app.graph.guides.sourceStatus(source).checkedAt > 0)
        assertTrue(app.graph.guides.schedule.value.channels.size > 2000)
    }

    @Test
    fun `premier lancement sans réseau`() {
        stage.open(online = false, ready = false)
        stage.shoot("sans-reseau-guide")
        choose(Tab.EVENING)
        stage.shoot("sans-reseau-soir")
        choose(Tab.STREAMING)
        stage.shoot("sans-reseau-streaming")
    }
}

class ShapesScreensTest : ScreenTest() {
    @Test
    @Config(qualifiers = SMALL_PHONE, fontScale = 1.3f)
    fun `petit téléphone, grands caractères`() {
        stage.open()
        stage.shoot("petit-guide")
        go(Tab.EVENING)
        stage.shoot("petit-soir")
    }

    @Test
    @Config(qualifiers = LANDSCAPE)
    fun `à l'horizontale`() {
        stage.open()
        stage.shoot("horizontal-guide")
        go(Tab.EVENING)
        stage.shoot("horizontal-soir")
    }

    @Test
    @Config(qualifiers = TABLET)
    fun tablette() {
        stage.open()
        stage.shoot("tablette-guide")
        go(Tab.STREAMING)
        stage.shoot("tablette-streaming")
    }
}
