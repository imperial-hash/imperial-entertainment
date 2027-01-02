package app.bbmplay
import app.bbmplay.data.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
/** What was asked for comes first, and the DJ leaves out what is no proper song. */
class AskedTest {
    private fun s(title: String, who: String, sec: Int = 240) = Song(Track("$title$who", title, listOf(Ref(who)), seconds = sec))
    private fun first(q: String, vararg l: Song) = Asked.order(l.toList(), q).map { (it as Song).track.title + " - " + it.track.artist }
    @Test fun theRealSongFirst() { val l = first("avicii wake me up", s("Wake Me Up (By Avicii) (feat. Aloe Blacc)", "ZZang KARAOKE"), s("Avicii - The Nights (Lyrics)", "Unique Sound", 174), s("Wake Me Up", "MK"), s("Avicii - Wake Me Up (Mellen Gi Remix) [Lyrics]", "TrapMusicHDTV"), s("Wake Me Up (Avicii Cover)", "Really Slow Motion"), s("Avicii - Wake Me Up (Official Video)", "AviciiOfficialVEVO", 273), s("Wake Me Up", "Avicii", 248))
        println(l); assertEquals(setOf("Avicii - Wake Me Up (Official Video) - AviciiOfficialVEVO", "Wake Me Up - Avicii"), l.take(2).toSet()); assertFalse(l.any { "Nights" in it }); assertTrue(l.indexOfFirst { "KARAOKE" in it } > 1) }
    @Test fun askedForACover() = assertTrue("Karaoke" in first("avicii wake me up karaoke", s("Wake Me Up", "Avicii"), s("Avicii - Wake Me Up (Karaoke Version)", "Sing King"))[0])
    @Test fun generalWordsKeepTheirOrder() = assertEquals(listOf("SOCA Mix 2026 - OSOCITY", "Soca 2026 Mix - DJ Private Ryan"), first("soca mix 2026", s("SOCA Mix 2026", "OSOCITY", 4000), s("Soca 2026 Mix", "DJ Private Ryan", 3000)))
    @Test fun djPicks() { val l = Dj.pick(listOf(s("Soca Mix 2026", "DJ", 4000), s("Savannah Grass", "Kes"), s("Kes - Savannah Grass (Official Video)", "Kes"), s("Hello", "Kes"), s("Famalay", "Skinny Fabulous"), s("Famalay (Karaoke)", "X")).map { it.track }, emptyList()).map { it.title }; println(l); assertEquals(listOf("Savannah Grass", "Famalay", "Hello"), l) }
    @Test fun live() = runBlocking { if (System.getenv("LIVE") == null) return@runBlocking; YtMusic.region = "TT"
        for (q in listOf("avicii wake me up", "machel montano like ah boss", "adele hello", "kes savannah grass")) runCatching { YouTube.find(q).entries.take(8).forEach { println("find $q | " + (it as Song).track.let { t -> t.title + " - " + t.artist + " " + t.seconds }) } }.onFailure { println("find $q $it") }
        for (k in listOf("Soca", "Dancehall")) runCatching { YouTube.singles(k).let { println("dj $k ${it.size}"); it.take(12).forEach { t -> println("dj $k | ${t.title} - ${t.artist} ${t.seconds}") } } }.onFailure { println("dj $k $it") } }
}
