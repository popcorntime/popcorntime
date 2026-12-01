package app.popcorntime.tv.data.api

/** Image URLs, built the same way as on desktop. */
object Images {
    private const val BASE = "https://img.popcorntime.app/o"

    fun card(id: String?): String? = id?.let { "$BASE/$it@300.webp" }
    fun backdrop(id: String?): String? = id?.let { "$BASE/$it@960.webp" }
    fun logo(id: String?): String? = id?.let { "$BASE/$it.webp" }
}
