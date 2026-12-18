package com.nagutos.nyaaandroid

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.nagutos.nyaaandroid.data.local.entity.Migrations
import com.nagutos.nyaaandroid.data.local.entity.NyaaDatabase
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Upgrades a real version 3 database (tables as in app/schemas/.../3.json) to the current version.
 * Room runs every migration, then checks the tables match the current entities, or throws.
 * Runs on Robolectric's real SQLite, so CI catches a wrong migration before a release does.
 */
@RunWith(RobolectricTestRunner::class)
class MigrationTest {

    @Test
    fun upgradeKeepsFavoritesAndSavedSearches() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        context.deleteDatabase(DB)

        SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(DB), null).use { db ->
            db.execSQL("CREATE TABLE favorites (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `category` TEXT NOT NULL, `size` TEXT NOT NULL, `date` TEXT NOT NULL, `seeders` TEXT NOT NULL, `leechers` TEXT NOT NULL, `detailUrl` TEXT NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            db.execSQL("CREATE TABLE saved_searches (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `label` TEXT NOT NULL, `query` TEXT NOT NULL, `category` TEXT NOT NULL, `sort` TEXT NOT NULL, `order` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)")
            val favorite = "INSERT INTO favorites VALUES (?, 't', 'c', '1 GiB', 'd', '1', '2', ?, 0)"
            db.execSQL(favorite, arrayOf("42", "https://sukebei.nyaa.si/view/42"))
            db.execSQL(favorite, arrayOf("43", "https://nyaa.si/view/43"))
            db.execSQL("INSERT INTO saved_searches (label, query, category, sort, `order`, createdAt) VALUES ('l', 'q', '1_2', 'id', 'desc', 0)")
            db.version = 3
        }

        val room = Room.databaseBuilder(context, NyaaDatabase::class.java, DB)
            .addMigrations(*Migrations.ALL)
            .build()
        try {
            val db = room.openHelper.readableDatabase // runs the migrations and the schema check
            db.query("SELECT id FROM favorites ORDER BY id").use { c ->
                val ids = generateSequence { if (c.moveToNext()) c.getString(0) else null }.toList()
                assertEquals(listOf("43", "sukebei-42"), ids)
            }
            db.query("SELECT query, site, filter, user, alerts FROM saved_searches").use { c ->
                c.moveToFirst()
                assertEquals(listOf("q", "NYAA", "0", "", "1"), (0..4).map { c.getString(it) })
            }
        } finally {
            room.close()
            context.deleteDatabase(DB)
        }
    }

    private companion object {
        const val DB = "migration-test"
    }
}
