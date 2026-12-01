package app.popcorntime.tv.channels

import android.content.ContentProvider
import android.content.ContentUris
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri

/** An in-memory stand-in for the TV provider's channel, preview_program, and watch_next_program tables. */
class FakeTvProvider : ContentProvider() {
    val tables = mutableMapOf<String, MutableMap<Long, ContentValues>>()
    private var nextId = 1L

    override fun onCreate() = true
    override fun getType(uri: Uri): String? = null

    private fun table(uri: Uri) = tables.getOrPut(uri.pathSegments.first()) { linkedMapOf() }
    private fun id(uri: Uri) = uri.pathSegments.getOrNull(1)?.toLongOrNull()

    override fun insert(uri: Uri, values: ContentValues?): Uri {
        val id = nextId++
        table(uri)[id] = ContentValues(values)
        return ContentUris.withAppendedId(uri, id)
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, args: Array<out String>?, sort: String?): Cursor {
        val columns = projection ?: arrayOf("_id")
        val cursor = MatrixCursor(columns)
        val channelFilter = uri.getQueryParameter("channel")?.toLongOrNull()
        table(uri).filter { (rowId, row) ->
            (id(uri) == null || id(uri) == rowId) && (channelFilter == null || row.getAsLong("channel_id") == channelFilter)
        }.forEach { (rowId, row) -> cursor.addRow(columns.map { if (it == "_id") rowId else row.get(it) }) }
        return cursor
    }

    override fun delete(uri: Uri, selection: String?, args: Array<out String>?): Int =
        if (table(uri).remove(id(uri)) != null) 1 else 0

    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?) = 0
}
