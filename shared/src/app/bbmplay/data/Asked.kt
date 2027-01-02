package app.bbmplay.data

/** Puts what was asked for first: the very song by the very singer, before covers, karaoke and other songs that only share some words. */
object Asked {
    private val quiet = setOf("the", "a", "an", "by", "of", "and", "song", "music", "ft", "feat", "featuring", "with", "official", "video", "audio", "lyrics", "lyric", "hd", "hq", "4k", "mv", "visualizer", "visualiser", "remastered", "topic", "vevo")
    /** Somebody else's version, or not the song itself. Only shown first when the question names it. */
    private val marks = listOf("karaoke", "cover", "covers", "covered", "tribute", "instrumental", "remix", "slowed", "reverb", "sped", "nightcore", "8d", "reaction", "reacts", "tutorial", "lesson", "piano", "guitar", "acoustic", "parody", "ringtone", "mashup", "bootleg", "flip", "amapiano", "originally", "style", "traducao", "traducida", "legendado", "sub", "subtitulado", "subtitulada", "espanol", "chipmunk", "loop", "hour", "hours", "drill", "bass", "boosted", "cappella", "acapella", "teaser", "trailer", "edit", "minecraft", "live", "concert")
    private val soft = setOf("live", "concert", "acoustic", "edit", "remix", "style", "bass", "sub", "guitar", "piano")
    fun words(s: String): List<String> = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase().replace(Regex("['’`]"), "").split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
    private fun joined(name: String) = words(name).filter { it !in setOf("topic", "official", "music", "tv", "channel") }.joinToString("").let { it.removeSuffix("vevo").removeSuffix("official") }
    /** The name of a song without the singer, the brackets and what stands around it. */
    fun core(t: Track): String { val bare = t.title.replace(Regex("[(\\[{【].*?[)\\]}】]"), " ").substringBefore('|'); val by = t.artists.flatMap { words(it.name) }.toSet()
        val w = words(bare).filter { it !in quiet }; return (w.filter { it !in by }.ifEmpty { w }).distinct().sorted().joinToString(" ") }
    fun version(t: Track, asked: Set<String> = emptySet()): Boolean { val w = (words(t.title) + t.artists.flatMap { words(it.name) }).toSet(); return marks.any { it in w && it !in asked } }

    private class Rank(val share: Float, val points: Float)
    private fun rank(t: Track, q: List<String>, all: Set<String>): Rank { val title = words(t.title); val who = t.artists.flatMap { words(it.name) }; val names = t.artists.map { joined(it.name) }.filter { it.isNotEmpty() }; val run = names.joinToString(" ")
        val have = (title + who).toSet(); val share = q.count { it in have || it.length > 3 && it in run } / q.size.toFloat(); val ask = q.joinToString("")
        // The channel or singer is the one that was named.
        val own = names.any { it.length > 2 && it in ask }; var p = share * 10; if (own) p += 5
        val rest = q.filter { w -> names.none { w in it } }.toSet(); val said = title.filter { it !in quiet && names.none { n -> it in n } }.toSet(); if (own && rest.isNotEmpty()) { if (said.containsAll(rest)) p += 2; if (said == rest) p += 2 }
        val had = (title + who).toSet(); p -= marks.filter { it in had && it !in all }.sumOf { if (it in soft) 2.5 else 6.0 }.toFloat().coerceAtMost(9f); if (marks.any { it in all && it in had }) p += 8; if (t.seconds in 1..60 || t.seconds > 900 && "mix" !in all) p -= 4; return Rank(share, p) }

    /** In order of how well they fit. Equal ones stay as YouTube had them. What shares only a word or two is left out, once there is enough that really fits. */
    fun order(l: List<Entry>, asked: String): List<Entry> { val all = words(asked).toSet(); val q = words(asked).filter { it !in quiet }.distinct().ifEmpty { return l }
        if (q.size < 2) return l
        val r = l.filterIsInstance<Song>().map { it to rank(it.track, q, all) }; val whole = r.count { it.second.share > 0.99f }; val keep = (if (whole >= 3) r.filter { it.second.share > 0.5f } else r).sortedByDescending { Math.round(it.second.points) }.map { it.first }.iterator()
        // Albums, singers and lists keep their places between the songs.
        val out = ArrayList<Entry>(); for (e in l) if (e !is Song) out += e else if (keep.hasNext()) out += keep.next(); return out }
}

/** What the automatic DJ may play by itself: real songs of a usual length, each only once in any version. */
object Dj {
    fun fits(t: Track) = !t.live && (t.seconds == 0 || t.seconds in 90..480) && !Asked.version(t) && Asked.words(t.title).none { it in setOf("mix", "megamix", "mixtape", "playlist", "compilation", "nonstop", "interview", "episode", "podcast", "news") }
    /** [had]: what was played or waits already. Two songs of one singer don't follow each other when it can be helped. */
    fun pick(l: List<Track>, had: List<Track>): List<Track> { val seen = had.mapTo(HashSet()) { Asked.core(it) }; val rest = l.filter { fits(it) && seen.add(Asked.core(it)) }.toMutableList(); val out = ArrayList<Track>(); var last = had.lastOrNull()?.artist
        while (rest.isNotEmpty()) { val n = rest.take(6).indexOfFirst { it.artist != last }.coerceAtLeast(0); val t = rest.removeAt(n); last = t.artist; out += t }; return out }
}
