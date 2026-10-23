package com.kelsos.mbrc.core.data.library.artist

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import com.kelsos.mbrc.core.data.library.album.AlbumBrowseRow
import kotlinx.coroutines.flow.Flow

@Dao
abstract class ArtistGroupingDao {
  @Query("SELECT EXISTS(SELECT 1 FROM artist_group)")
  abstract fun available(): Flow<Boolean>

  @Query(
    """
    SELECT DISTINCT album.artist AS albumArtist, album.album,
      track.sort_album_artist AS sortAlbumArtist
    FROM album LEFT JOIN track
      ON track.album_artist = album.artist AND track.album = album.album
  """
  )
  abstract fun sources(): List<AlbumArtistSortSource>

  @Query(
    """
    SELECT g.* FROM artist_group g
    WHERE (:term = '' OR g.display_name LIKE '%' || :term || '%'
      OR g.group_key LIKE '%' || :term || '%'
      OR g.group_key IN (
        SELECT group_key FROM artist_group_alias WHERE alias LIKE '%' || :term || '%'
      ))
    AND (:genreId IS NULL OR g.group_key IN (
      SELECT m.group_key FROM track
      INNER JOIN genre ON genre.genre = track.genre
      INNER JOIN artist_group_album m
        ON m.album_artist = track.album_artist AND m.album = track.album
      WHERE genre.id = :genreId
    ))
    ORDER BY
      CASE WHEN :descending = 0 THEN g.sort_name END COLLATE NOCASE ASC,
      CASE WHEN :descending = 1 THEN g.sort_name END COLLATE NOCASE DESC,
      g.group_key ASC
  """
  )
  abstract fun artists(
    term: String,
    descending: Boolean,
    genreId: Long?
  ): Flow<List<ArtistGroupEntity>>

  @Query(
    """
    SELECT album.artist, album.album, album.cover, album.date_added, album.id,
      COALESCE(MAX(NULLIF(track.sortable_year, '')), '') AS year
    FROM artist_group_album m
    INNER JOIN album ON album.artist = m.album_artist AND album.album = m.album
    INNER JOIN track ON track.album_artist = album.artist AND track.album = album.album
    WHERE m.group_key = :key
    GROUP BY album.id
    ORDER BY
      CASE WHEN :field = 'year' AND MAX(NULLIF(track.sortable_year, '')) IS NULL THEN 1 ELSE 0 END,
      CASE WHEN :field = 'year' AND :descending = 0 THEN MAX(NULLIF(track.sortable_year, '')) END ASC,
      CASE WHEN :field = 'year' AND :descending = 1 THEN MAX(NULLIF(track.sortable_year, '')) END DESC,
      CASE WHEN :field = 'name' AND :descending = 0 THEN album.album END COLLATE NOCASE ASC,
      CASE WHEN :field = 'name' AND :descending = 1 THEN album.album END COLLATE NOCASE DESC,
      CASE WHEN :field = 'artist' AND :descending = 0 THEN
        CASE WHEN LOWER(album.artist) LIKE 'the %' THEN SUBSTR(album.artist, 5) ELSE album.artist END
      END COLLATE NOCASE ASC,
      CASE WHEN :field = 'artist' AND :descending = 1 THEN
        CASE WHEN LOWER(album.artist) LIKE 'the %' THEN SUBSTR(album.artist, 5) ELSE album.artist END
      END COLLATE NOCASE DESC,
      album.album COLLATE NOCASE ASC, album.artist COLLATE NOCASE ASC, album.id ASC
  """
  )
  abstract fun albums(
    key: String,
    field: String,
    descending: Boolean
  ): PagingSource<Int, AlbumBrowseRow>

  @Query("SELECT group_key FROM artist_group_alias WHERE alias = :name ORDER BY group_key LIMIT 2")
  abstract fun groupsForAlias(name: String): List<String>

  @Query("DELETE FROM artist_group")
  protected abstract fun clear()

  @Insert
  protected abstract fun insertGroups(groups: List<ArtistGroupEntity>)

  @Insert
  protected abstract fun insertAlbums(albums: List<ArtistGroupAlbumEntity>)

  @Insert
  protected abstract fun insertAliases(aliases: List<ArtistGroupAliasEntity>)

  @Transaction
  open fun replace(
    groups: List<ArtistGroupEntity>,
    albums: List<ArtistGroupAlbumEntity>,
    aliases: List<ArtistGroupAliasEntity>
  ) {
    clear()
    insertGroups(groups)
    insertAlbums(albums)
    insertAliases(aliases)
  }
}
