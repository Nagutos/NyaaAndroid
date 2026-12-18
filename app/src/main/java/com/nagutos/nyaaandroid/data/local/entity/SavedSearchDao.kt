package com.nagutos.nyaaandroid.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "saved_searches")
data class SavedSearch(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val label: String,      // Name given by the user (e.g. "Clean Anime")
    val query: String,      // The query (e.g. VOSTFR - "Tsundere-Raws")
    val category: String,   // The associated Nyaa category
    val sort: String = "id", // The sorting option
    val order: String = "desc", // The sorting order
    // Categories mean different things on Nyaa and Sukebei: a search only shows on its own site.
    @ColumnInfo(defaultValue = "NYAA") val site: String = "NYAA", // NyaaSite name
    @ColumnInfo(defaultValue = "0") val filter: Int = 0, // Nyaa "f" param
    @ColumnInfo(defaultValue = "") val user: String = "", // Uploader, empty for any
    // Release alerts for this search, when they are on in the settings.
    @ColumnInfo(defaultValue = "1") val alerts: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Dao
interface SavedSearchDao {
    @Query("SELECT * FROM saved_searches ORDER BY createdAt DESC")
    fun getAllSavedSearches(): Flow<List<SavedSearch>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSearch(search: SavedSearch)

    @Delete
    suspend fun deleteSearch(search: SavedSearch)

    @Query("UPDATE saved_searches SET alerts = :alerts WHERE id = :id")
    suspend fun setAlerts(id: Int, alerts: Boolean)
}