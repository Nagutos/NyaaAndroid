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

    val ALL: Array<Migration> = arrayOf(MIGRATION_3_4)
}
