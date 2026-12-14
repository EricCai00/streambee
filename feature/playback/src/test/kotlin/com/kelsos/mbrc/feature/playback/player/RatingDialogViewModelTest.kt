package com.kelsos.mbrc.feature.playback.player

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.kelsos.mbrc.core.common.playback.LocalPlaybackController
import com.kelsos.mbrc.core.common.state.AppState
import com.kelsos.mbrc.core.common.state.AppStatePublisher
import com.kelsos.mbrc.core.common.state.BasicTrackInfo
import com.kelsos.mbrc.core.common.state.LfmRating
import com.kelsos.mbrc.core.common.state.TrackRating
import com.kelsos.mbrc.core.common.test.testDispatcher
import com.kelsos.mbrc.core.common.test.testDispatcherModule
import com.kelsos.mbrc.core.networking.protocol.base.Protocol
import com.kelsos.mbrc.core.networking.protocol.usecases.UserActionUseCase
import com.kelsos.mbrc.feature.settings.domain.SettingsManager
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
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

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class RatingDialogViewModelTest : KoinTest {

  private val appState = AppState()
  private val halfStarRatingFlow = MutableStateFlow(false)
  private val localPlaybackController: LocalPlaybackController = mockk(relaxed = true) {
    every { currentTrackPath } returns null
  }

  private val testModule = module {
    single<AppStatePublisher> { appState }
    single<LocalPlaybackController> { localPlaybackController }
    single<UserActionUseCase> { mockk(relaxed = true) }
    single<SettingsManager> {
      mockk(relaxed = true) {
        every { halfStarRatingFlow } returns this@RatingDialogViewModelTest.halfStarRatingFlow
      }
    }
    singleOf(::RatingDialogViewModel)
  }

  private val viewModel: RatingDialogViewModel by inject()
  private val userActionUseCase: UserActionUseCase by inject()

  @Before
  fun setUp() {
    startKoin {
      modules(listOf(testModule, testDispatcherModule))
    }
  }

  @After
  fun tearDown() {
    stopKoin()
  }

  @Test
  fun `initial rating should be null`() = runTest(testDispatcher) {
    viewModel.rating.test {
      assertThat(awaitItem()).isNull()
    }
  }

  @Test
  fun `rating should update when app state emits new track rating`() = runTest(testDispatcher) {
    viewModel.rating.test {
      assertThat(awaitItem()).isNull()

      appState.updateTrackRating(TrackRating(rating = 3.5f))
      assertThat(awaitItem()).isEqualTo(3.5f)

      appState.updateTrackRating(TrackRating(rating = 5.0f))
      assertThat(awaitItem()).isEqualTo(5.0f)
    }
  }

  @Test
  fun `rating should reflect bomb rating from app state`() = runTest(testDispatcher) {
    viewModel.rating.test {
      assertThat(awaitItem()).isNull()

      appState.updateTrackRating(TrackRating(rating = 0f))
      assertThat(awaitItem()).isEqualTo(0f)
    }
  }

  @Test
  fun `halfStarEnabled should reflect settings manager flow`() = runTest(testDispatcher) {
    viewModel.halfStarEnabled.test {
      assertThat(awaitItem()).isFalse()

      halfStarRatingFlow.emit(true)
      assertThat(awaitItem()).isTrue()

      halfStarRatingFlow.emit(false)
      assertThat(awaitItem()).isFalse()
    }
  }

  @Test
  fun `changeRating should update local rating state`() = runTest(testDispatcher) {
    viewModel.rating.test {
      assertThat(awaitItem()).isNull()

      viewModel.changeRating(4.0f)
      assertThat(awaitItem()).isEqualTo(4.0f)
    }
  }

  @Test
  fun `changeRating should send user action with numeric rating`() = runTest(testDispatcher) {
    viewModel.changeRating(3.5f)
    advanceUntilIdle()

    coVerify {
      userActionUseCase.perform(
        match {
          it.protocol == Protocol.NowPlayingRating && it.data == 3.5f
        }
      )
    }
  }

  @Test
  fun `changeRating with null should send user action with empty string`() =
    runTest(testDispatcher) {
      viewModel.changeRating(null)
      advanceUntilIdle()

      coVerify {
        userActionUseCase.perform(
          match {
            it.protocol == Protocol.NowPlayingRating && it.data == ""
          }
        )
      }
    }

  @Test
  fun `changeRating with zero (bomb) should send user action with zero`() =
    runTest(testDispatcher) {
      viewModel.changeRating(0f)
      advanceUntilIdle()

      coVerify {
        userActionUseCase.perform(
          match {
            it.protocol == Protocol.NowPlayingRating && it.data == 0f
          }
        )
      }
    }

  @Test
  fun `rating changes should be distinct until changed`() = runTest(testDispatcher) {
    viewModel.rating.test {
      assertThat(awaitItem()).isNull()

      // Emit same rating multiple times - should only receive once
      appState.updateTrackRating(TrackRating(rating = 3.0f))
      assertThat(awaitItem()).isEqualTo(3.0f)

      // Same rating value should not emit again
      appState.updateTrackRating(TrackRating(rating = 3.0f, lfmRating = LfmRating.Loved))
      expectNoEvents()

      // Different rating should emit
      appState.updateTrackRating(TrackRating(rating = 4.0f))
      assertThat(awaitItem()).isEqualTo(4.0f)
    }
  }

  @Test
  fun `changeRating with half star values should work correctly`() = runTest(testDispatcher) {
    viewModel.rating.test {
      assertThat(awaitItem()).isNull()

      viewModel.changeRating(0.5f)
      assertThat(awaitItem()).isEqualTo(0.5f)

      viewModel.changeRating(2.5f)
      assertThat(awaitItem()).isEqualTo(2.5f)

      viewModel.changeRating(4.5f)
      assertThat(awaitItem()).isEqualTo(4.5f)
    }
  }

  @Test
  fun `viewModel should request current rating on init`() = runTest(testDispatcher) {
    // Create mocks directly to verify init behavior
    val mockUserActionUseCase: UserActionUseCase = mockk(relaxed = true)
    val mockSettingsManager: SettingsManager = mockk(relaxed = true) {
      every { halfStarRatingFlow } returns MutableStateFlow(false)
    }

    // Create ViewModel - this triggers init block
    RatingDialogViewModel(mockUserActionUseCase, appState, mockSettingsManager, localPlaybackController)
    advanceUntilIdle()

    // Verify that init requested the current rating
    coVerify {
      mockUserActionUseCase.perform(
        match {
          it.protocol == Protocol.NowPlayingRating && it.data == true
        }
      )
    }
  }

  @Test
  fun `phone ratings target the selected path and follow confirmed track state`() = runTest(testDispatcher) {
    val trackPath = "D:/Music/phone-track.flac"
    appState.updatePlayingTrack(BasicTrackInfo(path = trackPath))
    every { localPlaybackController.hasLocalPlayback } returns true
    every { localPlaybackController.currentTrackPath } returns trackPath
    coEvery { localPlaybackController.setTrackRating(trackPath, 4f) } returns true
    coEvery { localPlaybackController.setTrackRating(trackPath, null) } returns false

    viewModel.rating.test {
      assertThat(awaitItem()).isNull()
      viewModel.changeRating(4f)
      advanceUntilIdle()
      expectNoEvents()
      coVerify { localPlaybackController.setTrackRating(trackPath, 4f) }
      coVerify(exactly = 0) { userActionUseCase.perform(any()) }

      appState.updateTrackRating(TrackRating(rating = 4f))
      assertThat(awaitItem()).isEqualTo(4f)

      var saved = true
      viewModel.changeRating(null) { saved = it }
      advanceUntilIdle()
      assertThat(saved).isFalse()
      expectNoEvents()

      viewModel.changeRating(1f, "D:/Music/previous-track.flac")
      advanceUntilIdle()
      coVerify(exactly = 0) { localPlaybackController.setTrackRating(any(), 1f) }
      coVerify(exactly = 0) { userActionUseCase.perform(any()) }

      appState.updateTrackRating(TrackRating())
      assertThat(awaitItem()).isNull()
      appState.updateTrackRating(TrackRating(rating = 2.5f))
      assertThat(awaitItem()).isEqualTo(2.5f)
    }
  }
}
