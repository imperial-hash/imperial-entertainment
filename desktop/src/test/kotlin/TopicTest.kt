package app.bbmplay
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.Density
import app.bbmplay.data.*
import app.bbmplay.ui.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
/** Touching a category on Home shows its songs. */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class TopicTest { @Test fun touched() = runBlocking(Dispatchers.Main) { if (System.getenv("LIVE") == null) return@runBlocking
    val out = File(System.getenv("YT_DIR"))
    // As in a country where YouTube Music isn't offered: an empty answer, or none at all.
    for ((form, w, h) in listOf(Triple(Form.Phone, 412, 900), Triple(Form.Tv, 960, 540))) for (on in listOf(false, true)) { forgetPages(); YouTube.catalogue = { if (on) throw java.io.IOException("refused") else Results(null, emptyList()) }; YouTube.account = object : YouTube.Account { override val signed = on; override fun cookies(): String? = null; override fun keep(fresh: List<String>) {} }; YouTube.refresh()
        val a = Bbm(object : Platform by Shots.Fake(form, File("build/topic-${System.nanoTime()}")) { override val country = "TT"; override val signsIn = true }); a.library.settings { it.copy(welcomed = true) }
        val sc = ImageComposeScene(w * 2, h * 2, Density(2f), coroutineContext = Dispatchers.Main) { BbmApp(a, form, still = true) }; val t = System.nanoTime()
        suspend fun run(ms: Long) { val e = System.nanoTime() + ms * 1_000_000; while (System.nanoTime() < e) { sc.render(System.nanoTime() - t).close(); delay(25) } }
        fun walk(n: SemanticsNode): List<SemanticsNode> = listOf(n) + n.children.flatMap(::walk)
        fun nodes() = sc.semanticsOwners.flatMap { walk(it.unmergedRootSemanticsNode) }
        fun words() = nodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty().map { x -> x.text } }
        run(9000); println("$form $on before: ${words().take(40)}")
        val chip = nodes().first { n -> n.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == "Dancehall" } }.boundsInRoot.center
        sc.sendPointerEvent(PointerEventType.Press, chip); run(60); sc.sendPointerEvent(PointerEventType.Release, chip)
        run(8000); println("$form $on after: ${words().take(60)}"); val rows = nodes().count { n -> n.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text.contains("dancehall", true) } }; println("rows $rows"); assertTrue("songs under Dancehall: $rows", rows >= 4); File(out, "topic-$form-$on.png").writeBytes(sc.render(System.nanoTime() - t).encodeToData()!!.bytes); sc.close(); a.scope.cancel() } } }
