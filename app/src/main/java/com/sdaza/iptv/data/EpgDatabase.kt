package com.sdaza.iptv.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class EpgDatabase(context: Context) : SQLiteOpenHelper(context, "epg.db", null, 3) {

    /** The longest programme in the guide: what's on now started at most that long ago. Null until read. */
    @Volatile
    private var longest: Long? = null

    init {
        setWriteAheadLoggingEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE programme (channel TEXT NOT NULL, start INTEGER NOT NULL, stop INTEGER NOT NULL, " +
                "title TEXT NOT NULL, description TEXT)"
        )
        createIndexes(db)
        db.execSQL("CREATE TABLE epg_channel (id TEXT NOT NULL, name TEXT NOT NULL)")
        db.execSQL(CREATE_ICONS)
    }

    // The saved guide stays until the next download, which brings its icons.
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) db.execSQL(CREATE_ICONS)
        if (oldVersion < 3) db.execSQL(CREATE_START_INDEX)
    }

    private fun createIndexes(db: SQLiteDatabase) {
        db.execSQL(CREATE_CHANNEL_INDEX)
        db.execSQL(CREATE_START_INDEX)
    }

    /** Replaces all guide data atomically; if [block] throws, the previous data is kept. */
    fun replaceAll(block: (EpgSink) -> Unit): Int {
        val db = writableDatabase
        db.beginTransactionNonExclusive()
        try {
            db.delete("programme", null, null)
            db.delete("epg_channel", null, null)
            db.delete("epg_icon", null, null)
            // Building the indexes once all programmes are in is several times faster than keeping them up to date.
            db.execSQL("DROP INDEX IF EXISTS programme_channel_start")
            db.execSQL("DROP INDEX IF EXISTS programme_start")
            val insertChannel = db.compileStatement("INSERT INTO epg_channel(id, name) VALUES(?, ?)")
            val insertIcon = db.compileStatement("INSERT OR IGNORE INTO epg_icon(id, src) VALUES(?, ?)")
            val insertProgramme = db.compileStatement(
                "INSERT INTO programme(channel, start, stop, title, description) VALUES(?, ?, ?, ?, ?)"
            )
            val sink = object : EpgSink {
                override var programmes = 0
                var longest = 0L

                override fun channel(id: String, names: List<String>, icon: String?) {
                    for (name in names.ifEmpty { listOf("") }) {
                        insertChannel.bindString(1, id)
                        insertChannel.bindString(2, name)
                        insertChannel.executeInsert()
                    }
                    if (icon != null) {
                        insertIcon.bindString(1, id)
                        insertIcon.bindString(2, icon)
                        insertIcon.executeInsert()
                    }
                }

                override fun programme(channel: String, start: Long, stop: Long, title: String, description: String?) {
                    insertProgramme.bindString(1, channel)
                    insertProgramme.bindLong(2, start)
                    insertProgramme.bindLong(3, stop)
                    insertProgramme.bindString(4, title)
                    if (description.isNullOrEmpty()) insertProgramme.bindNull(5) else insertProgramme.bindString(5, description)
                    insertProgramme.executeInsert()
                    programmes++
                    longest = maxOf(longest, stop - start)
                }
            }
            block(sink)
            createIndexes(db)
            db.setTransactionSuccessful()
            longest = sink.longest
            return sink.programmes
        } finally {
            db.endTransaction()
        }
    }

    fun channels(): List<Pair<String, String>> =
        readableDatabase.rawQuery("SELECT id, name FROM epg_channel", null).use { c ->
            buildList { while (c.moveToNext()) add(c.getString(0) to c.getString(1)) }
        }

    fun icons(): Map<String, String> =
        readableDatabase.rawQuery("SELECT id, src FROM epg_icon", null).use { c ->
            HashMap<String, String>(c.count).apply { while (c.moveToNext()) put(c.getString(0), c.getString(1)) }
        }

    fun current(now: Long): Map<String, Programme> {
        val longest = longest ?: readableDatabase.rawQuery("SELECT MAX(stop - start) FROM programme", null).use { c ->
            if (c.moveToFirst()) c.getLong(0) else 0L
        }.also { longest = it }
        return readableDatabase.rawQuery(
            "SELECT channel, start, stop, title FROM programme WHERE start > ? AND start <= ? AND stop > ?",
            arrayOf((now - longest - 1).toString(), now.toString(), now.toString()),
        ).use { c ->
            HashMap<String, Programme>(c.count).apply {
                while (c.moveToNext()) put(c.getString(0), Programme(c.getLong(1), c.getLong(2), c.getString(3)))
            }
        }
    }

    fun upcoming(channel: String, now: Long, limit: Int): List<Programme> =
        readableDatabase.rawQuery(
            "SELECT start, stop, title, description FROM programme WHERE channel = ? AND stop > ? ORDER BY start LIMIT $limit",
            arrayOf(channel, now.toString()),
        ).use { c ->
            buildList {
                while (c.moveToNext()) add(Programme(c.getLong(0), c.getLong(1), c.getString(2), c.getString(3)))
            }
        }

    /** The programmes on [channel] that overlap [from]..[to]; [descriptions] false leaves them out, to keep many rows. */
    fun programmes(channel: String, from: Long, to: Long, descriptions: Boolean = true): List<Programme> =
        readableDatabase.rawQuery(
            "SELECT start, stop, title${if (descriptions) ", description" else ""} FROM programme " +
                "WHERE channel = ? AND start < ? AND stop > ? ORDER BY start",
            arrayOf(channel, to.toString(), from.toString()),
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(Programme(c.getLong(0), c.getLong(1), c.getString(2), if (descriptions) c.getString(3) else null))
                }
            }
        }

    fun description(channel: String, start: Long): String? =
        readableDatabase.rawQuery(
            "SELECT description FROM programme WHERE channel = ? AND start = ? LIMIT 1",
            arrayOf(channel, start.toString()),
        ).use { c -> if (c.moveToFirst()) c.getString(0) else null }

    private companion object {
        const val CREATE_ICONS = "CREATE TABLE epg_icon (id TEXT PRIMARY KEY, src TEXT NOT NULL)"
        const val CREATE_CHANNEL_INDEX = "CREATE INDEX programme_channel_start ON programme(channel, start)"
        const val CREATE_START_INDEX = "CREATE INDEX programme_start ON programme(start)"
    }
}
