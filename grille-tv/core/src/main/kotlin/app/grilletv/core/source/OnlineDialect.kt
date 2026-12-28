package app.grilletv.core.source

import app.grilletv.core.guide.Folding
import app.grilletv.core.guide.InfoDraft
import app.grilletv.core.xmltv.RawInfo

/** Chaînes gratuites en ligne (Samsung TV Plus, Pluto TV, Plex). */
class OnlineDialect : StandardDialect() {

    override fun addCategory(category: String, out: InfoDraft) {
        for (part in category.split(',')) part.trim().let { if (it.isNotEmpty()) out.categories.add(it) }
    }

    override fun read(raw: RawInfo, channelId: String, channelName: String, out: InfoDraft) {
        super.read(raw, channelId, channelName, out)
        EPISODE.matchEntire(out.title)?.let { m ->
            val before = m.groupValues[1].trim(' ', '-', '–', ':')
            val after = m.groupValues[4].trim(' ', '-', '–', ':')
            out.season = m.groupValues[2].toIntOrNull() ?: 0
            out.episode = m.groupValues[3].toIntOrNull() ?: 0
            out.title = before.ifEmpty { channelName.ifEmpty { after } }
            if (after.isNotEmpty() && out.episodeTitle.isEmpty()) out.episodeTitle = after
        }
        NUMBERED.matchEntire(out.title)?.let { m ->
            out.title = m.groupValues[1]
            if (out.episode == 0) out.episode = m.groupValues[2].toIntOrNull() ?: 0
        }
        // « Big Time Rush: El Gran Videoclip », alors que l'épisode est déjà donné à part.
        val suffix = ": " + out.episodeTitle
        if (out.episodeTitle.isNotEmpty() && out.title.length > suffix.length && Folding.fold(out.title).endsWith(" " + Folding.fold(out.episodeTitle))) {
            val colon = out.title.indexOf(": ")
            if (colon > 0) out.title = out.title.substring(0, colon)
        }
        finish(out, channelName)
    }

    private companion object {
        // « Cuéntame - S09 E05 », « SunnyBunnies S4 EP8 », « Rumbo Viajero - S1:E20 Viena », « S01 E04 Party Girls »
        val EPISODE = Regex("""^(.*?)\bS(\d{1,4})\s?:?\s?EP?\.?\s?(\d{1,5})\b(.*)$""")
        val NUMBERED = Regex("""^(.+?) \(No\. (\d{1,5})\)$""")
    }
}
