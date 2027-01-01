package app.bbmplay
import app.bbmplay.data.*
import org.junit.Assume.assumeTrue
import org.junit.Test
class SimilarLive {
    @Test fun whatFollows() = kotlinx.coroutines.runBlocking { assumeTrue(System.getenv("LIVE") != null)
        for (q in listOf("Wo Lamhe x Run Out x Atif x Malie Don VishR Media", "INDIAN x CHUTNEY MASHUP SELECTA PALMER", "TOP TP70 Bill Acceptor Stacker", "One Direction Drag Me Down", "Trinidad news today")) {
            val t = (YouTube.search(q).entries.first() as Song).track
            val a = runCatching { YtMusic.radio(t.id).tracks }; val b = runCatching { YouTube.related(t.id).tracks }
            println("follow ${t.id} ${t.title.take(40)} | music ${a.getOrNull()?.size ?: a.exceptionOrNull()} ${a.getOrNull()?.take(4)?.map { it.title.take(30) }} | tube ${b.getOrNull()?.size ?: b.exceptionOrNull()} ${b.getOrNull()?.take(6)?.map { it.title.take(30) + ":" + it.seconds }}") } }
}
