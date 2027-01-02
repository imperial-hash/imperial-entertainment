package app.bbmplay.data

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.*
import java.io.IOException
import java.security.MessageDigest

/** Regular YouTube. Only the sound of a video is ever played. Without an account it is read like any visitor would; signed in, the home page and the playlists are the user's own. */
object YouTube {
    private const val HOST = "https://www.youtube.com"
    /** Asks YouTube for videos only: no channels, playlists or films. */
    private const val VIDEOS = "EgIQAQ=="
    /** Marks a playlist or a next page that belongs to regular YouTube and not to YouTube Music. */
    const val MINE = "yt:"

    /** Where the platform keeps the sign-in. The cookies stay in the system's own store for this app and are sent to www.youtube.com alone. */
    interface Account { val signed: Boolean; fun cookies(): String?; fun keep(fresh: List<String>) }
    @Volatile var account: Account? = null; set(v) { field = v; refresh() }
    private val _signed = MutableStateFlow(false); val signed: StateFlow<Boolean> get() = _signed
    fun refresh() { _signed.value = account?.signed == true; _linked.value = device?.name }
    /** An account of this device, shared by the system after the user picked it. It may read the YouTube lists through Google's own interface and nothing else. */
    interface Device { val name: String?; /** Google's pass for the next hour; asks nothing on the screen. */ suspend fun pass(): String; suspend fun spoil(pass: String) }
    @Volatile var device: Device? = null; set(v) { field = v; refresh() }
    private val _linked = MutableStateFlow<String?>(null); /** The address of that account. */ val linked: StateFlow<String?> get() = _linked
    /** Stands in for the network in tests. */
    @Volatile internal var wire: (suspend (String, JsonObject) -> JsonElement)? = null

    // ---- the line to YouTube
    private suspend fun ask(endpoint: String, own: Boolean = false, body: JsonObjectBuilder.() -> Unit): JsonElement {
        val b = buildJsonObject {
            putJsonObject("context") { putJsonObject("client") {
                put("clientName", "WEB"); put("clientVersion", "2.20261215.01.00"); put("hl", YtMusic.language); put("gl", YtMusic.region)
            } }
            body()
        }
        wire?.let { return it(endpoint, b) }
        val url = "$HOST/youtubei/v1/$endpoint?prettyPrint=false"; val head = mapOf("User-Agent" to Net.BROWSER, "Origin" to HOST, "Referer" to "$HOST/")
        return if (own) personal(url, head, b.toString()) else reach(endpoint, head, b.toString())
    }
    /** The same YouTube under three addresses. Some networks let one of them hang, and a line that died when the phone changed networks can swallow a question without a word. */
    private val doors = listOf(HOST, "https://youtubei.googleapis.com", "https://m.youtube.com")
    private val anew by lazy { Net.client.newBuilder().cache(null).connectionPool(okhttp3.ConnectionPool()).build() }
    /** The address that answered last is asked first. */
    @Volatile private var door = 0
    /** One address after the other, without giving up on those before: whoever answers first is heard. Nobody waits longer than [WAIT]. */
    private suspend fun reach(endpoint: String, head: Map<String, String>, body: String): JsonElement = coroutineScope {
        val told = kotlinx.coroutines.channels.Channel<Pair<Int, Result<JsonElement>>>(doors.size); val first = door; val order = doors.indices.map { (first + it) % doors.size }; val jobs = ArrayList<kotlinx.coroutines.Job>(); var left = order.size; var why: Throwable? = null
        fun go(n: Int) { jobs += launch(Dispatchers.Default) { val r = runCatching { knock(doors[order[n]], endpoint, head, body, if (n == 0) Net.client else anew) }; currentCoroutineContext().ensureActive(); told.send(order[n] to r) } }
        try { var n = 0; go(n++); val end = System.nanoTime() + WAIT * 1_000_000
            while (left > 0) { val rest = (end - System.nanoTime()) / 1_000_000; if (rest <= 0) break
                val a = kotlinx.coroutines.withTimeoutOrNull(if (n < order.size) minOf(rest, 2500) else rest) { told.receive() }
                if (a == null) { if (n < order.size) go(n++) else break } else { a.second.getOrNull()?.let { door = a.first; return@coroutineScope it }; left--; why = why ?: a.second.exceptionOrNull(); if (n < order.size) go(n++) } }
            throw why ?: IOException("YouTube doesn't answer on this connection") } finally { jobs.forEach { it.cancel() } } }
    private const val WAIT = 12_000L
    /** For tests: addresses that never answer. */
    @Volatile internal var silent = emptySet<String>()
    internal fun knockFirst(n: Int) { door = n }
    private suspend fun knock(host: String, endpoint: String, head: Map<String, String>, body: String, line: okhttp3.OkHttpClient): JsonElement { val url = "$host/youtubei/v1/$endpoint?prettyPrint=false"; if (silent.any { it in host }) delay(60_000)
        return json.parseToJsonElement(line.fetch(Net.request(url, head, body), 14) { r -> if (!r.isSuccessful) throw HttpError(r.code, url); r.body.string() }) }
    /** What works on this connection and what doesn't, in words one can send to somebody. */
    suspend fun check(): List<Pair<String, String>> = coroutineScope {
        suspend fun t(name: String, f: suspend () -> String): Pair<String, String> { val a = System.nanoTime(); val r = try { kotlinx.coroutines.withTimeoutOrNull(12_000) { f() } ?: "No answer in 12 seconds" } catch (e: CancellationException) { throw e } catch (e: Throwable) { "Failed: " + (e.message ?: e.javaClass.simpleName).take(90) }; return name to "$r (${(System.nanoTime() - a) / 1_000_000} ms)" }
        val body = buildJsonObject { putJsonObject("context") { putJsonObject("client") { put("clientName", "WEB"); put("clientVersion", "2.20261215.01.00"); put("hl", YtMusic.language); put("gl", YtMusic.region) } }; put("query", "soca 2026"); put("params", VIDEOS) }.toString(); val head = mapOf("User-Agent" to Net.BROWSER, "Origin" to HOST, "Referer" to "$HOST/")
        (doors.mapIndexed { i, d -> async { t("YouTube search ${i + 1}") { read(knock(d, "search", head, body, anew)).entries.size.toString() + " results" } } } + async { t("Suggestions") { words("soca").size.toString() + " words" } } + async { t("YouTube Music") { YtMusic.search("soca", SearchKind.Songs).entries.size.toString() + " results" } } + async { t("Search in the app") { find("avicii wake me up").entries.firstOrNull()?.let { (it as? Song)?.track?.title } ?: "Nothing found" } }).awaitAll() }
    // A redirect must never carry the cookies to another address.
    private val direct by lazy { Net.client.newBuilder().cache(null).followRedirects(false).followSslRedirects(false).build() }
    private suspend fun personal(url: String, head: Map<String, String>, body: String): JsonElement {
        val a = account ?: throw IOException(AGAIN); val cookies = withContext(Dispatchers.IO) { a.cookies() }; val key = key(cookies) ?: throw IOException(AGAIN)
        val text = runInterruptible(Dispatchers.IO) {
            val q = Net.request(url, head + mapOf("Cookie" to cookies!!, "Authorization" to sign(key, System.currentTimeMillis() / 1000), "X-Origin" to HOST, "X-Goog-AuthUser" to "0"), body)
            direct.newCall(q).execute().use { r ->
                if (r.code == 401) throw IOException(AGAIN)
                if (!r.isSuccessful) throw HttpError(r.code, url)
                r.headers("Set-Cookie").takeIf { it.isNotEmpty() }?.let(a::keep)
                r.body.string()
            }
        }
        return withContext(Dispatchers.Default) { json.parseToJsonElement(text) }
    }
    private const val AGAIN = "Your YouTube sign-in has ended. Sign in again in Settings, Music"
    internal fun key(cookies: String?): String? = cookies?.split(';')?.map { it.trim() }?.let { l -> listOf("SAPISID=", "__Secure-3PAPISID=").firstNotNullOfOrNull { n -> l.firstOrNull { it.startsWith(n) }?.substringAfter('=')?.takeIf { it.isNotEmpty() } } }
    internal fun sign(key: String, at: Long): String = "SAPISIDHASH ${at}_" + MessageDigest.getInstance("SHA-1").digest("$at $key $HOST".toByteArray()).joinToString("") { "%02x".format(it) }

    // ---- Google's own interface, with the account of this device
    @Volatile internal var apiWire: ((String) -> JsonElement)? = null
    private suspend fun api(path: String): JsonElement {
        apiWire?.let { return it(path) }
        val d = device ?: throw IOException("Choose your account in Settings, Music")
        repeat(2) { turn ->
            val pass = d.pass()
            val (code, text) = runInterruptible(Dispatchers.IO) { direct.newCall(Net.request("https://www.googleapis.com/youtube/v3/$path", mapOf("Authorization" to "Bearer $pass"))).execute().use { it.code to it.body.string() } }
            if (code in 200..299) return withContext(Dispatchers.Default) { json.parseToJsonElement(text) }
            // An old pass is thrown away once, and a new one asked for.
            if (code == 401 && turn == 0) d.spoil(pass) else throw IOException(refusal(code, text))
        }
        throw IOException("Google didn't accept the account")
    }
    internal fun refusal(code: Int, text: String): String { val e = runCatching { json.parseToJsonElement(text)["error"] }.getOrNull(); val why = e["errors"].list.firstOrNull()["reason"].str ?: e["status"].str
        return when (why) {
            "accessNotConfigured", "SERVICE_DISABLED" -> "YouTube Data API v3 is switched off in the Google Cloud project. Enable it there and try again in a few minutes"
            "quotaExceeded", "dailyLimitExceeded" -> "Google's daily limit for this app is used up. It begins again tomorrow"
            "insufficientPermissions", "ACCESS_TOKEN_SCOPE_INSUFFICIENT" -> "The app wasn't allowed to see YouTube. Choose the account again and allow it"
            "channelNotFound" -> NO_CHANNEL
            else -> "Google answered: ${e["message"].str ?: "error"} ($code)" } }
    /** Fails with the reason when the account of the device cannot be read. */
    suspend fun tryDevice() { try { api("playlists?part=id&mine=true&maxResults=1") } catch (e: IOException) { if (e.message != NO_CHANNEL) throw e
        // Without a channel there are no lists, but there can be liked videos.
        if (try { api("videos?part=id&myRating=like&maxResults=1")["items"].list.isEmpty() } catch (x: CancellationException) { throw x } catch (_: Exception) { true }) throw e } }
    const val NO_CHANNEL = "Google's quick sign-in can't read this account. Use the full sign-in instead: it shows what you played recently, your liked videos and your saved playlists, with or without a channel."
    private suspend fun apiPlaylists(): List<Card> { val found = arrayListOf(Card(Kind.Playlist, "${MINE}LL", "Liked videos", "YouTube")); var page = ""
        repeat(10) { val d = try { api("playlists?part=snippet,contentDetails&mine=true&maxResults=50$page") } catch (e: IOException) { if (e.message == NO_CHANNEL) return found; throw e }
            found += d["items"].list.mapNotNull { p -> val s = p["snippet"]; val n = p.at("contentDetails", "itemCount").long; Card(Kind.Playlist, MINE + (p["id"].str ?: return@mapNotNull null), s["title"].str ?: return@mapNotNull null, if (n == 1L) "1 video" else if (n != null) "$n videos" else "YouTube", picture(s)) }
            page = "&pageToken=" + (d["nextPageToken"].str ?: return found) }
        return found }
    private fun picture(s: JsonElement?) = listOf("high", "medium", "default").firstNotNullOfOrNull { s.at("thumbnails", it, "url").str }
    private suspend fun apiTracks(list: String, page: String?): Pair<List<Track>, String?> { val more = page?.let { "&pageToken=" + Net.enc(it) }.orEmpty()
        val (videos, next) = if (list == "LL") api("videos?part=snippet,contentDetails&myRating=like&maxResults=50$more").let { it["items"].list to it["nextPageToken"].str }
            else { val d = api("playlistItems?part=contentDetails&playlistId=${Net.enc(list)}&maxResults=50$more"); val ids = d["items"].list.mapNotNull { it.at("contentDetails", "videoId").str }
                // The list knows no lengths, so the videos are asked for in one go; they come back in an order of their own.
                val by = if (ids.isEmpty()) emptyMap() else api("videos?part=snippet,contentDetails&id=${ids.distinct().joinToString(",")}&maxResults=50")["items"].list.associateBy { it["id"].str }; ids.mapNotNull { by[it] } to d["nextPageToken"].str }
        return videos.mapNotNull { v -> val t = length(v.at("contentDetails", "duration").str); if (t <= 0) null else Track(v["id"].str ?: return@mapNotNull null, v.at("snippet", "title").str ?: return@mapNotNull null, listOf(Ref(v.at("snippet", "channelTitle").str ?: "YouTube", v.at("snippet", "channelId").str?.let { MINE + it })), art = "https://i.ytimg.com/vi/${v["id"].str}/hqdefault.jpg", seconds = t, video = true) } to next?.let { "${API}$list|$it" } }
    private const val API = "yt:api:"
    internal fun length(iso: String?): Int = Regex("P(?:(\\d+)D)?T?(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+)S)?").matchEntire(iso.orEmpty())?.groupValues?.drop(1)?.map { it.toIntOrNull() ?: 0 }?.let { (d, h, m, s) -> ((d * 24 + h) * 60 + m) * 60 + s } ?: 0
    /** Only the account of the device is there, not the full sign-in. */
    private val byDevice get() = !_signed.value && _linked.value != null

    // ---- search
    suspend fun search(text: String): Results = read(ask("search") { put("query", text); put("params", VIDEOS) })
    suspend fun searchMore(token: String): Results = read(ask("search") { put("continuation", token) })

    // ---- home
    private val topics = listOf("News", "Music", "Podcasts", "Comedy", "Sports", "Documentaries", "Gaming", "Cooking")
    private const val OWN = "For you"
    /** What is heard most at home comes first. */
    @Volatile private var carnival = false
    private val tunes get() = if (carnival) listOf("Soca", "Chutney", "Dancehall", "Calypso", "Reggae", "Steelpan", "Hip-hop", "R&B", "Afrobeats", "Bollywood", "Gospel", "Pop") else listOf("Pop", "Hip-hop", "R&B", "Dancehall", "Afrobeats", "Reggae", "Soca", "Rock", "Electronic", "Latin", "Gospel", "Country")
    val kinds get() = tunes
    private val tuneChips get() = tunes.map { Mood(it, 0L, MINE, it) }
    private val beside = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.Default)
    /** When YouTube Music last kept us waiting or failed: for a while it is asked along, but nobody waits for it. */
    @Volatile private var mute = 0L
    /** A question to YouTube Music on the side. Left behind, it holds nothing up. */
    private fun aside(ask: suspend () -> Results) = beside.async { runCatching { ask() }.getOrNull()?.takeIf { it.entries.isNotEmpty() || it.top != null } }
    /** What came back by now, or within a moment; regular YouTube has answered already. */
    private suspend fun kotlinx.coroutines.Deferred<Results?>.soon(wait: Long = if (System.currentTimeMillis() - mute < 600_000) 0 else 500): Results? { if (isCompleted) return await()
        val r = if (wait > 0) kotlinx.coroutines.withTimeoutOrNull(wait) { await() } else null; if (!isCompleted) { mute = System.currentTimeMillis(); cancel() } else if (r != null) mute = 0; return r }
    /** What YouTube Music says to a search. It isn't offered in every country, Trinidad among them, and may have nothing to say there. */
    internal var catalogue: suspend (String) -> Results = { YtMusic.search(it, SearchKind.Videos) }
    /** Only music, from regular YouTube, which answers everywhere. What YouTube Music knows too is music for certain, the rest is told by its name. Each of the two is enough alone. */
    suspend fun music(text: String): Results = coroutineScope {
        val known = aside { catalogue(text) }
        val r = try { search(text) } catch (e: CancellationException) { throw e } catch (e: Exception) { return@coroutineScope known.soon(2_500)?.takeIf { it.entries.isNotEmpty() }?.let { k -> k.copy(next = k.next?.let { "m:$it" }) } ?: throw e }
        val k = known.soon(); val sure = k?.entries.orEmpty().filterIsInstance<Song>(); val ids = sure.mapTo(HashSet()) { it.track.id }
        val own = r.entries.filter { it is Song && (it.track.id in ids || musical(it.track)) }; val all = (own + sure).distinctBy { it.key }
        Results(null, all.ifEmpty { r.entries }, r.next?.let { "r:$it" } ?: k?.next?.let { "m:$it" }) }
    /** The official recordings, where YouTube Music has anything to say. */
    internal var records: suspend (String) -> Results = { YtMusic.search(it, SearchKind.Songs) }
    /** A search by words: the song that was meant comes first. */
    suspend fun find(text: String): Results = coroutineScope { val own = aside { records(text) }
        val r = try { music(text) } catch (e: CancellationException) { throw e } catch (e: Exception) { own.soon(1_500)?.takeIf { it.entries.isNotEmpty() || it.top != null }?.copy(next = null) ?: throw e }
        val first = own.soon()?.let { listOfNotNull(it.top as? Song) + it.entries.filterIsInstance<Song>() }.orEmpty().take(8)
        r.copy(top = null, entries = Asked.order((first.take(2) + r.entries + first.drop(2)).distinctBy { it.key }, text)) }
    private suspend fun words(text: String) = Net.json("https://suggestqueries.google.com/complete/search?client=firefox&ds=yt&ie=utf-8&oe=utf-8&q=${Net.enc(text)}", tries = 1, seconds = 5).list.getOrNull(1).list.mapNotNull { it.str }
    /** Words to go on with. YouTube's own answer comes where YouTube Music has none. */
    suspend fun suggest(text: String): Suggestions { val m = beside.async { runCatching { YtMusic.suggest(text) }.getOrNull()?.takeIf { it.words.isNotEmpty() || it.hits.isNotEmpty() } }
        val own = beside.async { runCatching { words(text) }.getOrDefault(emptyList()) }
        try { return kotlinx.coroutines.withTimeoutOrNull(500) { m.await() } ?: own.await().let { w -> if (w.isEmpty()) m.await() else Suggestions(w, emptyList()) } ?: Suggestions(emptyList(), emptyList()) } finally { m.cancel(); own.cancel() } }
    /** Single songs of a kind, for the DJ: no long mixes. The first answer with enough songs is taken, for the music should begin at once. */
    suspend fun singles(kind: String): List<Track> = coroutineScope { val told = kotlinx.coroutines.channels.Channel<Result<List<Track>>>(3)
        val jobs = listOf<suspend () -> Results>({ search("$kind official video") }, { search("$kind songs") }, { records("$kind hits") }).map { ask -> launch(Dispatchers.Default) { val r = runCatching { ask().entries.filterIsInstance<Song>().map { it.track } }; currentCoroutineContext().ensureActive(); told.send(r) } }
        val l = ArrayList<Track>(); var why: Throwable? = null
        try { kotlinx.coroutines.withTimeoutOrNull(18_000) { for (k in jobs) { val r = told.receive(); r.getOrNull()?.let { l += it }; why = why ?: r.exceptionOrNull(); if (Dj.pick(l, emptyList()).size >= 8) break } } } finally { jobs.forEach { it.cancel() } }
        val best = Dj.pick(l.distinctBy { it.id }.shuffled(), emptyList()); if (best.isEmpty() && l.isEmpty()) throw why ?: IOException("YouTube doesn't answer on this connection")
        // Rather a cover or a longer one than silence.
        best.ifEmpty { l.filter { !it.live && it.seconds in 60..900 }.ifEmpty { l } } }
    suspend fun musicMore(token: String): Results { val at = token.drop(2)
        if (token.startsWith("m:")) return YtMusic.searchMore(at).let { it.copy(next = it.next?.let { n -> "m:$n" }) }
        val r = searchMore(at); return Results(null, r.entries.filter { it is Song && musical(it.track) }.ifEmpty { r.entries }, r.next?.let { "r:$it" }) }
    private val musical = Regex("\\b(official|lyrics?|audio|music|song|remix|mix|riddim|ft|feat|soca|chutney|dancehall|reggae|calypso|album|live at|cover|karaoke|visuali[sz]er|instrumental|playlist|dj)\\b", RegexOption.IGNORE_CASE)
    /** The account's history doesn't say what is music, so it is told from the names. */
    internal fun musical(t: Track) = t.artists.any { it.name.endsWith(" - Topic") || it.name.contains("vevo", true) || musical.containsMatchIn(it.name) } || musical.containsMatchIn(t.title) || t.seconds in 90..480 && Regex("\\S \\p{Pd} \\S").containsMatchIn(t.title)
    val chips: List<Mood> get() = ((if (_signed.value) listOf(OWN) else emptyList()) + topics).map { Mood(it, 0L, MINE, it) }
    /** What the account played last, on any of its devices. */
    private const val HISTORY = "yt:HISTORY"
    private suspend fun history() = ask("browse", true) { put("browseId", "FEhistory") }
    private suspend fun liked(): List<Entry> = collection(Card(Kind.Playlist, "${MINE}LL", "Liked videos")).tracks.map { Song(it) }
    private suspend fun recommended() = read(ask("browse", true) { put("browseId", "FEwhat_to_watch") })
    private fun query(topic: String, place: String) = if (topic == "News" && place.isNotEmpty()) "$place news" else topic.lowercase()

    /** [topic] is one of the [chips]. The page is sorted into rows by subject; signed in, it begins with the account's own recommendations, whose whole list stands behind its own chip. */
    suspend fun home(topic: String?, place: String, seed: Track?, music: Boolean = false): Feed { carnival = place.startsWith("Trinidad")
        if (music && topic != null) { val r = music("$topic music"); return Feed(listOf(Shelf(topic, r.entries, flat = true)), r.next, tuneChips) }
        if (topic == OWN && _signed.value) { val r = recommended(); return Feed(listOf(Shelf("Recommended", r.entries, strap = "FROM YOUR YOUTUBE ACCOUNT", flat = true)), r.next?.let { "b:$it" }, chips) }
        if (topic != null) { val r = search(query(topic, place)); return Feed(listOf(Shelf(topic, r.entries, flat = true)), r.next?.let { "s:$it" }, chips) }
        var why: Exception? = null
        suspend fun part(title: String, read: suspend () -> List<Entry>): Shelf? = try { Shelf(title, read().take(20)).takeIf { it.entries.isNotEmpty() } } catch (e: CancellationException) { throw e } catch (e: Exception) { why = e; null }
        val shelves = coroutineScope {
            ((if (_signed.value) listOf(async { part("Recently played on YouTube") { read(history()).entries.let { l -> if (music) l.filter { it is Song && musical(it.track) } else l } } }, if (music) null else async { part("Recommended for you") { recommended().entries } }).filterNotNull() else emptyList()) + (if (_signed.value || byDevice) listOf(async { part("Your liked videos") { liked() } }) else emptyList()) + listOfNotNull(seed?.let { s -> async { part("Because you played ${s.title}") { related(s.id).tracks.map { Song(it) } } } }) +
                (if (music) tunes.take(6).map { t -> async { part(t) { music("$t music").entries.filterIsInstance<Song>() } } } else topics.take(5).map { t -> async { part(if (t == "News" && place.isNotEmpty()) "$place news" else t) { search(query(t, place)).entries } } })).awaitAll().filterNotNull()
        }
        if (shelves.isEmpty()) throw why ?: IOException("YouTube sent nothing")
        return Feed(shelves, null, if (music) tuneChips else chips)
    }
    suspend fun homeMore(token: String): Feed {
        if (token.startsWith("m:") || token.startsWith("r:")) { val r = musicMore(token); return Feed(listOf(Shelf("", r.entries, flat = true)).filter { r.entries.isNotEmpty() }, r.next) }
        val r = if (token.startsWith("s:")) searchMore(token.drop(2)) else read(ask("browse", true) { put("continuation", token.drop(2)) })
        return Feed(listOf(Shelf("", r.entries, flat = true)).filter { r.entries.isNotEmpty() }, r.next?.let { token.take(2) + it })
    }
    /** What YouTube would play next. */
    suspend fun related(id: String): YtMusic.Station = YtMusic.Station(read(ask("next") { put("videoId", id) }).entries.map { (it as Song).track }.filter { it.id != id }, null, null)

    // ---- the user's playlists
    suspend fun playlists(): List<Card> = if (byDevice) apiPlaylists() else try { webPlaylists() } catch (e: CancellationException) { throw e } catch (e: IOException) { if (e.message == AGAIN && _linked.value != null) apiPlaylists() else throw e }
    private suspend fun webPlaylists(): List<Card> {
        val fixed = listOf(Card(Kind.Playlist, HISTORY, "Recently played", "YouTube"), Card(Kind.Playlist, "${MINE}LL", "Liked videos", "YouTube"), Card(Kind.Playlist, "${MINE}WL", "Watch later", "YouTube"))
        // An account without a channel may have no page of playlists; what it played and liked is there all the same.
        val found = ArrayList<Card>(); try { var d = ask("browse", true) { put("browseId", "FEplaylist_aggregation") }; var pages = 0
        while (true) { found += d.all("lockupViewModel").mapNotNull(::list); val n = next(d)?.takeIf { ++pages < 10 } ?: break; d = ask("browse", true) { put("continuation", n) } } } catch (e: HttpError) { if (e.code == 401) throw e }
        return (fixed + found).distinctBy { it.id }
    }
    private fun list(v: JsonElement): Card? {
        val id = v["contentId"].str ?: return null
        if (v["contentType"].str == "LOCKUP_CONTENT_TYPE_VIDEO" || !id.startsWith("PL") && !id.startsWith("OLAK")) return null
        val count = v["contentImage"].all("thumbnailBadgeViewModel").firstNotNullOfOrNull { b -> b["text"].str?.takeIf { it.any(Char::isDigit) } }
        return Card(Kind.Playlist, MINE + id, v.at("metadata", "lockupMetadataViewModel", "title").text ?: return null, count ?: "YouTube", v["contentImage"].first("sources").list.lastOrNull()["url"].str)
    }
    // ---- channels
    private const val CHANNEL = "yt:ch:"
    private fun owned(r: Results, by: Ref) = r.entries.map { (it as Song).track.copy(artists = listOf(by)) }
    /** A channel: its newest videos, its playlists and what it says of itself. */
    suspend fun channel(address: String): Artist { val id = address.removePrefix(MINE)
        val (d, lists) = coroutineScope { val l = async { try { ask("browse") { put("browseId", id); put("params", "EglwbGF5bGlzdHPyBgQKAkIA") }.all("lockupViewModel").mapNotNull(::list) } catch (e: CancellationException) { throw e } catch (_: Exception) { emptyList() } }
            ask("browse") { put("browseId", id); put("params", "EgZ2aWRlb3PyBgQKAjoA") } to l.await() }
        val about = d.first("channelMetadataRenderer"); val head = d.first("pageHeaderRenderer"); val name = (about["title"].str ?: head["pageTitle"].str)?.trim(); val r = read(d)
        // A channel that YouTube made for an artist itself has no videos of its own; its songs are on YouTube Music.
        if (r.entries.isEmpty() && lists.isEmpty()) return try { YtMusic.artist(id).also { if (it.top.isEmpty() && it.shelves.isEmpty()) throw IOException() } } catch (e: CancellationException) { throw e } catch (_: Exception) { throw IOException("This channel has no videos to listen to") }
        val by = Ref(name ?: "YouTube", MINE + id); val fans = head.all("metadataParts").flatMap { it.list }.firstNotNullOfOrNull { x -> x["text"].text?.takeIf { it.contains("subscriber") } }
        return Artist(Card(Kind.Artist, MINE + id, by.name, "", about.at("avatar", "thumbnails").list.lastOrNull()["url"].str), fans, about["description"].str?.trim(), owned(r, by), More(MINE + id).takeIf { r.next != null }, listOfNotNull(Shelf("Playlists", lists.distinctBy { it.id }.map { Tile(it) }).takeIf { lists.isNotEmpty() })) }
    private suspend fun videos(card: Card): Collection { val id = card.id.removePrefix(MINE); val d = ask("browse") { put("browseId", id); put("params", "EgZ2aWRlb3PyBgQKAjoA") }; val name = d.first("channelMetadataRenderer")["title"].str?.trim() ?: card.title; val r = read(d)
        return Collection(card, owned(r, Ref(name, MINE + id)), next = r.next?.let { "${CHANNEL}1|$id|$it|$name" }) }
    /** A large channel has thousands of videos; the newest few hundred are enough. */
    private suspend fun videosMore(token: String): Pair<List<Track>, String?> { val (page, id, at, name) = token.removePrefix(CHANNEL).split('|', limit = 4); val r = read(ask("browse") { put("continuation", at) }); val n = page.toInt()
        return owned(r, Ref(name, MINE + id)) to r.next?.takeIf { n < 12 }?.let { "$CHANNEL${n + 1}|$id|$it|$name" } }
    /** The address of the channel with this name. Older songs in the library kept only the name, a video by several as "A and 2 more". */
    suspend fun channelNamed(name: String): String? { val names = listOf(name, name.replace(Regex(" and \\d+ more$"), ""), name.substringBefore(" and ")).map { it.trim() }.filter { it.isNotEmpty() && it != "YouTube" }.distinct()
        for (n in names) { val d = ask("search") { put("query", n); put("params", "EgIQAg==") }; d.all("channelRenderer").firstOrNull { it["title"].text?.trim().equals(n, true) }?.get("channelId").str?.let { return MINE + it } }
        return null }

    suspend fun collection(card: Card): Collection {
        if (card.id.startsWith(MINE + "UC")) return videos(card)
        if (card.id == HISTORY) { val r = read(history()); return Collection(card, r.entries.map { (it as Song).track }, next = r.next?.let { MINE + it }) }
        if (byDevice) { val (t, n) = apiTracks(card.id.removePrefix(MINE), null); return Collection(card.copy(art = card.art ?: t.firstOrNull()?.art), t, next = n) }
        val d = ask("browse", _signed.value) { put("browseId", "VL" + card.id.removePrefix(MINE)) }
        val r = read(d); val tracks = r.entries.map { (it as Song).track }
        if (tracks.isEmpty()) d.all("alertRenderer").firstNotNullOfOrNull { it["text"].text }?.let { throw IOException(it) }
        return Collection(card.copy(title = d.first("pageHeaderRenderer")["pageTitle"].str ?: card.title, art = card.art ?: tracks.firstOrNull()?.art), tracks, next = r.next?.let { MINE + it })
    }
    suspend fun collectionMore(token: String): Pair<List<Track>, String?> = if (token.startsWith(CHANNEL)) videosMore(token) else if (token.startsWith(API)) token.removePrefix(API).let { apiTracks(it.substringBefore('|'), it.substringAfter('|')) } else read(ask("browse", _signed.value) { put("continuation", token.removePrefix(MINE)) }).let { r -> r.entries.map { (it as Song).track } to r.next?.let { MINE + it } }

    // ---- reading
    /** Shorts and live broadcasts are left out: neither has a length that stands beside the title. */
    internal fun read(d: JsonElement): Results {
        val videos = d.all("videoRenderer").mapNotNull(::video) + d.all("playlistVideoRenderer").mapNotNull(::video) + d.all("lockupViewModel").mapNotNull(::lockup)
        return Results(null, videos.distinctBy { it.id }.map { Song(it) }, next(d))
    }
    private fun next(d: JsonElement): String? = (d.all("continuationItemRenderer") + d.all("continuationItemViewModel")).firstNotNullOfOrNull { it.first("token").str }
    private fun video(v: JsonElement): Track? {
        val id = v["videoId"].str ?: return null
        val length = v["lengthText"].text ?: return null
        val owner = listOf("ownerText", "longBylineText", "shortBylineText").firstNotNullOfOrNull { k -> v[k]?.takeIf { it.text != null } }
        return track(id, v["title"].text, people(owner, owner.text), length)
    }
    /** The newer shape of the same thing. */
    private fun lockup(v: JsonElement): Track? {
        if (v["contentType"].str != "LOCKUP_CONTENT_TYPE_VIDEO") return null
        val id = v["contentId"].str ?: return null
        val length = v["contentImage"].all("thumbnailBadgeViewModel").firstNotNullOfOrNull { b -> b["text"].str?.takeIf { it.matches(TIME) } } ?: return null
        val about = v.at("metadata", "lockupMetadataViewModel")
        // On a channel's own page the first line counts the views; there the name comes with the page.
        val line = about.first("metadataRows").list.firstOrNull()?.get("metadataParts").list; val who = people(buildJsonArray { about["image"]?.let(::add); line.firstOrNull()?.let(::add) }, line.firstOrNull()?.get("text").text)
        return track(id, about["title"].text, who, length)
    }
    /** Whose video it is, each with the address of the channel. A video by several says "A and 2 more" and keeps the names in a window of its own. */
    private fun people(where: JsonElement?, name: String?): List<Ref> {
        val each = where.all("listItemViewModel").mapNotNull { x -> val id = channelIn(x) ?: return@mapNotNull null; x["title"].text?.trim()?.ifEmpty { null }?.let { Ref(it, MINE + id) } }.distinctBy { it.id }
        return each.ifEmpty { listOf(Ref(name?.trim()?.ifEmpty { null } ?: "YouTube", channelIn(where)?.let { MINE + it })) }
    }
    private fun channelIn(x: JsonElement?) = x.all("browseEndpoint").firstNotNullOfOrNull { it["browseId"].str?.takeIf { id -> id.startsWith("UC") } }
    private fun track(id: String, title: String?, by: List<Ref>, length: String) = title?.takeIf { it.isNotBlank() }?.let {
        Track(id, it, by, art = "https://i.ytimg.com/vi/$id/hqdefault.jpg", seconds = YtMusic.seconds(length), video = true)
    }
    private val TIME = Regex("""(\d+:)?\d{1,2}:\d{2}""")
}
