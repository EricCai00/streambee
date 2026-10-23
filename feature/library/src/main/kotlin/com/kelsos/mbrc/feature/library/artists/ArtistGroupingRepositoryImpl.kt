package com.kelsos.mbrc.feature.library.artists

import androidx.paging.PagingData
import com.kelsos.mbrc.core.common.settings.AlbumSortField
import com.kelsos.mbrc.core.common.settings.SortOrder
import com.kelsos.mbrc.core.common.utilities.coroutines.AppCoroutineDispatchers
import com.kelsos.mbrc.core.data.library.album.Album
import com.kelsos.mbrc.core.data.library.artist.Artist
import com.kelsos.mbrc.core.data.library.artist.ArtistGroupingDao
import com.kelsos.mbrc.core.data.library.artist.ArtistGroupingRepository
import com.kelsos.mbrc.core.data.paged
import com.kelsos.mbrc.feature.library.albums.toAlbum
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import timber.log.Timber

class ArtistGroupingRepositoryImpl(
  private val dao: ArtistGroupingDao,
  private val dispatchers: AppCoroutineDispatchers
) : ArtistGroupingRepository {
  override val available: Flow<Boolean> = dao.available().distinctUntilChanged()

  override fun artists(term: String, order: SortOrder, genreId: Long?): Flow<List<Artist>> =
    dao.artists(term, order == SortOrder.DESC, genreId).map { groups ->
      groups.map { group ->
        Artist(
          artist = group.displayName,
          id = 0,
          groupKey = group.key,
          sortName = group.sortName,
          artworkArtist = group.artworkArtist
        )
      }
    }

  override fun albums(
    key: String,
    field: AlbumSortField,
    order: SortOrder
  ): Flow<PagingData<Album>> =
    paged({ dao.albums(key, field.value, order == SortOrder.DESC) }) { it.toAlbum() }

  override suspend fun resolveAlias(name: String): String? = withContext(dispatchers.database) {
    // A name may belong to several groups. Keep the original filter if ambiguous.
    dao.groupsForAlias(name).singleOrNull()
  }

  override suspend fun rebuild() = withContext(dispatchers.database) {
    val index = buildArtistGroupingIndex(dao.sources())
    dao.replace(index.groups, index.albums, index.aliases)
    if (index.conflictingAlbums > 0) {
      Timber.w(
        "Sort Album Artist conflicts in %d albums; using original album artists",
        index.conflictingAlbums
      )
    }
  }
}
