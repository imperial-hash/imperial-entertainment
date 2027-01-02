package app.bbmplay
import app.bbmplay.data.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
/** "Music only" tells music from the rest. */
class PlacesTest {
    @Test fun tellsMusic() { fun t(title: String, who: String = "Someone", s: Int = 200) = YouTube.musical(Track("x", title, listOf(Ref(who)), seconds = s))
        assertTrue(t("Machel Montano - Like Ah Boss (Official Music Video)")); assertTrue(t("Savannah Grass", "Kes - Topic")); assertTrue(t("Kes - Hello")); assertTrue(t("Soca 2026 Mix", s = 4000)); assertFalse(t("Cop Has No Idea Police Already Matched Her DNA")); assertFalse(t("I Ate The World's Rarest Foods", "Chef Nick", 900)) }
    /** Over the real network, when asked for. */
    @Test fun live() = runBlocking { if (System.getenv("LIVE") == null) return@runBlocking; YtMusic.region = "TT"
        runCatching { YouTube.music("soca music").entries.take(6).forEach { println("music: " + ((it as? Song)?.track?.let { t -> t.title + " | " + t.artist } ?: it)) } }.onFailure { println("music: $it") }
        runCatching { YouTube.home(null, "Trinidad and Tobago", null, true).let { f -> println("home: " + f.shelves.map { it.title + " " + it.entries.size } + f.chips.map { it.title }) } }.onFailure { println("home: $it") }; Unit }
    @Test fun topics() = runBlocking { if (System.getenv("LIVE") == null) return@runBlocking; YtMusic.region = "TT"
        for (t in listOf("Soca", "Dancehall", "R&B", "Steelpan", "Gospel")) runCatching { val f = YouTube.home(t, "Trinidad and Tobago", null, true); println("topic $t: " + f.shelves.map { it.title + " " + it.entries.size + " " + it.entries.take(2).map { e -> e.javaClass.simpleName } } + " next ${f.next?.take(12)}"); val m = YouTube.homeMore(f.next!!); println("  more ${m.shelves.map { it.entries.size }} ${m.next?.take(8)}") }.onFailure { println("topic $t: $it") } }
    /** A song asked for by name comes first, by the one who made it. */
    @Test fun byName() = runBlocking { if (System.getenv("LIVE") == null) return@runBlocking; YtMusic.region = "TT"
        for (q in listOf("avicii wake me up", "machel montano like ah boss", "adele hello")) { fun show(n: String, l: List<Entry>) = l.take(6).forEach { println("find $q | $n | " + ((it as? Song)?.track?.let { t -> t.title + " - " + t.artist + " " + t.seconds } ?: (it as? Tile)?.card?.let { c -> "[" + c.kind + "] " + c.title })) }
            runCatching { YouTube.search(q).let { show("youtube", it.entries) } }.onFailure { println("find $it") }; runCatching { YouTube.music(q).let { show("music", it.entries) } }.onFailure { println("find $it") }
            runCatching { YtMusic.search(q, SearchKind.Songs).let { show("ytm-songs", listOfNotNull(it.top) + it.entries) } }.onFailure { println("find $it") }; runCatching { show("archive", Concerts.search(q)) }.onFailure { println("find $it") }; runCatching { show("commons", Commons.find(q).map { Song(it) }) }.onFailure { println("find $it") } } }
}
