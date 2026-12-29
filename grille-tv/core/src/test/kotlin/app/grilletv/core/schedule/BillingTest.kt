package app.grilletv.core.schedule

import org.junit.Assert.assertEquals
import org.junit.Test

class BillingTest {

    private fun check(title: String, episode: String, headline: String, context: String) {
        val billing = Billing.of(title, episode)
        assertEquals(headline, billing.headline)
        assertEquals(context, billing.context)
    }

    @Test
    fun `l'affiche est dans le titre`() {
        check("Football : Ligue 1 McDonald's | Rennes / Lille", "", "Rennes / Lille", "Football : Ligue 1 McDonald's")
        check("Rugby : Top 14 - ASM Clermont / Vannes", "", "ASM Clermont / Vannes", "Rugby : Top 14")
        check("Crystal Palace / Arsenal", "Football. Premier League. 17e journée.", "Crystal Palace / Arsenal", "Football · Premier League · 17e journée")
        check("Sevilla FC vs RC Celta", "", "Sevilla FC vs RC Celta", "")
        check("Primera RFEF (J4): Real Jaén - UD Ibiza", "", "Real Jaén - UD Ibiza", "Primera RFEF (J4)")
    }

    @Test
    fun `la compétition passe avant la journée`() {
        check("Jornada 20: Real Valladolid CF - Burgos", "LaLiga Hypermotion", "Real Valladolid CF - Burgos", "LaLiga Hypermotion · Jornada 20")
        check("Jornada 20: Baskonia - Valencia Basket", "Euroliga de baloncesto", "Baskonia - Valencia Basket", "Euroliga de baloncesto · Jornada 20")
    }

    @Test
    fun `l'affiche est dans le sous-titre`() {
        check("Football : Ligue 1", "Lyon / Lens", "Lyon / Lens", "Football : Ligue 1")
        check("Primera Federación", "Jornada 14: Alcorcón - Zaragoza", "Alcorcón - Zaragoza", "Primera Federación · Jornada 14")
        check("Torneo LaLiga FC Futures", "Cuartos de final: PSG - Barcelona", "PSG - Barcelona", "Torneo LaLiga FC Futures · Cuartos de final")
    }

    @Test
    fun `sans affiche, le titre reste le titre`() {
        check("Mundial F1 - GP de Las Vegas", "Carrera", "Mundial F1 - GP de Las Vegas", "Carrera")
        check("Ski alpin : Coupe du monde à Bormio", "Super G messieurs.", "Ski alpin : Coupe du monde à Bormio", "Super G messieurs")
        check("Basket-ball : Euroligue masculine", "", "Basket-ball : Euroligue masculine", "")
        check("European Poker Tour", "Monte Carlo day 1", "European Poker Tour", "Monte Carlo day 1")
    }
}
