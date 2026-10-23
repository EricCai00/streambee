package com.kelsos.mbrc.feature.library.albums

import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.kelsos.mbrc.core.common.settings.AlbumSortPreference
import com.kelsos.mbrc.core.common.settings.AlbumViewMode
import com.kelsos.mbrc.core.common.settings.LibrarySettings
import com.kelsos.mbrc.core.common.state.ConnectionStateFlow
import com.kelsos.mbrc.core.data.library.album.Album
import com.kelsos.mbrc.core.data.library.album.AlbumRepository
import com.kelsos.mbrc.core.data.library.artist.ArtistGroupingRepository
import com.kelsos.mbrc.feature.library.queue.QueueHandler
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ArtistAlbumsViewModel(
  private val repository: AlbumRepository,
  queueHandler: QueueHandler,
  private val librarySettings: LibrarySettings,
  connectionStateFlow: ConnectionStateFlow,
  private val artistGroups: ArtistGroupingRepository
) : BaseAlbumViewModel(queueHandler, librarySettings, connectionStateFlow) {
  private data class ArtistFilter(val name: String, val groupKey: String?)
  private val artistFilter: MutableSharedFlow<ArtistFilter> = MutableSharedFlow(replay = 1)

  private val grouped = librarySettings.groupArtistsBySortAlbumArtistFlow.flatMapLatest { enabled ->
    if (enabled) artistGroups.available else flowOf(false)
  }

  val sortPreference: Flow<AlbumSortPreference> = librarySettings.albumSortPreferenceFlow
  val albumViewMode: Flow<AlbumViewMode> = librarySettings.albumViewModeFlow

  override val albums: Flow<PagingData<Album>> =
    combine(artistFilter, sortPreference, grouped) { artist, sort, useGroups ->
      Triple(artist, sort, useGroups)
    }.flatMapLatest { (artist, sort, useGroups) ->
      // An explicitly opened group retains its identity if settings are changed
      // while its page is on the back stack. Legacy name routes stay untouched
      // when the setting is off, and ambiguous aliases retain the original filter.
      val key = artist.groupKey ?: if (useGroups) artistGroups.resolveAlias(artist.name) else null
      if (key != null) {
        artistGroups.albums(key, sort.field, sort.order)
      } else {
        repository.getAlbumsByArtist(artist.name, sort.field, sort.order)
      }
    }.cachedIn(viewModelScope)

  fun load(artist: String, groupKey: String? = null) {
    viewModelScope.launch {
      artistFilter.emit(ArtistFilter(artist, groupKey))
    }
  }

  fun updateSortPreference(preference: AlbumSortPreference) {
    viewModelScope.launch {
      librarySettings.setAlbumSortPreference(preference)
    }
  }

  fun toggleViewMode() {
    viewModelScope.launch {
      val current = librarySettings.albumViewModeFlow.first()
      val next = when (current) {
        AlbumViewMode.AUTO -> AlbumViewMode.LIST
        AlbumViewMode.LIST -> AlbumViewMode.GRID
        AlbumViewMode.GRID -> AlbumViewMode.LIST
      }
      librarySettings.setAlbumViewMode(next)
    }
  }
}
