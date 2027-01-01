package app.bbmplay
import androidx.compose.ui.*
import androidx.compose.ui.unit.Density
import app.bbmplay.data.*
import app.bbmplay.ui.*
import kotlinx.coroutines.*
import kotlinx.serialization.json.Json
import org.junit.Test
import java.io.File
class TubeShot { @OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class) @Test fun all() = runBlocking(Dispatchers.Main) {
    val dir = File(System.getenv("YT_DIR") ?: return@runBlocking)
    val j: (String) -> kotlinx.serialization.json.JsonElement = { Json.parseToJsonElement(File(dir, it).readText()) }
    val feed = j("next.json")
    val lists = j("chpl.json")
    val pl = j("long.json")
    YtMusic.region = "TT"; YouTube.wire = { _, b -> val id = b["browseId"].str; if (id == "FEplaylist_aggregation") lists else { if (id?.startsWith("VL") == true) pl else feed } }
    val ch = j("channel.json"); YouTube.wire = { _, b -> val id = b["browseId"].str; if (b["params"].str == "EglwbGF5bGlzdHPyBgQKAkIA") lists else if (id?.startsWith("UC") == true) ch else feed }
    for (kind in listOf(Form.Phone, Form.Tv, Form.Desk)) for (on in listOf(false, true)) { YouTube.account = object : YouTube.Account { override val signed = on; override fun cookies(): String? = null; override fun keep(fresh: List<String>) {} };
        for (page in listOf("player", "home", "channel", "radio").filter { kind != Form.Tv || it == "player" }) { if (on) continue
            forgetPages()
            val f = File("build/tube-${System.nanoTime()}"); val a = Bbm(object : Platform by Shots.Fake(kind, f) { override val country = "TT"; override val signsIn = kind == Form.Phone; override val films = listOf("VP9", "H264") }); a.library.settings { it.copy(welcomed = true) }
            when (page) { "player" -> { a.player.play(YouTube.read(j("search.json")).entries.map { (it as Song).track }, 0, "Search"); a.nav.open = true }; "channel" -> a.nav.go(Page.ArtistPage("yt:UCCt4HAqv-ol7l1wM7DI7fqg", "D Ninja")); "radio" -> a.nav.go(Page.RadioPage); "about" -> a.nav.go(Page.About); "settings" -> { a.nav.part = ""; a.nav.go(Page.SettingsPage) }; "licences" -> a.nav.go(Page.Licences); "mine" -> a.nav.go(Page.Mine); "music" -> { a.nav.part = "Music"; a.nav.go(Page.SettingsPage) }; "search" -> { a.nav.ask = "soca mix"; a.nav.spot = true }; "list" -> a.nav.go(Page.Opened(Card(Kind.Playlist, "yt:PLx", "x"))) }
            val sc = ImageComposeScene(if (kind == Form.Phone) 824 else if (kind == Form.Tv) 1920 else 2560, if (kind == Form.Phone) 2000 else if (kind == Form.Tv) 1080 else 1600, Density(2f), coroutineContext = Dispatchers.Main) { BbmApp(a, kind, still = true) }
            val t = System.nanoTime(); while (System.nanoTime() - t < 6e9) { sc.render(System.nanoTime() - t); delay(30) }
            File(dir, "shot-$page-$kind.png").writeBytes(sc.render(System.nanoTime() - t).encodeToData()!!.bytes); sc.close(); a.scope.cancel() } } } }
