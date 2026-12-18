package com.nagutos.nyaaandroid.data.repository

import android.content.Context
import com.nagutos.nyaaandroid.data.local.entity.FavoriteTorrent
import com.nagutos.nyaaandroid.data.local.entity.NyaaDatabase
import com.nagutos.nyaaandroid.data.local.entity.SavedSearch
import com.nagutos.nyaaandroid.model.TorrentUI
import kotlinx.coroutines.flow.first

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

    suspend fun setSearchAlerts(search: SavedSearch, alerts: Boolean) {
        savedSearchDao.setAlerts(search.id, alerts)
    }

    suspend fun exportBackup() = Backup(allFavorites.first(), allSavedSearches.first())

    /**
     * Adds what [backup] holds and is not here yet; nothing already saved is changed.
     * Returns how many favorites and saved searches were added.
     */
    suspend fun importBackup(backup: Backup): Pair<Int, Int> {
        val knownIds = allFavorites.first().map { it.id }.toSet()
        val newFavorites = backup.favorites.filter { it.id !in knownIds }.distinctBy { it.id }
        newFavorites.forEach { favoriteDao.insertFavorite(it) }

        // A saved search has no natural id: it is the same search when every setting matches.
        fun SavedSearch.key() = listOf(label, query, category, sort, order, site, filter, user)
        val knownSearches = allSavedSearches.first().map { it.key() }.toSet()
        val newSearches = backup.searches.filter { it.key() !in knownSearches }.distinctBy { it.key() }
        newSearches.forEach { savedSearchDao.insertSearch(it.copy(id = 0)) }

        return newFavorites.size to newSearches.size
    }
}
