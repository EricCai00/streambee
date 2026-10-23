@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.kelsos.mbrc.feature.library.artists

import androidx.paging.PagingData
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.kelsos.mbrc.core.common.settings.ArtistSortField
import com.kelsos.mbrc.core.common.settings.ArtistSortPreference
import com.kelsos.mbrc.core.common.settings.LibrarySettings
import com.kelsos.mbrc.core.common.settings.SortOrder
import com.kelsos.mbrc.core.common.settings.SortPreference
import com.kelsos.mbrc.core.common.settings.TrackAction
import com.kelsos.mbrc.core.common.state.ConnectionStateFlow
import com.kelsos.mbrc.core.common.test.testDispatcher
import com.kelsos.mbrc.core.common.test.testDispatcherModule
import com.kelsos.mbrc.core.common.utilities.AppError
import com.kelsos.mbrc.core.common.utilities.Outcome
import com.kelsos.mbrc.core.data.library.artist.Artist
import com.kelsos.mbrc.core.data.library.artist.ArtistGroupingRepository
import com.kelsos.mbrc.core.data.library.artist.ArtistRepository
import com.kelsos.mbrc.core.queue.Queue
import com.kelsos.mbrc.feature.library.LibrarySearchModel
import com.kelsos.mbrc.feature.library.domain.LibrarySyncUseCase
import com.kelsos.mbrc.feature.library.queue.QueueHandler
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module
import org.koin.test.KoinTest
import org.koin.test.inject

@RunWith(AndroidJUnit4::class)
class BrowseArtistViewModelTest : KoinTest {
  private val searchTermFlow = MutableStateFlow("")
  private val shouldDisplayOnlyArtistsFlow = MutableStateFlow(false)

  private val testModule =
    module {
      single<ArtistRepository> { mockk(relaxed = true) }
      single<ArtistGroupingRepository> { mockk(relaxed = true) }
      single<LibrarySyncUseCase> { mockk(relaxed = true) }
      single<QueueHandler> { mockk(relaxed = true) }
      single<ConnectionStateFlow> { mockk(relaxed = true) }
      single<LibrarySearchModel> { mockk(relaxed = true) }
      single<LibrarySettings> { mockk(relaxed = true) }
      singleOf(::BrowseArtistViewModel)
    }

  private val viewModel: BrowseArtistViewModel by inject()
  private val repository: ArtistRepository by inject()
  private val librarySyncUseCase: LibrarySyncUseCase by inject()
  private val queueHandler: QueueHandler by inject()
  private val connectionStateFlow: ConnectionStateFlow by inject()
  private val searchModel: LibrarySearchModel by inject()
  private val librarySettings: LibrarySettings by inject()
  private val artistGroups: ArtistGroupingRepository by inject()

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
    startKoin {
      modules(listOf(testModule, testDispatcherModule))
    }

    // Setup default mocks
    every { searchModel.term } returns searchTermFlow
    every { librarySettings.shouldDisplayOnlyArtists } returns shouldDisplayOnlyArtistsFlow
    every { librarySettings.groupArtistsBySortAlbumArtistFlow } returns flowOf(false)
    every { repository.getAll() } returns flowOf(PagingData.empty())
    every { repository.getAll(any()) } returns flowOf(PagingData.empty())
    every { repository.getAlbumArtistsOnly(any()) } returns flowOf(PagingData.empty())
    every { repository.getAlbumArtistsOnlyList(any()) } returns flowOf(emptyList())
    every { repository.searchAlbumArtists(any(), any()) } returns flowOf(PagingData.empty())
    every { repository.searchAlbumArtistsList(any(), any()) } returns flowOf(emptyList())
    every { repository.search(any()) } returns flowOf(PagingData.empty())
    every { repository.search(any(), any()) } returns flowOf(PagingData.empty())
    every { librarySettings.libraryTrackDefaultActionFlow } returns flowOf(TrackAction.PlayNow)
    every { librarySettings.artistSortPreferenceFlow } returns flowOf(
      SortPreference(ArtistSortField.NAME, SortOrder.ASC)
    )
    coEvery { connectionStateFlow.isConnected } returns true
  }

  @After
  fun tearDown() {
    stopKoin()
    Dispatchers.resetMain()
  }

  @Test
  fun queueShouldEmitNetworkUnavailableWhenNotConnected() {
    runTest(testDispatcher) {
      // Given
      coEvery { connectionStateFlow.isConnected } returns false
      val artist = Artist(id = 1, artist = "Test Artist")

      // When & Then
      viewModel.events.test {
        viewModel.queue(Queue.Next, artist)
        testDispatcher.scheduler.advanceUntilIdle()

        val event = awaitItem()
        assertThat(event).isEqualTo(ArtistUiMessage.NetworkUnavailable)
      }

      // Verify queue handler is not called when not connected
      coVerify(exactly = 0) { queueHandler.queueArtist(any(), any()) }
    }
  }

  @Test
  fun queueShouldEmitQueueSuccessWhenConnectedAndQueueSucceeds() {
    runTest(testDispatcher) {
      // Given
      coEvery { connectionStateFlow.isConnected } returns true
      val artist = Artist(id = 1, artist = "Test Artist")
      val queueResult = Outcome.Success(15)
      coEvery { queueHandler.queueArtist(Queue.Next, "Test Artist") } returns queueResult

      // When & Then
      viewModel.events.test {
        viewModel.queue(Queue.Next, artist)
        testDispatcher.scheduler.advanceUntilIdle()

        val event = awaitItem()
        assertThat(event).isEqualTo(ArtistUiMessage.QueueSuccess(15))
      }

      // Verify queue handler was called
      coVerify(exactly = 1) { queueHandler.queueArtist(Queue.Next, "Test Artist") }
    }
  }

  @Test
  fun queueShouldEmitQueueFailedWhenConnectedButQueueFails() {
    runTest(testDispatcher) {
      // Given
      coEvery { connectionStateFlow.isConnected } returns true
      val artist = Artist(id = 1, artist = "Test Artist")
      val queueResult = Outcome.Failure(AppError.OperationFailed)
      coEvery { queueHandler.queueArtist(Queue.Next, "Test Artist") } returns queueResult

      // When & Then
      viewModel.events.test {
        viewModel.queue(Queue.Next, artist)
        testDispatcher.scheduler.advanceUntilIdle()

        val event = awaitItem()
        assertThat(event).isEqualTo(ArtistUiMessage.QueueFailed)
      }

      // Verify queue handler was called
      coVerify(exactly = 1) { queueHandler.queueArtist(Queue.Next, "Test Artist") }
    }
  }

  @Test
  fun queueShouldEmitOpenArtistAlbumsWhenQueueIsDefault() {
    runTest(testDispatcher) {
      // Given
      val artist = Artist(id = 1, artist = "Test Artist")

      // When & Then
      viewModel.events.test {
        viewModel.queue(Queue.Default, artist)
        testDispatcher.scheduler.advanceUntilIdle()

        val event = awaitItem()
        assertThat(event).isEqualTo(ArtistUiMessage.OpenArtistAlbums(artist))
      }

      // Verify queue handler is not called for default action
      coVerify(exactly = 0) { queueHandler.queueArtist(any(), any()) }
    }
  }

  @Test
  fun syncShouldEmitNetworkUnavailableWhenNotConnected() {
    runTest(testDispatcher) {
      // Given
      coEvery { connectionStateFlow.isConnected } returns false

      // When & Then
      viewModel.events.test {
        viewModel.sync()
        testDispatcher.scheduler.advanceUntilIdle()

        val event = awaitItem()
        assertThat(event).isEqualTo(ArtistUiMessage.NetworkUnavailable)
      }

      // Verify sync use case is not called when not connected
      coVerify(exactly = 0) { librarySyncUseCase.sync() }
    }
  }

  @Test
  fun syncShouldCallSyncUseCaseWhenConnected() {
    runTest(testDispatcher) {
      // Given
      coEvery { connectionStateFlow.isConnected } returns true

      // When & Then
      viewModel.events.test {
        viewModel.sync()
        testDispatcher.scheduler.advanceUntilIdle()

        // Should not emit any events for successful sync
        expectNoEvents()
      }

      // Verify sync use case was called
      coVerify(exactly = 1) { librarySyncUseCase.sync() }
    }
  }

  @Test
  fun networkCheckIsPerformedAtStartOfQueueOperation() {
    runTest(testDispatcher) {
      // Given - connection starts as true, then becomes false
      coEvery { connectionStateFlow.isConnected } returns true andThen false
      val artist = Artist(id = 1, artist = "Test Artist")
      val queueResult = Outcome.Success(8)
      coEvery { queueHandler.queueArtist(any(), any()) } returns queueResult

      // When & Then - First call should succeed, second should fail
      viewModel.events.test {
        viewModel.queue(Queue.Next, artist) // Should succeed (first call)
        testDispatcher.scheduler.advanceUntilIdle()

        val firstEvent = awaitItem()
        assertThat(firstEvent).isEqualTo(ArtistUiMessage.QueueSuccess(8))

        viewModel.queue(Queue.Next, artist) // Should fail (second call)
        testDispatcher.scheduler.advanceUntilIdle()

        val secondEvent = awaitItem()
        assertThat(secondEvent).isEqualTo(ArtistUiMessage.NetworkUnavailable)
      }

      // Verify queue handler was only called once (when connected)
      coVerify(exactly = 1) { queueHandler.queueArtist(any(), any()) }
    }
  }

  @Test
  fun networkCheckIsPerformedAtStartOfSyncOperation() {
    runTest(testDispatcher) {
      // Given - connection starts as true, then becomes false
      coEvery { connectionStateFlow.isConnected } returns true andThen false

      // When & Then - First call should succeed, second should fail
      viewModel.events.test {
        viewModel.sync() // Should succeed (first call)
        testDispatcher.scheduler.advanceUntilIdle()

        // No events expected for successful sync
        expectNoEvents()

        viewModel.sync() // Should fail (second call)
        testDispatcher.scheduler.advanceUntilIdle()

        val event = awaitItem()
        assertThat(event).isEqualTo(ArtistUiMessage.NetworkUnavailable)
      }

      // Verify sync use case was only called once (when connected)
      coVerify(exactly = 1) { librarySyncUseCase.sync() }
    }
  }

  @Test
  fun sortPreferenceShouldEmitInitialValue() {
    runTest(testDispatcher) {
      viewModel.sortPreference.test {
        val initial = awaitItem()
        assertThat(initial).isEqualTo(
          ArtistSortPreference(ArtistSortField.NAME, SortOrder.ASC)
        )
        cancelAndIgnoreRemainingEvents()
      }
    }
  }

  @Test
  fun updateSortPreferenceShouldCallLibrarySettings() {
    runTest(testDispatcher) {
      // Given
      val newPreference = ArtistSortPreference(ArtistSortField.NAME, SortOrder.DESC)
      coEvery { librarySettings.setArtistSortPreference(any()) } returns Unit

      // When
      viewModel.updateSortPreference(newPreference)
      testDispatcher.scheduler.advanceUntilIdle()

      // Then
      coVerify(exactly = 1) { librarySettings.setArtistSortPreference(newPreference) }
    }
  }

  @Test
  fun `switching grouping on and off restores the original browse and search results`() =
    runTest(testDispatcher) {
      val enabled = MutableStateFlow(false)
      val original = listOf(Artist("D.A.D", 1), Artist("D-A-D", 2))
      val grouped = listOf(Artist("D-A-D", 0, groupKey = "D-A-D"))
      every { librarySettings.groupArtistsBySortAlbumArtistFlow } returns enabled
      every { artistGroups.available } returns flowOf(true)
      every { artistGroups.artists(any(), any(), null) } returns flowOf(grouped)
      every { repository.getAlbumArtistsOnlyList(any()) } returns flowOf(original)
      every { repository.searchAlbumArtistsList(any(), any()) } returns flowOf(original.take(1))
      val model = viewModel
      testDispatcher.scheduler.advanceUntilIdle()
      assertThat(model.artists.value).isEqualTo(original)
      enabled.value = true
      testDispatcher.scheduler.advanceUntilIdle()
      assertThat(model.artists.value).isEqualTo(grouped)
      searchTermFlow.value = "D.A.D"
      testDispatcher.scheduler.advanceUntilIdle()
      assertThat(model.artists.value).isEqualTo(grouped)
      enabled.value = false
      testDispatcher.scheduler.advanceUntilIdle()
      assertThat(model.artists.value).isEqualTo(original.take(1))
    }

  @Test
  fun `enabling grouping before a supported sync keeps legacy results`() = runTest(testDispatcher) {
    val original = listOf(Artist("Original", 1))
    every { librarySettings.groupArtistsBySortAlbumArtistFlow } returns flowOf(true)
    every { artistGroups.available } returns flowOf(false)
    every { repository.getAlbumArtistsOnlyList(any()) } returns flowOf(original)
    val model = viewModel
    testDispatcher.scheduler.advanceUntilIdle()
    assertThat(model.artists.value).isEqualTo(original)
  }

  @Test
  fun `group queue uses the group key even when the display name differs`() =
    runTest(testDispatcher) {
      val artist = Artist("David Bowie", 0, groupKey = "Bowie, David")
      coEvery { queueHandler.queueArtistGroup(Queue.Now, "Bowie, David") } returns
        Outcome.Success(3)
      viewModel.events.test {
        viewModel.queue(Queue.Now, artist)
        assertThat(awaitItem()).isEqualTo(ArtistUiMessage.QueueSuccess(3))
      }
      coVerify(exactly = 1) { queueHandler.queueArtistGroup(Queue.Now, "Bowie, David") }
      coVerify(exactly = 0) { queueHandler.queueArtist(any(), any()) }
    }
}
