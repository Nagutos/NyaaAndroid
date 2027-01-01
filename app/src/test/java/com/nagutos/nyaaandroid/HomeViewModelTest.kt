package com.nagutos.nyaaandroid

import android.app.Application
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import com.nagutos.nyaaandroid.data.local.entity.SavedSearch
import com.nagutos.nyaaandroid.data.repository.FavoriteRepository
import com.nagutos.nyaaandroid.data.repository.TorrentRepository
import com.nagutos.nyaaandroid.model.NyaaSite
import com.nagutos.nyaaandroid.network.NyaaApiService
import com.nagutos.nyaaandroid.ui.screens.home.HomeUiState
import com.nagutos.nyaaandroid.ui.screens.home.HomeViewModel
import com.nagutos.nyaaandroid.utils.ThemePreferences
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import retrofit2.HttpException
import retrofit2.Response

/** Nyaa answers each request only when the test says so, to replay slow and out-of-order loads. */
private class FakeNyaa : NyaaApiService {
    class Request(val url: String, val answer: CompletableDeferred<String>)

    val requests = Channel<Request>(Channel.UNLIMITED)

    override suspend fun getHtml(url: String): ResponseBody {
        val answer = CompletableDeferred<String>()
        requests.send(Request(url, answer))
        return answer.await().toResponseBody()
    }
}

/** A result page with one torrent, whose title is [title]. */
private fun page(title: String) = """
    <table class="torrent-list"><tbody><tr class="default">
      <td><a href="/?c=1_2" title="Anime - English-translated"></a></td>
      <td colspan="2"><a href="/view/${title.hashCode() and 0xffff}">$title</a></td>
      <td></td><td>1 GiB</td><td data-timestamp="1597927415">x</td><td>1</td><td>0</td><td>0</td>
    </tr></tbody></table>
"""

private fun notFound() = HttpException(Response.error<Any>(404, "".toResponseBody()))

@RunWith(RobolectricTestRunner::class)
class HomeViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val api = FakeNyaa()
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val preferences = ThemePreferences(app)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun newViewModel(sukebeiEnabled: Boolean = false, site: NyaaSite = NyaaSite.NYAA): HomeViewModel {
        // DataStore outlives a test: set every preference the view model reads.
        preferences.setSukebeiEnabled(sukebeiEnabled)
        preferences.setSite(site)
        return HomeViewModel(app, SavedStateHandle(), TorrentRepository(api, dispatcher))
    }

    private fun HomeViewModel.titles() = (uiState as HomeUiState.Success).torrents.map { it.title }

    @Test
    fun `a slow older search cannot replace a newer one`() = runTest(dispatcher) {
        val vm = newViewModel()
        api.requests.receive().answer.complete(page("index"))

        vm.onSearch("old", "0_0")
        val old = api.requests.receive()
        vm.onSearch("new", "0_0")
        val new = api.requests.receive()

        new.answer.complete(page("new results"))
        old.answer.complete(page("old results"))
        advanceUntilIdle()

        assertEquals(listOf("new results"), vm.titles())
    }

    @Test
    fun `an unknown uploader shows no results instead of an error`() = runTest(dispatcher) {
        val vm = newViewModel()
        api.requests.receive().answer.complete(page("index"))

        vm.onSearch("", "0_0", user = "nobody")
        api.requests.receive().answer.completeExceptionally(notFound())
        advanceUntilIdle()

        assertEquals(emptyList<String>(), vm.titles())
    }

    @Test
    fun `starts on the saved Sukebei index without loading Nyaa first`() = runTest(dispatcher) {
        newViewModel(sukebeiEnabled = true, site = NyaaSite.SUKEBEI)

        assertTrue(api.requests.receive().url.startsWith("https://sukebei.nyaa.si/"))
        advanceUntilIdle()
        assertTrue("no second load", api.requests.tryReceive().isFailure)
    }

    @Test
    fun `ignores a saved Sukebei index once Sukebei is turned off`() = runTest(dispatcher) {
        newViewModel(sukebeiEnabled = false, site = NyaaSite.SUKEBEI)

        assertTrue(api.requests.receive().url.startsWith("https://nyaa.si/"))
    }

    @Test
    fun `pages forward and back, never before page 1`() = runTest(dispatcher) {
        val vm = newViewModel()
        api.requests.receive().answer.complete(page("index"))

        vm.previousPage()
        advanceUntilIdle()
        assertTrue("no load before page 1", api.requests.tryReceive().isFailure)

        vm.nextPage()
        assertTrue(api.requests.receive().url.contains("p=2"))
        vm.previousPage()
        assertTrue(api.requests.receive().url.contains("p=1"))
    }

    @Test
    fun `an alert opens its saved search, newest first, on its site`() = runTest(dispatcher) {
        val vm = newViewModel(sukebeiEnabled = true)
        api.requests.receive().answer.complete(page("index"))
        val repository = FavoriteRepository(app)
        repository.insertSavedSearch(SavedSearch(label = "alert", query = "show", category = "1_2", sort = "seeders", order = "asc", site = "SUKEBEI"))
        val id = repository.allSavedSearches.first().single { it.label == "alert" }.id

        assertEquals(NyaaSite.SUKEBEI, vm.openSavedSearch(id))
        val url = api.requests.receive().url
        assertTrue(url, url.startsWith("https://sukebei.nyaa.si/") && "q=show" in url && "s=id" in url && "o=desc" in url)
        assertEquals(null, vm.openSavedSearch(-1)) // deleted since the alert
    }

    @Test
    fun `replacing a saved search starts its alerts over, renaming it does not`() = runTest(dispatcher) {
        val vm = newViewModel()
        api.requests.receive().answer.complete(page("index"))
        val repository = FavoriteRepository(app)
        repository.insertSavedSearch(SavedSearch(label = "rare", query = "rare show", category = "0_0"))
        val saved = repository.allSavedSearches.first().single { it.label == "rare" }
        preferences.setLastSeenRelease(saved.id, 42)

        val renamed = saved.copy(label = "renamed")
        vm.saveSearch(renamed)
        repository.allSavedSearches.first { searches -> renamed in searches }
        assertEquals(42L, preferences.lastSeenRelease(saved.id))

        val replaced = renamed.copy(query = "popular show")
        vm.saveSearch(replaced)
        repository.allSavedSearches.first { searches -> replaced in searches }
        assertEquals(null, preferences.lastSeenRelease(saved.id))
    }
}
