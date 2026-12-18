package com.nagutos.nyaaandroid.data.local.entity

import androidx.room.migration.Migration

/**
 * Room migrations for [NyaaDatabase]. Version 3 is the exported baseline (see app/schemas).
 *
 * When you change any entity: bump the @Database version, add a migration here and list it in
 * [ALL]. Room only checks a hand-written migration on the device, when it opens the database: a
 * wrong one builds fine and crashes the app. Try it on a database from the previous version.
 */
object Migrations {
    /** Same tables; Sukebei favorites get the prefixed id of torrentIdFromUrl. */
    private val MIGRATION_3_4 = Migration(3, 4) { db ->
        db.execSQL("UPDATE favorites SET id = 'sukebei-' || id WHERE detailUrl LIKE 'https://sukebei.nyaa.si/%'")
    }

    /** Saved searches remember their site, quality filter and uploader. */
    private val MIGRATION_4_5 = Migration(4, 5) { db ->
        db.execSQL("ALTER TABLE saved_searches ADD COLUMN `site` TEXT NOT NULL DEFAULT 'NYAA'")
        db.execSQL("ALTER TABLE saved_searches ADD COLUMN `filter` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE saved_searches ADD COLUMN `user` TEXT NOT NULL DEFAULT ''")
    }

    /** Release alerts can be turned off per saved search; existing ones keep them. */
    private val MIGRATION_5_6 = Migration(5, 6) { db ->
        db.execSQL("ALTER TABLE saved_searches ADD COLUMN `alerts` INTEGER NOT NULL DEFAULT 1")
    }

    val ALL: Array<Migration> = arrayOf(MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
}
