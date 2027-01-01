package app.bbmplay.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.focus.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import app.bbmplay.*
import dev.chrisbanes.haze.*
import kotlinx.coroutines.*
import kotlin.math.*

/** The first row of the settings: what this is. */
@Composable fun AboutRow(modifier: Modifier = Modifier, slim: Boolean = false) { val app = LocalApp.current; val p = paint; val sh = RoundedCornerShape(26.dp)
    Row(modifier.fillMaxWidth().tap(sh, sink = 0.985f, grow = 1.01f, label = "About Imperial Entertainment") { app.nav.go(Page.About) }.clip(sh).background(Brush.linearGradient(listOf(Color(0xFFB03AFB).copy(if (p.dark) 0.26f else 0.20f), p.panel.part(if (p.dark) 0.72f else 0.92f)), Offset.Zero, Offset(900f, 260f))).border(1.dp, p.edge, sh).padding(if (slim) 12.dp else 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Logo(if (slim) 48.dp else 58.dp); Spacer(Modifier.width(if (slim) 13.dp else 16.dp))
        Column(Modifier.weight(1f)) { Row(verticalAlignment = Alignment.CenterVertically) { Wordmark(15.5.dp); if (!slim) { Spacer(Modifier.width(9.dp)); Premium(size = 11f) } }; Spacer(Modifier.height(3.dp)); T("Version ${app.platform.version}", Type.small, color = p.soft) }
        Ic(Icons.AutoMirrored.Rounded.KeyboardArrowRight, 24.dp, p.faint) } }

/** Soft lights in the logo's colours that wander behind the glass. */
@Composable private fun Lights(modifier: Modifier) { val p = paint; val still = LocalStill.current || LocalForm.current == Form.Tv
    val t = if (still) remember { mutableFloatStateOf(0.8f) } else rememberInfiniteTransition(label = "lights").animateFloat(0f, 2 * PI.toFloat(), infiniteRepeatable(tween(24_000, easing = LinearEasing)), label = "lights")
    Canvas(modifier) { drawRect(p.ground); val r = max(size.width, size.height * 0.7f) * 0.52f
        fun light(c: Color, x: Float, y: Float, a: Float, k: Float) { val o = Offset(size.width * x, min(size.height, size.width * 1.7f) * y); drawCircle(Brush.radialGradient(0f to c.copy(a), 0.5f to c.copy(a * 0.55f), 1f to c.copy(0f), center = o, radius = r * k), r * k, o) }
        val v = t.value; val a = if (p.dark) 0.62f else 0.46f
        light(Color(0xFFB03AFB), 0.26f + 0.12f * cos(v), 0.20f + 0.05f * sin(v), a, 1f); light(Color(0xFF5B4BFF), 0.80f + 0.10f * sin(v), 0.34f + 0.08f * cos(v), a * 0.85f, 0.92f); light(Color(0xFFFF6BC1), 0.42f + 0.16f * sin(v + 1.4f), 0.62f + 0.06f * cos(v + 0.6f), a * 0.55f, 0.85f) } }

@Composable
fun AboutView() { val app = LocalApp.current; val sc = rememberCoroutineScope(); val p = paint; val haze = rememberHazeState(); val still = LocalStill.current; val low = LocalLow.current; val first = remember { androidx.compose.ui.focus.FocusRequester() }; var been by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    // The remote begins on the button that matters here.
    if (LocalForm.current == Form.Tv) LaunchedEffect(Unit) { if (!been) repeat(40) { delay(60); if (!app.nav.waits && runCatching { first.requestFocus() }.getOrDefault(false)) { been = true; return@LaunchedEffect } } }
    // Each part rises into place, one after the other.
    val rise = remember { List(4) { Animatable(if (still) 1f else 0f) } }; LaunchedEffect(Unit) { rise.forEachIndexed { i, a -> launch { delay(70L * i); a.animateTo(1f, spring(0.82f, 190f)) } } }
    fun Modifier.rises(i: Int) = graphicsLayer { val v = rise[i].value; alpha = v.coerceIn(0f, 1f); translationY = (1 - v) * 46.dp.toPx(); val s = 0.965f + 0.035f * v; scaleX = s; scaleY = s }
    Box(Modifier.fillMaxSize()) { Lights(Modifier.fillMaxSize().hazeSource(haze))
        CompositionLocalProvider(LocalHaze provides haze) {
            val tv = LocalForm.current == Form.Tv; val wide = Modifier.padding(horizontal = side()).widthIn(max = 560.dp).fillMaxWidth()
            @Composable fun sign(outer: Modifier) { val sh = RoundedCornerShape(34.dp); val m = outer.rises(0).glass(sh)
                    @Composable fun mark(s: Dp) = Box(contentAlignment = Alignment.Center) { Canvas(Modifier.size(s)) { val r = size.width * 0.86f; drawCircle(Brush.radialGradient(0.35f to Color(0xFFB03AFB).copy(0.42f), 1f to Color.Transparent, radius = r), r) }; Logo(s) }
                    val words = "Version ${app.platform.version}\nNo ads.\nWhat you hear is counted on this device only."
                    // Lying down where there is little height, as on a television.
                    if (low) Row(m.padding(22.dp), verticalAlignment = Alignment.CenterVertically) { mark(96.dp); Spacer(Modifier.width(24.dp)); Column(Modifier.weight(1f)) { Wordmark(25.dp); Spacer(Modifier.height(9.dp)); Premium(size = 13f); Spacer(Modifier.height(11.dp)); T(words, Type.small, color = p.soft, lines = 5) } }
                    else Column(m.padding(horizontal = 24.dp, vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) { LogoSign(if (tv) 128.dp else 168.dp) { mark(it) }; Spacer(Modifier.height(20.dp)); T(words, Type.small, color = p.soft, lines = 5, align = TextAlign.Center) } }
            @Composable fun links(outer: Modifier) { val sh = RoundedCornerShape(28.dp); Column(outer.rises(2).glass(sh).padding(vertical = 7.dp)) {
                    @Composable fun row(name: String, sub: String, i: androidx.compose.ui.graphics.vector.ImageVector, m: Modifier = Modifier, f: () -> Unit) = Row(m.padding(horizontal = 7.dp).fillMaxWidth().tap(RoundedCornerShape(21.dp), sink = 0.985f, onClick = f).padding(horizontal = 13.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) { Ic(i, 23.dp, p.accent); Spacer(Modifier.width(16.dp)); Column(Modifier.weight(1f)) { T(name, Type.item); T(sub, Type.small, color = p.soft, lines = 2) }; Ic(Icons.AutoMirrored.Rounded.KeyboardArrowRight, 22.dp, p.faint) }
                    row("Look for a new version", app.updates.note ?: "You have ${app.platform.version}", Icons.Rounded.SystemUpdateAlt) { sc.launch { app.updates.look(false) } }
                    row("Open-source licences", "For the building blocks of the app", Icons.Rounded.Description, Modifier.focusRequester(first)) { app.nav.go(Page.Licences) } } }
            Rows(Modifier.fillMaxSize(), contentPadding = pads(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                item { PageTop("About") }
                // On a television everything stands on one screen, side by side.
                if (tv) item { Row(Modifier.padding(horizontal = side()), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) { sign(Modifier.weight(1f)); Column(Modifier.weight(1.15f), verticalArrangement = Arrangement.spacedBy(14.dp)) { links(Modifier.fillMaxWidth()) } } }
                else { item { sign(wide) }; item { links(wide) } }
            } } } }
