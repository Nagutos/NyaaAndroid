package com.nagutos.nyaaandroid.data.repository

import android.content.Context
import com.nagutos.nyaaandroid.data.local.entity.FavoriteTorrent
import com.nagutos.nyaaandroid.data.local.entity.NyaaDatabase
import com.nagutos.nyaaandroid.data.local.entity.SavedSearch
import com.nagutos.nyaaandroid.model.TorrentUI

class FavoriteRepository(context: Context) {

    private val database = NyaaDatabase.getDatabase(context)
    private val favoriteDao = database.favoriteDao()
    private val savedSearchDao = database.savedSearchDao()

    val allFavorites = favoriteDao.getAllFavorites()

    val allSavedSearches = savedSearchDao.getAllSavedSearches()

    /** Remove [torrent] from the favorites if [isFavorite], add it otherwise. */
    suspend fun toggle(torrent: TorrentUI, isFavorite: Boolean) {
        if (isFavorite) {
            favoriteDao.deleteById(torrent.id)
            return
        }
        favoriteDao.insertFavorite(
            FavoriteTorrent(
                id = torrent.id,
                title = torrent.title,
                category = torrent.category,
                size = torrent.size,
                date = torrent.date,
                seeders = torrent.seeders.toString(),
                leechers = torrent.leechers.toString(),
                detailUrl = torrent.detailUrl
            )
        )
    }

    /** Put back a favorite just removed, with its original date so it keeps its place. */
    suspend fun restore(favorite: FavoriteTorrent) {
        favoriteDao.insertFavorite(favorite)
    }

    suspend fun insertSavedSearch(search: SavedSearch) {
        savedSearchDao.insertSearch(search)
    }

    suspend fun deleteSavedSearch(search: SavedSearch) {
        savedSearchDao.deleteSearch(search)
    }
}
