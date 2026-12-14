package com.kelsos.mbrc.feature.playback.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kelsos.mbrc.core.common.playback.LocalPlaybackController
import com.kelsos.mbrc.core.common.state.AppStatePublisher
import com.kelsos.mbrc.core.networking.protocol.actions.UserAction
import com.kelsos.mbrc.core.networking.protocol.base.Protocol
import com.kelsos.mbrc.core.networking.protocol.usecases.UserActionUseCase
import com.kelsos.mbrc.core.networking.protocol.usecases.performUserAction
import com.kelsos.mbrc.feature.settings.domain.SettingsManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RatingDialogViewModel(
  private val userActionUseCase: UserActionUseCase,
  private val appState: AppStatePublisher,
  settingsManager: SettingsManager,
  private val localPlaybackController: LocalPlaybackController
) : ViewModel() {
  val rating: Flow<Float?> = appState.playingTrackRating.map { it.rating }.distinctUntilChanged()

  val halfStarEnabled: StateFlow<Boolean> = settingsManager.halfStarRatingFlow
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

  init {
    viewModelScope.launch {
      if (!localPlaybackController.hasLocalPlayback) {
        userActionUseCase.perform(UserAction.create(Protocol.NowPlayingRating))
      }
    }
  }

  /**
   * Changes the rating for the current track.
   * @param rating The new rating: null = clear (send empty string), 0 = bomb, 0.5-5.0 = stars
   */
  fun changeRating(
    rating: Float?,
    displayedTrackPath: String = appState.playingTrack.value.path,
    onSaveResult: (Boolean) -> Unit = {}
  ) {
    val localPath = localPlaybackController.currentTrackPath
    viewModelScope.launch {
      if (localPath != null) {
        if (localPath == displayedTrackPath) {
          onSaveResult(localPlaybackController.setTrackRating(localPath, rating))
        }
        return@launch
      }
      if (localPlaybackController.hasLocalPlayback ||
        appState.playingTrack.value.path != displayedTrackPath
      ) return@launch

      appState.updateTrackRating(appState.playingTrackRating.value.copy(rating = rating))
      val payload: Any = rating ?: ""
      userActionUseCase.performUserAction(Protocol.NowPlayingRating, payload)
    }
  }
}
