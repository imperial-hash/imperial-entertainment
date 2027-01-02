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

internal fun Bbm.djKind(kind: String) { say("Auto DJ is choosing $kind songs"); scope.launch { val l = try { withContext(Dispatchers.Default) { YouTube.singles(kind) } } catch (e: CancellationException) { throw e } catch (e: Exception) { say(plain(e)); return@launch }; djPlays(l, "Auto DJ: $kind") } }

/** What the DJ can begin with. */
internal fun djMenu(app: Bbm): Menu { val d = app.library.data.value; val mine = (d.liked + d.recent + d.playlists.flatMap { it.tracks } + d.downloads.values.map { it.track }).filter { !it.live }.distinctBy { it.id }; val own = app.own.orEmpty(); val now = app.player.queue.value.current?.takeIf { !it.live }
    return Menu.Quick("Auto DJ", "Mixes the songs and keeps going", acts = listOfNotNull(
        if (d.sound.dj) QuickAct(Icons.Rounded.Close, "Turn off Auto DJ") { app.dj(false) } else if (now != null) QuickAct(Icons.Rounded.GraphicEq, "From the song playing now", now.title) { app.dj(true) } else null,
        if (mine.size < 2) null else QuickAct(Icons.Rounded.Favorite, "My music", "Liked, recent, playlists and downloads") { app.djPlays(Dj.pick(mine.shuffled(), emptyList()).ifEmpty { mine.shuffled() }.take(200), "Auto DJ: My music") },
        if (own.isEmpty()) null else QuickAct(Icons.Rounded.Folder, "Songs on this device", songCount(own.size)) { app.djPlays(own.shuffled(), "Auto DJ: This device") }) +
        YouTube.kinds.map { k -> QuickAct(Icons.Rounded.MusicNote, k) { app.djKind(k) } }) }

@Composable internal fun DjRow() { val app = LocalApp.current; val p = paint; val menu = LocalMenu.current; val on = app.library.data.collectAsState().value.sound.dj; val sh = RoundedCornerShape(22.dp)
    Row(Modifier.fillMaxWidth().padding(horizontal = side()).tap(sh, sink = 0.985f, label = "Auto DJ") { menu(djMenu(app)) }.clip(sh).background(p.panel.part(if (p.dark) 0.72f else 0.92f)).border(1.dp, p.line, sh).padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
        Lens(Icons.Rounded.GraphicEq, 40.dp); Spacer(Modifier.width(14.dp)); Column(Modifier.weight(1f)) { T("Auto DJ", Type.item); T(if (on) "On: mixing your songs on the beat" else "Pick a style and it mixes song after song", Type.small, color = p.soft) }; Ic(Icons.AutoMirrored.Rounded.KeyboardArrowRight, 22.dp, p.faint) } }
