package com.kelsos.mbrc.core.data.library.artist

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

// Split each distinct source value once, then use artist_artist_idx for membership.
// An instr join between artist and album/track scans every pair in a large library.
private const val ALBUM_ARTIST_VALUES = """
  WITH RECURSIVE artist_values(value) AS (
    SELECT DISTINCT artist FROM album
  ),
"""

private const val GENRE_ARTIST_VALUES = """
  WITH RECURSIVE artist_values(value) AS (
    SELECT DISTINCT track.album_artist
    FROM track INNER JOIN genre ON genre.genre = track.genre
    WHERE genre.id = :genreId
  ),
"""

private const val SELECT_MATCHING_ARTISTS = """
  artist_names(name, remaining) AS (
    SELECT '', value || ';' FROM artist_values
    UNION ALL
    SELECT trim(substr(remaining, 1, instr(remaining, ';') - 1)),
      substr(remaining, instr(remaining, ';') + 1)
    FROM artist_names
    WHERE remaining <> ''
  )
  SELECT artist.id, artist.artist, artist.date_added
  FROM artist
  WHERE artist.artist IN (
    SELECT name FROM artist_names WHERE name <> ''
    UNION
    SELECT '' FROM artist_values WHERE trim(value) = ''
  )
"""

private const val SEARCH_ARTISTS = """
  AND artist.artist LIKE '%' || :term || '%'
"""

private const val ARTIST_ORDER_ASC = """
  ORDER BY CASE
    WHEN LOWER(artist.artist) LIKE 'the %' THEN SUBSTR(artist.artist, 5)
    ELSE artist.artist
  END COLLATE NOCASE ASC
"""

private const val ARTIST_ORDER_DESC = """
  ORDER BY CASE
    WHEN LOWER(artist.artist) LIKE 'the %' THEN SUBSTR(artist.artist, 5)
    ELSE artist.artist
  END COLLATE NOCASE DESC
"""

@Dao
interface ArtistDao {
  @Query("delete from artist")
  fun deleteAll()

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  fun insertAll(list: List<ArtistEntity>)

  @Query(GENRE_ARTIST_VALUES + SELECT_MATCHING_ARTISTS + ARTIST_ORDER_ASC)
  fun getArtistByGenreAsc(genreId: Long): PagingSource<Int, ArtistEntity>

  @Query(GENRE_ARTIST_VALUES + SELECT_MATCHING_ARTISTS + ARTIST_ORDER_DESC)
  fun getArtistByGenreDesc(genreId: Long): PagingSource<Int, ArtistEntity>

  @Query(GENRE_ARTIST_VALUES + SELECT_MATCHING_ARTISTS + ARTIST_ORDER_ASC)
  fun getArtistByGenreAscList(genreId: Long): Flow<List<ArtistEntity>>

  @Query(GENRE_ARTIST_VALUES + SELECT_MATCHING_ARTISTS + ARTIST_ORDER_DESC)
  fun getArtistByGenreDescList(genreId: Long): Flow<List<ArtistEntity>>

  @Query(
    """
      select * from artist
      where artist like '%' || :term || '%'
      order by
        CASE
          WHEN LOWER(artist.artist) LIKE 'the %' THEN SUBSTR(artist.artist, 5)
          ELSE artist.artist
        END COLLATE NOCASE ASC
    """
  )
  fun searchAsc(term: String): PagingSource<Int, ArtistEntity>

  @Query(
    """
      select * from artist
      where artist like '%' || :term || '%'
      order by
        CASE
          WHEN LOWER(artist.artist) LIKE 'the %' THEN SUBSTR(artist.artist, 5)
          ELSE artist.artist
        END COLLATE NOCASE DESC
    """
  )
  fun searchDesc(term: String): PagingSource<Int, ArtistEntity>

  @Query("select count(*) from artist")
  fun count(): Long

  @Query("delete from artist where date_added < :added")
  fun removePreviousEntries(added: Long)

  @Query(
    """
      select * from artist
      order by
        CASE
          WHEN LOWER(artist.artist) LIKE 'the %' THEN SUBSTR(artist.artist, 5)
          ELSE artist.artist
        END COLLATE NOCASE ASC
    """
  )
  fun getAllAsc(): PagingSource<Int, ArtistEntity>

  @Query(
    """
      select * from artist
      order by
        CASE
          WHEN LOWER(artist.artist) LIKE 'the %' THEN SUBSTR(artist.artist, 5)
          ELSE artist.artist
        END COLLATE NOCASE DESC
    """
  )
  fun getAllDesc(): PagingSource<Int, ArtistEntity>

  @Query(
    """
      select * from artist
      order by
        CASE
          WHEN LOWER(artist.artist) LIKE 'the %' THEN SUBSTR(artist.artist, 5)
          ELSE artist.artist
        END COLLATE NOCASE ASC
    """
  )
  fun all(): List<ArtistEntity>

  @Query(ALBUM_ARTIST_VALUES + SELECT_MATCHING_ARTISTS + ARTIST_ORDER_ASC)
  fun getAlbumArtistsAsc(): PagingSource<Int, ArtistEntity>

  @Query(ALBUM_ARTIST_VALUES + SELECT_MATCHING_ARTISTS + ARTIST_ORDER_DESC)
  fun getAlbumArtistsDesc(): PagingSource<Int, ArtistEntity>

  @Query(ALBUM_ARTIST_VALUES + SELECT_MATCHING_ARTISTS + ARTIST_ORDER_ASC)
  fun getAlbumArtistsAscList(): Flow<List<ArtistEntity>>

  @Query(ALBUM_ARTIST_VALUES + SELECT_MATCHING_ARTISTS + ARTIST_ORDER_DESC)
  fun getAlbumArtistsDescList(): Flow<List<ArtistEntity>>

  @Query(ALBUM_ARTIST_VALUES + SELECT_MATCHING_ARTISTS + SEARCH_ARTISTS + ARTIST_ORDER_ASC)
  fun searchAlbumArtistsAsc(term: String): PagingSource<Int, ArtistEntity>

  @Query(ALBUM_ARTIST_VALUES + SELECT_MATCHING_ARTISTS + SEARCH_ARTISTS + ARTIST_ORDER_DESC)
  fun searchAlbumArtistsDesc(term: String): PagingSource<Int, ArtistEntity>

  @Query(ALBUM_ARTIST_VALUES + SELECT_MATCHING_ARTISTS + SEARCH_ARTISTS + ARTIST_ORDER_ASC)
  fun searchAlbumArtistsAscList(term: String): Flow<List<ArtistEntity>>

  @Query(ALBUM_ARTIST_VALUES + SELECT_MATCHING_ARTISTS + SEARCH_ARTISTS + ARTIST_ORDER_DESC)
  fun searchAlbumArtistsDescList(term: String): Flow<List<ArtistEntity>>

  @Query("select * from artist where id = :id")
  fun getById(id: Long): ArtistEntity?
}
