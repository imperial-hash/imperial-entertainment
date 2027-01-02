package app.bbmplay
import app.bbmplay.data.*
import kotlinx.coroutines.*
import org.junit.Test
/** How long a search takes, and that YouTube Music keeps nobody waiting. */
class WaitTest { @Test fun live() = runBlocking { if (System.getenv("LIVE") == null) return@runBlocking; YtMusic.region = "TT"
    suspend fun t(n: String, f: suspend () -> Any?) { val a = System.nanoTime(); val r = runCatching { f() }; println("time $n ${(System.nanoTime() - a) / 1_000_000} ms ${r.exceptionOrNull() ?: ""}") }
    for (q in listOf("avicii wake me up", "kes hello", "bunji garlin")) { t("youtube $q") { YouTube.search(q) }; t("ytm videos $q") { YtMusic.search(q, SearchKind.Videos) }; t("ytm songs $q") { YtMusic.search(q, SearchKind.Songs) }; t("find $q") { YouTube.find(q) }; t("words $q") { YtMusic.suggest(q) } }
    val (a, b) = YouTube.catalogue to YouTube.records; YouTube.catalogue = { delay(60_000); error("") }; YouTube.records = { delay(60_000); error("") }; t("find, YouTube Music silent") { YouTube.find("avicii wake me up") }; YouTube.catalogue = a; YouTube.records = b } }
