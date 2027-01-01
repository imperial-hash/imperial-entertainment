package app.bbmplay

import app.bbmplay.data.*
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.After
import org.junit.Test

class YouTubeReadTest {
    private fun tracks(s: String) = YouTube.read(Json.parseToJsonElement(s)).entries.map { (it as Song).track }

    @Test fun readsVideosAndTheNextPage() {
        val r = YouTube.read(Json.parseToJsonElement("""{"contents":[
            {"videoRenderer":{"videoId":"abcdefghijk","title":{"runs":[{"text":"A talk"}]},"ownerText":{"runs":[{"text":"Some Channel"}]},"lengthText":{"simpleText":"1:02:03"}}},
            {"videoRenderer":{"videoId":"livelivelive","title":{"runs":[{"text":"On air"}]},"ownerText":{"runs":[{"text":"News"}]}}},
            {"continuationItemRenderer":{"continuationEndpoint":{"continuationCommand":{"token":"NEXT"}}}}]}"""))
        val t = (r.entries.single() as Song).track
        assertEquals("abcdefghijk", t.id); assertEquals("A talk", t.title); assertEquals("Some Channel", t.artist)
        assertEquals(3723, t.seconds); assertEquals(Source.YouTube, t.source); assertEquals("NEXT", r.next)
    }
    @Test fun readsTheNewerShape() {
        val l = tracks("""{"lockupViewModel":{"contentId":"8dZdUzdVwLQ","contentType":"LOCKUP_CONTENT_TYPE_VIDEO",
            "contentImage":{"thumbnailViewModel":{"overlays":[{"thumbnailBottomOverlayViewModel":{"badges":[{"thumbnailBadgeViewModel":{"text":"1:54:41"}}]}}]}},
            "metadata":{"lockupMetadataViewModel":{"title":{"content":"Old songs"},"metadata":{"contentMetadataViewModel":{"metadataRows":[{"metadataParts":[{"text":{"content":"Highway Heart"}}]}]}}}}}}""")
        assertEquals("Old songs", l.single().title); assertEquals("Highway Heart", l.single().artist); assertEquals(6881, l.single().seconds)
    }
    @Test fun readsARealAnswer() {
        val f = System.getenv("YT_SAMPLE")?.let { java.io.File(it) }; org.junit.Assume.assumeTrue(f != null)
        val l = tracks(f!!.readText()); println("real: ${l.size}"); l.take(5).forEach { println("  ${it.id} | ${it.title} | ${it.artist} | ${it.seconds}") }
        assertTrue(l.size > 5); assertTrue(l.all { it.artist != "YouTube" && it.seconds > 0 })
    }
    @Test fun unservedCountriesFallBack() {
        YtMusic.region = "TT"; assertEquals("US", YtMusic.region)
        YtMusic.region = "IN"; assertEquals("IN", YtMusic.region)
    }

    private fun sample(n: String): kotlinx.serialization.json.JsonElement { val f = System.getenv("YT_DIR")?.let { java.io.File(it, n) }; org.junit.Assume.assumeTrue(f != null && f.exists()); return Json.parseToJsonElement(f!!.readText()) }
    @After fun clear() { YouTube.wire = null; YouTube.account = null; YouTube.apiWire = null; YouTube.device = null }
    private object Me : YouTube.Account { override val signed = true; override fun cookies(): String? = null; override fun keep(fresh: List<String>) {} }

    @Test fun stationsOfTrinidad() { val l = TrinidadRadio.all; assertEquals(69, l.size); assertEquals(l.size, l.map { it.id }.toSet().size); assertEquals(l.size, l.map { it.title }.toSet().size); assertEquals("i95.5 FM", TrinidadRadio.search("95.5").single().title); assertTrue(TrinidadRadio.search("soca").size > 3) }
    private object Phone : YouTube.Device { override val name = "me@example.com"; override suspend fun pass() = "x"; override suspend fun spoil(pass: String) {} }
    @Test fun readsWithTheAccountOfTheDevice() = kotlinx.coroutines.runBlocking { val asked = ArrayList<String>(); YouTube.device = Phone
        YouTube.apiWire = { q -> asked += q; Json.parseToJsonElement(when {
            q.startsWith("playlists") -> """{"items":[{"id":"PLa","snippet":{"title":"Soca","thumbnails":{"default":{"url":"https://x/1.jpg"}}},"contentDetails":{"itemCount":3}}]}"""
            q.startsWith("playlistItems") -> """{"nextPageToken":"N2","items":[{"contentDetails":{"videoId":"bbbbbbbbbbb"}},{"contentDetails":{"videoId":"gone"}},{"contentDetails":{"videoId":"aaaaaaaaaaa"}}]}"""
            else -> """{"items":[{"id":"aaaaaaaaaaa","snippet":{"title":"A","channelTitle":"Ch"},"contentDetails":{"duration":"PT1H2M3S"}},{"id":"bbbbbbbbbbb","snippet":{"title":"B","channelTitle":"Ch"},"contentDetails":{"duration":"PT4M"}}]}""" }) }
        val l = YouTube.playlists(); assertEquals(listOf("yt:LL", "yt:PLa"), l.map { it.id }); assertEquals("3 videos", l[1].subtitle)
        val c = YtMusic.collection(l[1]); assertEquals(listOf("B", "A"), c.tracks.map { it.title }); assertEquals(listOf(240, 3723), c.tracks.map { it.seconds }); assertEquals("yt:api:PLa|N2", c.next)
        YtMusic.collectionMore(c.next!!); assertTrue(asked.any { it.startsWith("playlistItems") && it.endsWith("pageToken=N2") }); YtMusic.collection(l[0]); assertTrue(asked.last().contains("myRating=like"))
        assertTrue(YouTube.refusal(403, """{"error":{"message":"m","errors":[{"reason":"accessNotConfigured"}]}}""").contains("YouTube Data API v3")); assertEquals(0, YouTube.length("P0D"))
    }
    @Test fun aComputerInTrinidadIsKnownByItsClock() { fun z(n: String) = java.util.TimeZone.getTimeZone(n)
        assertEquals("TT", countryBy("US", z("America/Port_of_Spain"))); assertEquals("TT", countryBy("US", z("America/La_Paz"))); assertEquals("US", countryBy("US", z("America/New_York"))); assertEquals("US", countryBy("US", z("America/Puerto_Rico"))); assertEquals("GB", countryBy("GB", z("America/Port_of_Spain"))) }
    @Test fun everyNameLeadsToItsChannel() = kotlinx.coroutines.runBlocking {
        val t = YouTube.read(sample("search.json")).entries.map { (it as Song).track }; t.take(8).forEach { println("who: ${it.title.take(30)} | ${it.artists}") }
        assertTrue(t.all { x -> x.artists.all { it.id!!.startsWith("yt:UC") } }); assertEquals(3, t.first { "JulianspromosTV" in it.artist }.artists.size); assertTrue(t.none { " more" in it.artist })
        assertTrue(YouTube.read(sample("next.json")).entries.all { (it as Song).track.artists.all { a -> a.id != null } })
        val ch = sample("channel.json"); val found = sample("chsearch.json"); val lists = sample("chpl.json"); YouTube.wire = { e, b -> if (e == "search") found else if (b["params"].str == "EglwbGF5bGlzdHPyBgQKAkIA") lists else ch }
        assertEquals("yt:UCCt4HAqv-ol7l1wM7DI7fqg", YouTube.channelNamed("D Ninja and 2 more")); val a = YtMusic.artist("yt:UCCt4HAqv-ol7l1wM7DI7fqg"); println("channel: ${a.card.title} ${a.listeners} ${a.top.size} ${a.shelves.map { it.title + it.entries.size }}")
        assertEquals("D Ninja", a.card.title); assertTrue(a.top.size > 20); assertTrue(a.top.all { it.artist == "D Ninja" }); assertEquals("65.9K subscribers", a.listeners)
        val c = YtMusic.collection(Card(Kind.Playlist, a.allSongs!!.browse, "x")); val (more, n) = YtMusic.collectionMore(c.next!!); assertEquals("D Ninja", more[0].artist); assertTrue(n!!.startsWith("yt:ch:2|"))
    }
    @Test fun signsLikeABrowser() {
        assertEquals("abc/def", YouTube.key("PREF=x; SAPISID=abc/def; SID=1")); assertNull(YouTube.key("PREF=x")); assertNull(YouTube.key(null))
        val want = java.security.MessageDigest.getInstance("SHA-1").digest("1700000000 abc/def https://www.youtube.com".toByteArray()).joinToString("") { "%02x".format(it) }
        assertEquals("SAPISIDHASH 1700000000_$want", YouTube.sign("abc/def", 1700000000))
    }
    @Test fun readsALongPlaylistToItsNextPage() = kotlinx.coroutines.runBlocking {
        val one = sample("long.json"); val two = sample("long2.json"); YouTube.wire = { _, b -> if ("continuation" in b) two else one }
        val c = YtMusic.collection(Card(Kind.Playlist, "yt:UUx", "x")); println("list: ${c.card.title} ${c.tracks.size} ${c.tracks[0]}")
        assertTrue(c.tracks.size > 80); assertTrue(c.next!!.startsWith("yt:")); val (more, _) = YtMusic.collectionMore(c.next!!); assertTrue(more.size > 80); assertNotEquals(more[0].id, c.tracks[0].id)
    }
    @Test fun readsPlaylists() = kotlinx.coroutines.runBlocking {
        val l = sample("chpl.json"); YouTube.wire = { _, _ -> l }; val p = YouTube.playlists(); p.take(4).forEach(::println)
        assertEquals("yt:LL", p[1].id); assertTrue(p.size > 10); assertTrue(p.drop(3).all { it.art != null && it.id.startsWith("yt:PL") && it.title.isNotBlank() })
    }
    @Test fun homeSurvivesOneMissingSubject() = kotlinx.coroutines.runBlocking {
        val l = sample("next.json"); val asked = java.util.Collections.synchronizedList(ArrayList<String>()); YouTube.wire = { _, b -> val q = (b["query"] as? kotlinx.serialization.json.JsonPrimitive)?.content.orEmpty(); asked += q; if (q == "music") throw java.io.IOException("no") else l }
        val f = YouTube.home(null, "Trinidad and Tobago", null); assertEquals(4, f.shelves.size); assertEquals("Trinidad and Tobago news", f.shelves[0].title); assertTrue("Trinidad and Tobago news" in asked)
    }
    /** An account without a channel still shows what it played, liked and saved. */
    @Test fun noChannelIsNeeded() = kotlinx.coroutines.runBlocking { val videos = sample("next.json"); val lists = sample("chpl.json")
        YouTube.account = Me; YouTube.wire = { _, b -> if (b["browseId"].str == "FEplaylist_aggregation") lists else videos }
        val all = YouTube.playlists(); assertEquals(listOf("yt:HISTORY", "yt:LL", "yt:WL"), all.take(3).map { it.id }); assertTrue(all.size > 3); assertTrue(YtMusic.collection(all[0]).tracks.isNotEmpty())
        YouTube.wire = { _, b -> if (b["browseId"].str == "FEplaylist_aggregation") throw HttpError(404, "https://x/") else videos }; assertEquals(3, YouTube.playlists().size); YouTube.account = null
        YouTube.device = Phone; var likes = """{"items":[{"id":"aaaaaaaaaaa"}]}"""; YouTube.apiWire = { q -> if (q.startsWith("playlists")) throw java.io.IOException(YouTube.NO_CHANNEL) else Json.parseToJsonElement(likes) }
        YouTube.tryDevice(); assertEquals(listOf("yt:LL"), YouTube.playlists().map { it.id }); likes = """{"items":[]}"""; assertEquals(YouTube.NO_CHANNEL, runCatching { YouTube.tryDevice() }.exceptionOrNull()?.message) }
    @Test fun signedInHomeStaysSorted() = kotlinx.coroutines.runBlocking {
        val l = sample("next.json"); val ids = java.util.Collections.synchronizedList(ArrayList<String>()); YouTube.account = Me; YouTube.wire = { _, b -> b["browseId"].str?.let { ids += it }; l }
        val f = YouTube.home(null, "Trinidad and Tobago", null); assertEquals(listOf("Recently played on YouTube", "Recommended for you", "Your liked videos", "Trinidad and Tobago news", "Music", "Podcasts", "Comedy", "Sports"), f.shelves.map { it.title }); assertTrue(f.shelves.none { it.flat }); assertEquals(setOf("FEhistory", "FEwhat_to_watch", "VLLL"), ids.toSet())
        assertEquals("For you", f.chips.first().title); val own = YouTube.home("For you", "", null); assertTrue(own.shelves.single().flat); assertEquals(4, ids.size)
        YouTube.account = null; assertEquals("News", YouTube.chips.first().title)
    }
}
