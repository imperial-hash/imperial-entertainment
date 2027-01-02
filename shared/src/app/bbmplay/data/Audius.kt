package app.bbmplay.data

import kotlinx.serialization.json.JsonElement

/** Songs that artists put on Audius themselves, free to hear for everyone. It asks every app to say its name and to name the artists. */
object Audius {
    private const val HOST = "https://api.audius.co/v1"
    private const val APP = "app_name=ImperialEntertainment"
    private const val PAGE = 30
    /** Marks where the next answers begin. */
    private const val MARK = "audius:"
    suspend fun search(text: String): Results = page(text, 0)
    suspend fun more(token: String): Results = token.removePrefix(MARK).let { page(it.substringAfter('|'), it.substringBefore('|').toIntOrNull() ?: 0) }
    fun owns(token: String) = token.startsWith(MARK)
    private suspend fun page(text: String, from: Int): Results { if (text.isBlank()) return Results(null, emptyList())
        val d = Net.json("$HOST/tracks/search?query=${Net.enc(text.trim())}&limit=$PAGE&offset=$from&$APP", tries = 2, seconds = 12); val n = d["data"].list.size
        return Results(null, tracks(d).map { Song(it) }, if (n >= PAGE) "$MARK${from + PAGE}|$text" else null) }
    /** Only what may be heard by anyone: some songs are for the buyers and followers of an artist. */
    internal fun tracks(d: JsonElement?): List<Track> = d["data"].list.mapNotNull { x ->
        val id = x["id"].str?.takeIf { i -> i.isNotEmpty() && i.all { it.isLetterOrDigit() } } ?: return@mapNotNull null; val title = x["title"].str?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        if (x["is_streamable"].str == "false" || x["is_stream_gated"].str == "true" || x["is_delete"].str == "true" || x["is_unlisted"].str == "true" || x["access"]["stream"].str == "false") return@mapNotNull null
        val art = x["artwork"]
        Track("$HOST/tracks/$id/stream?$APP", title, listOfNotNull(x["user"]["name"].str?.trim()?.takeIf { it.isNotEmpty() }?.let { Ref(it) }), art = art["480x480"].str ?: art["150x150"].str, seconds = x["duration"].long?.toInt() ?: 0, source = Source.Archive, quality = "MP3",
            rights = Rights(x["license"].str?.takeIf { it.isNotBlank() } ?: "Shared by the artist", page = x["permalink"].str?.takeIf { it.startsWith("/") }?.let { "https://audius.co$it" }, from = "Audius", save = x["is_downloadable"].str == "true" && x["access"]["download"].str != "false"))
    }
}
