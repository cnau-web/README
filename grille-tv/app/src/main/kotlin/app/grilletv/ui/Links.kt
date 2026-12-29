package app.grilletv.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.widget.Toast
import app.grilletv.core.schedule.Programme

/** Échanges avec les autres applications : vidéo, agenda, partage. */
object Links {

    fun open(context: Context, url: String) = start(context, Intent(Intent.ACTION_VIEW, Uri.parse(url)), "Aucune application ne peut ouvrir ce lien")

    /** Quand aucune bande-annonce n'est référencée, une recherche précise fait l'affaire. */
    fun searchTrailer(context: Context, title: String, year: Int, spanish: Boolean) {
        val words = listOf(title, if (year > 0) year.toString() else "", if (spanish) "tráiler" else "bande-annonce").filter { it.isNotEmpty() }.joinToString(" ")
        open(context, "https://www.youtube.com/results?search_query=" + Uri.encode(words))
    }

    fun addToCalendar(context: Context, p: Programme) {
        val intent = Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, p.start * 60_000L)
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, p.stop * 60_000L)
            .putExtra(CalendarContract.Events.TITLE, p.title)
            .putExtra(CalendarContract.Events.EVENT_LOCATION, p.channel.name)
            .putExtra(CalendarContract.Events.DESCRIPTION, listOf(p.episodeLabel, p.episodeTitle, p.description).filter { it.isNotEmpty() }.joinToString("\n"))
        start(context, intent, "Aucune application d’agenda n’est installée")
    }

    fun share(context: Context, text: String) {
        val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        start(context, Intent.createChooser(intent, null), "Partage impossible")
    }

    private fun start(context: Context, intent: Intent, failure: String) {
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, failure, Toast.LENGTH_SHORT).show()
        }
    }
}
