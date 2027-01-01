package com.nagutos.nyaaandroid.ui.screens.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.app.Application
import androidx.annotation.StringRes
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewmodel.compose.SavedStateHandleSaveableApi
import androidx.lifecycle.viewmodel.compose.saveable
import androidx.lifecycle.viewModelScope
import com.nagutos.nyaaandroid.data.local.entity.FavoriteTorrent
import com.nagutos.nyaaandroid.data.local.entity.SavedSearch
import com.nagutos.nyaaandroid.data.repository.FavoriteRepository
import com.nagutos.nyaaandroid.data.repository.TorrentRepository
import com.nagutos.nyaaandroid.model.NyaaSite
import com.nagutos.nyaaandroid.model.TorrentUI
import com.nagutos.nyaaandroid.utils.ThemePreferences
import com.nagutos.nyaaandroid.utils.errorMessageRes
import com.nagutos.nyaaandroid.utils.isNotFound
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.stateIn

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data class Success(val torrents: List<TorrentUI>) : HomeUiState
    data class Error(@StringRes val messageRes: Int) : HomeUiState
}

// Search state lives in the SavedStateHandle: it survives Android killing the app in background.
@OptIn(SavedStateHandleSaveableApi::class)
// @JvmOverloads keeps the (Application, SavedStateHandle) constructor the default factory looks for.
class HomeViewModel @JvmOverloads constructor(
    application: Application,
    savedStateHandle: SavedStateHandle,
    private val torrentRepository: TorrentRepository = TorrentRepository()
) : AndroidViewModel(application) {

    var uiState: HomeUiState by mutableStateOf(HomeUiState.Loading)
        private set

    var searchQuery by savedStateHandle.saveable { mutableStateOf("") }
        private set

    var searchCategory by savedStateHandle.saveable { mutableStateOf("0_0") }
        private set

    var currentPage by savedStateHandle.saveable { mutableStateOf(1) }
        private set

    var searchUser by savedStateHandle.saveable { mutableStateOf<String?>(null) }
        private set

    var searchSort by savedStateHandle.saveable { mutableStateOf("id") }
        private set

    var searchOrder by savedStateHandle.saveable { mutableStateOf("desc") }
        private set

    // Nyaa's "f" query param: 0 = no filter, 1 = no remakes, 2 = trusted only.
    var searchFilter by savedStateHandle.saveable { mutableStateOf(0) }
        private set

    // Active index (Nyaa vs Sukebei). Driven from the saved preference by the Activity.
    var site by savedStateHandle.saveable { mutableStateOf(NyaaSite.NYAA) }
        private set

    private val repository = FavoriteRepository(application)

    val favoriteTorrents: StateFlow<List<FavoriteTorrent>> = repository.allFavorites
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val savedSearches = repository.allSavedSearches.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val releaseAlertsOn = ThemePreferences(application).releaseAlertsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = false
    )

    // Declared before init, whose first load it must keep track of.
    private var loadJob: Job? = null

    init {
        // Start on the saved site: loading Nyaa first, only for the Activity to switch to
        // Sukebei a moment later, would download a page for nothing.
        viewModelScope.launch {
            val preferences = ThemePreferences(application)
            if (preferences.sukebeiEnabledFlow.first()) site = preferences.siteFlow.first()
            // onSiteChanged may already have started the load while the preference was read.
            if (loadJob == null) loadTorrents()
        }
    }

    fun onSearch(
        query: String,
        category: String,
        sort: String = "id",
        order: String = "desc",
        filter: Int = 0,
        user: String? = null
    ) {
        // Nyaa accepts q and u together, so keywords and uploader can be combined.
        this.searchUser = user?.trim()?.ifBlank { null }
        this.searchQuery = query
        this.searchCategory = category
        this.searchSort = sort
        this.searchOrder = order
        this.searchFilter = filter
        this.currentPage = 1
        loadTorrents()
    }

    fun saveSearch(search: SavedSearch) {
        viewModelScope.launch {
            // New settings find other torrents: alerts start over, or old torrents would count as new.
            val old = repository.allSavedSearches.first().find { it.id == search.id }
            if (old != null && old.copy(label = search.label) != search) {
                ThemePreferences(getApplication()).clearLastSeenRelease(search.id)
            }
            repository.insertSavedSearch(search)
        }
    }

    fun toggleSearchAlerts(search: SavedSearch) {
        viewModelScope.launch { repository.setSearchAlerts(search, !search.alerts) }
    }

    fun deleteSavedSearch(search: SavedSearch) {
        viewModelScope.launch {
            repository.deleteSavedSearch(search)
        }
    }

    /** True when any filter/search/page is active, i.e. we're not on the plain recent index. */
    val isOnIndex: Boolean
        get() = searchQuery.isEmpty() && searchUser == null && searchCategory == "0_0" &&
                currentPage == 1 && searchSort == "id" && searchOrder == "desc" && searchFilter == 0

    /** Reset every filter back to the recent index. Reloads even if already there (acts as refresh). */
    fun resetToIndex() {
        onSearch("", "0_0")
    }

    /**
     * Switch the active index. The category taxonomies differ between Nyaa and Sukebei, so we
     * drop all filters and reload the fresh index for the new site. No-op if unchanged.
     */
    fun onSiteChanged(newSite: NyaaSite) {
        if (newSite == site) return
        site = newSite
        onSearch("", "0_0")
    }

    /** List everything [username] uploaded on [userSite]: accounts differ between the indexes. */
    fun onUserSearch(username: String, userSite: NyaaSite) {
        site = userSite
        onSearch("", "0_0", user = username)
    }

    /** Shows [id]'s results, newest first, and returns its site; null if the search was deleted. */
    suspend fun openSavedSearch(id: Int): NyaaSite? {
        val search = repository.allSavedSearches.first().find { it.id == id } ?: return null
        site = runCatching { NyaaSite.valueOf(search.site) }.getOrDefault(NyaaSite.NYAA)
        onSearch(search.query, search.category, "id", "desc", search.filter, search.user)
        return site
    }

    fun nextPage() {
        currentPage++
        loadTorrents()
    }

    fun previousPage() {
        if (currentPage > 1) {
            currentPage--
            loadTorrents()
        }
    }

    fun toggleFavorite(torrent: TorrentUI, isCurrentlyFavorite: Boolean) {
        viewModelScope.launch { repository.toggle(torrent, isCurrentlyFavorite) }
    }

    fun loadTorrents() {
        // Drop the previous load: a slow, outdated answer must not replace the newer list.
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            uiState = HomeUiState.Loading
            try {
                val items = torrentRepository.getTorrents(
                    query = searchQuery,
                    category = searchCategory,
                    page = currentPage,
                    user = searchUser,
                    sort = searchSort,
                    order = searchOrder,
                    filter = searchFilter,
                    site = site
                )
                // Keep the (empty) success state on out-of-range pages so the UI can offer
                // to step back instead of showing an error.
                uiState = HomeUiState.Success(items)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load torrents", e)
                // Nyaa answers 404 for an unknown uploader: that is a search without results.
                uiState = if (e.isNotFound()) HomeUiState.Success(emptyList()) else HomeUiState.Error(e.errorMessageRes())
            }
        }
    }

    private companion object {
        const val TAG = "HomeViewModel"
    }
}
