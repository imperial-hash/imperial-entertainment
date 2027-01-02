package app.bbmplay.audio

import kotlin.math.*

/** Finds where the music of a video is over, when talking, credits or another tune still follow. It would rather leave a little talking in than cut a song short. */
object Outro {
    private const val TAIL = 110_000L; private const val HOP = 50; private const val LEAST = 3500L; private const val MOST = 80_000L
    private val kept = object : LinkedHashMap<String, Long>(32, 0.75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<String, Long>?) = size > 80 }

    /** The moment the song ends, or null when it goes on to the end of the file. Reads and counts: never on the screen's thread. */
    fun cut(id: String, d: Decoded): Long? { val all = d.facts.ms; if (all !in 75_000..900_000) return null; val key = "$id:$all"
        synchronized(kept) { kept[key] }?.let { return it.takeIf { x -> x > 0 } }; val from = max(all * 55 / 100, all - TAIL)
        return find(Automix.read(d, from, all - from + 500), from, all).also { synchronized(kept) { kept[key] = it ?: -1 } } }

    internal fun find(p: Automix.Pcm, offset: Long, all: Long): Long? { val hop = p.rate * HOP / 1000; val n = p.data.size / hop; if (n < 400) return null
        val e = FloatArray(n) { i -> var s = 0f; for (k in i * hop until (i + 1) * hop) s += p.data[k] * p.data[k]; s / hop }
        fun db(x: Float) = 10 * log10(x + 1e-9f)
        fun mean(a: Int, b: Int): Float { var s = 0f; for (i in a until b) s += e[i]; return s / max(1, b - a) }
        // How loud the song is where it is surely still the song: the first part of what was read.
        val head = n * 4 / 10; val body = db(mean(0, head)); if (body < -50) return null; val last = (n - 1 downTo 0).firstOrNull { db(e[it]) > body - 40 } ?: return null
        fun ms(i: Int) = offset + i * HOP.toLong()
        fun part(a: Int, b: Int) = Automix.Pcm(p.data.copyOfRange(a * hop, min(p.data.size, b * hop)), p.rate)
        val pace by lazy { Automix.edge(part(0, head), 0).beatMs }
        fun over(at: Int, deep: Boolean): Boolean { val left = (last - at) * HOP.toLong(); if (left !in LEAST..MOST) return false
            val quiet = db(mean(at, last + 1)) < body - 18; val own = if (left > 9000) Automix.edge(part(at, last + 1), 0).beatMs else 0.0; val beat = own > 0 && pace > 0 && listOf(0.5, 1.0, 2.0).any { abs(own / pace / it - 1) < 0.025 }; if (beat) return false
            // Talking comes in bursts, several in a second, and many moments are far below those around them. The last chords of a song ring on, and there are few of them.
            val low = (at..last).count { i -> e[i] < 0.4f * mean(max(at, i - 10), min(last + 1, i + 11)) } / (last - at + 1f); var starts = 0; var wait = 0
            for (i in at + 3..last) { if (wait > 0) wait-- else if (db(e[i]) - db(e[i - 3]) > 9 && db(e[i]) > body - 45) { starts++; wait = 3 } }
            val speech = low > 0.24f && own == 0.0 && starts * 1000f / left > 0.8f
            return speech || quiet && left > 8000 || deep && pace > 0 && own > 0 && left > 8000 }
        // First a pause after which something else begins ...
        var pause: Long? = null; var i = head; while (pause == null && i < last) { if (db(e[i]) < body - 24) { var k = i; var least = 0f; while (k < last && db(e[k]) < body - 24) { least = min(least, db(e[k])); k++ }; if ((k - i) * HOP >= 500 && k < last && over(k, least < body - 36)) pause = ms(k) - 150; i = k } else i++ }
        // ... or the sound falls for good, with no pause between.
        val wide = 30; var k = last; while (k > head && db(mean(max(0, k - wide), min(n, k + wide))) < body - 11) k--
        if (k in head + 1 until last) { val a = min(last, k + 20); val slope = db(mean(a, a + max(1, (last - a) / 3))) - db(mean(last - max(1, (last - a) / 3), last + 1))
            // A song that only fades away is left alone.
            if (slope < 7 && over(a, false)) return minOf(ms(a), pause ?: Long.MAX_VALUE) }
        return pause }
}
