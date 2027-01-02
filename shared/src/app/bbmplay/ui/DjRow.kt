package app.bbmplay.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.*
import app.bbmplay.*
import app.bbmplay.audio.*
import app.bbmplay.data.*
import kotlinx.coroutines.*

/** Switches the automatic DJ. */
internal fun Bbm.dj(on: Boolean) { library.sound { it.copy(dj = on) }; if (on) { if (player.queue.value.current?.source == Source.YouTube) player.goOn(true) }; say(if (on) "Auto DJ is on" else "Auto DJ is off") }

/** Lets the DJ begin with these songs; similar ones follow by themselves. */
internal fun Bbm.djPlays(l: List<Track>, from: String) { if (l.isEmpty()) return say("No songs found for this. Try another one"); library.sound { it.copy(dj = true) }; player.play(l, 0, from, after = After.Station) }

internal fun Bbm.djKind(kind: String) { say("Auto DJ is choosing $kind songs"); scope.launch { val l = try { withContext(Dispatchers.Default) { YouTube.singles(kind) } } catch (e: CancellationException) { throw e } catch (e: Exception) { val own = (library.data.value.let { d -> d.downloads.values.map { it.track } + d.liked + d.recent } + this@djKind.own.orEmpty()).filter { !it.live }.distinctBy { it.id }; if (own.isEmpty()) say(plain(e) + ". See Settings, Network, Check YouTube") else { say("YouTube doesn't answer. Playing your own songs"); djPlays(own.shuffled(), "Auto DJ: My music") }; return@launch }; djPlays(l, "Auto DJ: $kind") } }

/** What the DJ can begin with. */
internal fun djMenu(app: Bbm): Menu { val d = app.library.data.value; val mine = (d.liked + d.recent + d.playlists.flatMap { it.tracks } + d.downloads.values.map { it.track }).filter { !it.live }.distinctBy { it.id }; val own = app.own.orEmpty(); val now = app.player.queue.value.current?.takeIf { !it.live }
    return Menu.Quick("Auto DJ", "Mixes the songs and keeps going", acts = listOfNotNull(
        if (d.sound.dj) QuickAct(Icons.Rounded.Close, "Turn off Auto DJ") { app.dj(false) } else if (now != null) QuickAct(Icons.Rounded.GraphicEq, "From the song playing now", now.title) { app.dj(true) } else null,
        if (mine.size < 2) null else QuickAct(Icons.Rounded.Favorite, "My music", "Liked, recent, playlists and downloads") { app.djPlays(Dj.pick(mine.shuffled(), emptyList()).ifEmpty { mine.shuffled() }.take(200), "Auto DJ: My music") },
        if (own.isEmpty()) null else QuickAct(Icons.Rounded.Folder, "Songs on this device", songCount(own.size)) { app.djPlays(own.shuffled(), "Auto DJ: This device") }) +
        YouTube.kinds.map { k -> QuickAct(Icons.Rounded.MusicNote, k) { app.djKind(k) } }) }

/** One touch and music plays: what one likes if there is enough of it, or else a style, and never the same start twice. */
internal fun Bbm.playNow() { val d = library.data.value; val mine = Dj.pick((d.liked + d.recent + d.playlists.flatMap { it.tracks } + d.downloads.values.map { it.track }).distinctBy { it.id }.shuffled(), emptyList())
    if (mine.size >= 8) djPlays(mine.take(60), "Your mix") else if (mine.isNotEmpty() && mine.first().source == Source.YouTube) { library.sound { it.copy(dj = true) }; player.playRadio(mine.first(), "Your mix") } else djKind(YouTube.kinds.take(4).random()) }

/** The quickest way to music: the button plays at once, the rest of the row offers a choice. */
@Composable internal fun DjRow() { val app = LocalApp.current; val p = paint; val menu = LocalMenu.current; val on = app.library.data.collectAsState().value.sound.dj; val sh = RoundedCornerShape(22.dp)
    Row(Modifier.fillMaxWidth().padding(horizontal = side()).clip(sh).background(p.panel.part(if (p.dark) 0.72f else 0.92f)).border(1.dp, p.line, sh).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).tap(RoundedCornerShape(16.dp), sink = 0.985f, label = "Play my mix") { app.playNow() }.padding(5.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).clip(androidx.compose.foundation.shape.CircleShape).background(p.accent), contentAlignment = Alignment.Center) { Ic(Icons.Rounded.PlayArrow, 30.dp, p.onAccent) }; Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) { T("Play my mix", Type.item.copy(fontSize = 17.sp)); T(if (on) "Auto DJ is mixing" else "One tap, music non-stop", Type.small, color = p.soft) } }
        Row(Modifier.height(44.dp).tap(androidx.compose.foundation.shape.CircleShape, label = "Auto DJ styles") { menu(djMenu(app)) }.clip(androidx.compose.foundation.shape.CircleShape).background(p.text.copy(0.08f)).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) { T("Styles", Type.item.copy(fontSize = 14.sp)) } } }

/** Tries everything a search and a song need, one by one, and shows what answers and how fast. */
internal fun Bbm.checkYouTube(menu: (Menu?) -> Unit) { say("Checking YouTube. This takes a few seconds"); scope.launch { val l = withContext(Dispatchers.Default) { YouTube.check() } + withContext(Dispatchers.Default) { val a = System.nanoTime(); "Getting a song ready" to (try { withTimeoutOrNull(30_000) { streams.of(Track("IcrbM1l_BoI", "Wake Me Up", listOf(Ref("Avicii")), seconds = 272), true) }?.let { "Works, ${it.codec}" } ?: "No answer in 30 seconds" } catch (e: CancellationException) { throw e } catch (e: Throwable) { "Failed: " + (e.message ?: e.javaClass.simpleName).take(90) } + " (${(System.nanoTime() - a) / 1_000_000} ms)") }
    menu(Menu.Quick("YouTube check", "Version ${platform.version}, ${platform.country}-${platform.language}, DNS ${library.data.value.settings.dns.label}", acts = l.map { (n, r) -> val bad = r.startsWith("Failed") || r.startsWith("No") || r.startsWith("0 "); QuickAct(if (bad) Icons.Rounded.Close else Icons.Rounded.Check, n, r, stays = true) { } })) } }
