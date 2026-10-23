package com.kelsos.mbrc.core.data.library.artist

import androidx.paging.PagingData
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.kelsos.mbrc.core.common.settings.AlbumSortField
import com.kelsos.mbrc.core.common.settings.SortOrder
import com.kelsos.mbrc.core.data.library.album.Album
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "artist_group")
data class ArtistGroupEntity(
  @PrimaryKey @ColumnInfo(name = "group_key") val key: String,
  @ColumnInfo(name = "display_name") val displayName: String,
  @ColumnInfo(name = "sort_name") val sortName: String,
  @ColumnInfo(name = "artwork_artist") val artworkArtist: String
)

// Membership uses the original album identity. Sorting tags never become album
// identifiers, cover keys, playback metadata, or MusicBee lookup arguments.
@Entity(
  tableName = "artist_group_album",
  primaryKeys = ["group_key", "album_artist", "album"],
  indices = [Index("album_artist", "album", name = "artist_group_album_identity_idx")],
  foreignKeys = [
    ForeignKey(
      entity = ArtistGroupEntity::class,
      parentColumns = ["group_key"],
      childColumns = ["group_key"],
      onDelete = ForeignKey.CASCADE
    )
  ]
)
data class ArtistGroupAlbumEntity(
  @ColumnInfo(name = "group_key") val groupKey: String,
  @ColumnInfo(name = "album_artist") val albumArtist: String,
  val album: String
)

@Entity(
  tableName = "artist_group_alias",
  primaryKeys = ["group_key", "alias"],
  indices = [Index("alias", name = "artist_group_alias_name_idx")],
  foreignKeys = [
    ForeignKey(
      entity = ArtistGroupEntity::class,
      parentColumns = ["group_key"],
      childColumns = ["group_key"],
      onDelete = ForeignKey.CASCADE
    )
  ]
)
data class ArtistGroupAliasEntity(
  @ColumnInfo(name = "group_key") val groupKey: String,
  val alias: String
)

data class AlbumArtistSortSource(
  val albumArtist: String,
  val album: String,
  val sortAlbumArtist: String?
)

interface ArtistGroupingRepository {
  val available: Flow<Boolean>
  fun artists(term: String, order: SortOrder, genreId: Long? = null): Flow<List<Artist>>
  fun albums(key: String, field: AlbumSortField, order: SortOrder): Flow<PagingData<Album>>
  suspend fun resolveAlias(name: String): String?
  suspend fun rebuild()
}
