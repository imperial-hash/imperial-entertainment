package app.bbmplay
import app.bbmplay.data.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
/** Audius is read rightly, and "Music only" tells music from the rest. */
class PlacesTest {
    @Test fun readsAudius() { val l = Audius.tracks(Json.parseToJsonElement(javaClass.getResource("/audius.json")!!.readText())); l.forEach { println("${it.title} | ${it.artist} | ${it.seconds} | ${it.rights}") }
        assertTrue(l.size >= 6); assertTrue(l.all { it.id.startsWith("https://api.audius.co/v1/tracks/") && it.artist.isNotEmpty() && it.seconds > 0 && it.rights!!.page!!.startsWith("https://audius.co/") && it.source == Source.Archive }); assertFalse(l[0].rights!!.save); assertTrue(l.all { it.quality == "MP3" }) }
    @Test fun leavesOutWhatIsClosed() = assertEquals(0, Audius.tracks(Json.parseToJsonElement("""{"data":[{"id":"a","title":"x","is_stream_gated":true},{"id":"b","title":"x","is_streamable":false},{"id":"../c","title":"x"},{"id":"d","title":"x","access":{"stream":false}}]}""")).size)
    @Test fun tellsMusic() { fun t(title: String, who: String = "Someone", s: Int = 200) = YouTube.musical(Track("x", title, listOf(Ref(who)), seconds = s))
        assertTrue(t("Machel Montano - Like Ah Boss (Official Music Video)")); assertTrue(t("Savannah Grass", "Kes - Topic")); assertTrue(t("Kes - Hello")); assertTrue(t("Soca 2026 Mix", s = 4000)); assertFalse(t("Cop Has No Idea Police Already Matched Her DNA")); assertFalse(t("I Ate The World's Rarest Foods", "Chef Nick", 900)) }
    /** Over the real network, when asked for. */
    @Test fun live() = runBlocking { if (System.getenv("LIVE") == null) return@runBlocking; YtMusic.region = "TT"
        val a = Audius.search("soca"); println("audius ${a.entries.size} next ${a.next}"); assertTrue(a.entries.isNotEmpty()); val b = Audius.more(a.next!!); assertNotEquals(a.entries[0].key, b.entries[0].key)
        runCatching { YouTube.music("soca music").entries.take(6).forEach { println("music: " + ((it as? Song)?.track?.let { t -> t.title + " | " + t.artist } ?: it)) } }.onFailure { println("music: $it") }
        runCatching { YouTube.home(null, "Trinidad and Tobago", null, true).let { f -> println("home: " + f.shelves.map { it.title + " " + it.entries.size } + f.chips.map { it.title }) } }.onFailure { println("home: $it") }; Unit }
    @Test fun topics() = runBlocking { if (System.getenv("LIVE") == null) return@runBlocking; YtMusic.region = "TT"
        for (t in listOf("Soca", "Dancehall", "R&B", "Steelpan", "Gospel")) runCatching { val f = YouTube.home(t, "Trinidad and Tobago", null, true); println("topic $t: " + f.shelves.map { it.title + " " + it.entries.size + " " + it.entries.take(2).map { e -> e.javaClass.simpleName } } + " next ${f.next?.take(12)}"); val m = YouTube.homeMore(f.next!!); println("  more ${m.shelves.map { it.entries.size }} ${m.next?.take(8)}") }.onFailure { println("topic $t: $it") } }
}
