package com.kelsos.mbrc.core.common.settings

import kotlinx.coroutines.flow.Flow

/**
 * Subset of settings relevant to the library feature.
 * Implemented by SettingsManager in the app module.
 */
interface LibrarySettings {
  val enabledLibraryViewsFlow: Flow<Set<LibraryView>>
  val shouldDisplayOnlyArtists: Flow<Boolean>
  val groupArtistsBySortAlbumArtistFlow: Flow<Boolean>
  val libraryTrackDefaultActionFlow: Flow<TrackAction>
  val indexedLibraryScrollbarFlow: Flow<Boolean>
  val albumListPlayButtonFlow: Flow<Boolean>
  val albumGridPlayButtonFlow: Flow<Boolean>
  suspend fun setLibraryViewEnabled(view: LibraryView, enabled: Boolean)
  suspend fun setShouldDisplayOnlyAlbumArtist(onlyAlbumArtist: Boolean)
  suspend fun setGroupArtistsBySortAlbumArtist(enabled: Boolean)
  suspend fun setIndexedLibraryScrollbar(enabled: Boolean)
  suspend fun setAlbumListPlayButton(enabled: Boolean)
  suspend fun setAlbumGridPlayButton(enabled: Boolean)

  // Library sorting preferences
  val genreSortPreferenceFlow: Flow<GenreSortPreference>
  val artistSortPreferenceFlow: Flow<ArtistSortPreference>
  val albumSortPreferenceFlow: Flow<AlbumSortPreference>
  val trackSortPreferenceFlow: Flow<TrackSortPreference>
  val genreArtistsSortPreferenceFlow: Flow<ArtistSortPreference>
  val artistAlbumsSortPreferenceFlow: Flow<AlbumSortPreference>

  suspend fun setGenreSortPreference(preference: GenreSortPreference)
  suspend fun setArtistSortPreference(preference: ArtistSortPreference)
  suspend fun setAlbumSortPreference(preference: AlbumSortPreference)
  suspend fun setTrackSortPreference(preference: TrackSortPreference)
  suspend fun setGenreArtistsSortPreference(preference: ArtistSortPreference)
  suspend fun setArtistAlbumsSortPreference(preference: AlbumSortPreference)

  // Album view mode
  val albumViewModeFlow: Flow<AlbumViewMode>
  suspend fun setAlbumViewMode(mode: AlbumViewMode)
}
