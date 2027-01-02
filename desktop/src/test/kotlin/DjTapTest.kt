package app.bbmplay
import androidx.compose.ui.*
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.Density
import app.bbmplay.data.*
import app.bbmplay.ui.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
/** From the finger to the queue: a style of the Auto DJ, and a search, with YouTube's first address silent. */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class DjTapTest { @Test fun touched() = runBlocking(Dispatchers.Main) { if (System.getenv("LIVE") == null) return@runBlocking
    for (form in listOf(Form.Phone, Form.Tv)) { forgetPages(); YouTube.knockFirst(0); YouTube.silent = setOf("www."); YouTube.catalogue = { Results(null, emptyList()) }; YouTube.records = { Results(null, emptyList()) }
        val (w, h) = if (form == Form.Phone) 412 to 900 else 960 to 540; val a = Bbm(object : Platform by Shots.Fake(form, File("build/djtap-${System.nanoTime()}")) { override val country = "TT" }); a.library.settings { it.copy(welcomed = true) }
        val sc = ImageComposeScene(w * 2, h * 2, Density(2f), coroutineContext = Dispatchers.Main) { BbmApp(a, form, still = true) }; val t = System.nanoTime()
        suspend fun run(ms: Long, until: () -> Boolean = { false }) { val e = System.nanoTime() + ms * 1_000_000; while (System.nanoTime() < e && !until()) { sc.render(System.nanoTime() - t).close(); delay(25) } }
        fun walk(n: SemanticsNode): List<SemanticsNode> = listOf(n) + n.children.flatMap(::walk)
        fun nodes() = sc.semanticsOwners.flatMap { walk(it.unmergedRootSemanticsNode) }
        fun has(s: String) = nodes().lastOrNull { n -> n.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == s } && n.boundsInRoot.height > 0 }
        suspend fun touch(s: String) { val c = has(s)!!.boundsInRoot.center; sc.sendPointerEvent(PointerEventType.Press, c); run(60); sc.sendPointerEvent(PointerEventType.Release, c) }
        run(12_000) { has("Styles") != null }; touch("Styles"); run(1500); touch("Chutney"); val s = System.nanoTime(); run(20_000) { a.player.queue.value.tracks.isNotEmpty() }; val q = a.player.queue.value
        println("$form dj after ${(System.nanoTime() - s) / 1_000_000} ms: ${q.from} ${q.tracks.size} ${q.tracks.take(3).map { it.title }}"); assertTrue(q.tracks.size >= 3); assertTrue(a.library.data.value.sound.dj)
        YouTube.knockFirst(0); a.nav.ask = "avicii wake me up"; a.nav.spot = true; val z = System.nanoTime(); run(20_000) { has("Wake Me Up") != null || has("Avicii - Wake Me Up (Official Video)") != null || nodes().any { n -> n.config.getOrNull(SemanticsProperties.Text).orEmpty().any { "Wake Me Up" in it.text } } }; println("$form search after ${(System.nanoTime() - z) / 1_000_000} ms"); assertTrue(System.nanoTime() - z < 15_000_000_000); sc.close(); a.scope.cancel() }
    YouTube.silent = emptySet() } }
