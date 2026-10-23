package com.kelsos.mbrc.feature.library.artists

import androidx.paging.testing.asSnapshot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.kelsos.mbrc.core.common.settings.AlbumSortField
import com.kelsos.mbrc.core.common.settings.SortOrder
import com.kelsos.mbrc.core.common.test.testDispatcher
import com.kelsos.mbrc.core.common.test.testDispatchers
import com.kelsos.mbrc.core.data.Database
import com.kelsos.mbrc.core.data.library.album.AlbumEntity
import com.kelsos.mbrc.core.data.library.artist.ArtistEntity
import com.kelsos.mbrc.core.data.library.genre.GenreEntity
import com.kelsos.mbrc.core.data.library.track.TrackEntity
import com.kelsos.mbrc.core.data.test.testDatabaseModule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.test.KoinTest
import org.koin.test.inject

@RunWith(AndroidJUnit4::class)
class ArtistGroupingRepositoryTest : KoinTest {
  private val db: Database by inject()
  private lateinit var repository: ArtistGroupingRepositoryImpl

  @Before
  fun setup() {
    startKoin { modules(testDatabaseModule) }
    repository = ArtistGroupingRepositoryImpl(db.artistGroupingDao(), testDispatchers)
    db.genreDao().insertAll(listOf(GenreEntity("Rock"), GenreEntity("Jazz")))
  }

  @After
  fun teardown() {
    db.close()
    stopKoin()
  }

  @Test
  fun `group browsing search genre drilldown and queue share the same exact members`() =
    runTest(testDispatcher) {
      addAlbum("Disneyland After Dark", "Same Title", "D-A-D", "one", "1986")
      addAlbum("D.A.D", "Same Title", "D-A-D", "two", "1989")
      addAlbum("D-A-D", "Third", "D-A-D", "three", "1991", "Jazz")
      addAlbum("Unrelated", "Same Title", "", "unrelated", "2020")
      // A track artist sharing the canonical name must not leak into the group.
      db.trackDao().insertAll(
        listOf(track("guest", "Unrelated", "Same Title", "", "2020").copy(artist = "D-A-D"))
      )
      repository.rebuild()

      assertThat(repository.available.first()).isTrue()
      assertThat(
        repository.artists("d.a.d", SortOrder.ASC).first().single().groupKey
      ).isEqualTo("D-A-D")
      assertThat(repository.resolveAlias("Disneyland After Dark")).isEqualTo("D-A-D")
      val jazzId = db.genreDao().genres().single { it.genre == "Jazz" }.id
      assertThat(
        repository.artists("", SortOrder.ASC, jazzId).first().map {
          it.groupKey
        }
      ).containsExactly("D-A-D")

      val albums = repository.albums("D-A-D", AlbumSortField.YEAR, SortOrder.DESC).asSnapshot()
      assertThat(
        albums.map {
          it.artist
        }
      ).containsExactly("D-A-D", "D.A.D", "Disneyland After Dark").inOrder()
      assertThat(
        albums.map {
          it.cover
        }
      ).containsExactly("cover-three", "cover-two", "cover-one").inOrder()
      assertThat(db.trackDao().getArtistGroupTrackPaths("D-A-D"))
        .containsExactly("one", "two", "three")

      // The original artist list, album identity, metadata and legacy queue still work.
      assertThat(db.artistDao().getAlbumArtistsAscList().first().map { it.artist })
        .containsExactly("Disneyland After Dark", "D.A.D", "D-A-D", "Unrelated")
      assertThat(db.trackDao().getAlbumTrackPaths("Same Title", "D.A.D")).containsExactly("two")
      assertThat(db.trackDao().getArtistTrackPaths("Disneyland After Dark")).containsExactly("one")
    }

  @Test
  fun `retagging removes stale members and reconnecting to an old plugin clears grouping`() =
    runTest(testDispatcher) {
      addAlbum("Alias", "Record", "Old group", "path", "2000")
      repository.rebuild()
      assertThat(
        repository.artists("", SortOrder.ASC).first().single().groupKey
      ).isEqualTo("Old group")
      db.trackDao().update(
        listOf(requireNotNull(db.trackDao().getByPath("path")).copy(sortAlbumArtist = "New group"))
      )
      repository.rebuild()
      assertThat(
        repository.artists("", SortOrder.ASC).first().single().groupKey
      ).isEqualTo("New group")
      assertThat(db.trackDao().getArtistGroupTrackPaths("Old group")).isEmpty()
      db.trackDao().update(
        listOf(requireNotNull(db.trackDao().getByPath("path")).copy(sortAlbumArtist = null))
      )
      repository.rebuild()
      assertThat(repository.available.first()).isFalse()
      assertThat(db.artistGroupingDao().groupsForAlias("Alias")).isEmpty()
      assertThat(db.trackDao().getAlbumTrackPaths("Record", "Alias")).containsExactly("path")
    }

  @Test
  fun `same original name can belong to different groups without an arbitrary alias redirect`() =
    runTest(testDispatcher) {
      addAlbum("Original", "One", "Group A", "one", "2000")
      addAlbum("Original", "Two", "Group B", "two", "2001")
      repository.rebuild()
      assertThat(repository.resolveAlias("Original")).isNull()
      assertThat(repository.artists("Original", SortOrder.ASC).first().map { it.groupKey })
        .containsExactly("Group A", "Group B")
      assertThat(db.trackDao().getArtistGroupTrackPaths("Group A")).containsExactly("one")
      assertThat(db.trackDao().getArtistGroupTrackPaths("Group B")).containsExactly("two")
    }

  @Test
  fun `multi-artist membership is exact deduplicated and uses original album keys`() =
    runTest(testDispatcher) {
      addAlbum("A; B", "Shared", "X; Y", "shared", "2000")
      addAlbum("AB", "Other", "", "other", "2001")
      repository.rebuild()
      assertThat(db.trackDao().getArtistGroupTrackPaths("X")).containsExactly("shared")
      assertThat(db.trackDao().getArtistGroupTrackPaths("Y")).containsExactly("shared")
      val album = repository.albums("X", AlbumSortField.NAME, SortOrder.ASC).asSnapshot().single()
      assertThat(album.artist).isEqualTo("A; B")
      assertThat(
        db.trackDao().getAlbumTrackPaths(album.album, album.artist)
      ).containsExactly("shared")
    }

  @Test
  fun `group sorting uses sort names in both directions and keeps unknown years last`() =
    runTest(testDispatcher) {
      addAlbum("David Bowie", "Low", "Bowie, David", "low", "1977")
      addAlbum("David Bowie", "Unknown", "Bowie, David", "unknown", "")
      addAlbum("AC DC", "Record", "", "acdc", "1980")
      repository.rebuild()
      assertThat(repository.artists("", SortOrder.ASC).first().map { it.artist })
        .containsExactly("AC DC", "David Bowie").inOrder()
      assertThat(repository.artists("", SortOrder.DESC).first().map { it.artist })
        .containsExactly("David Bowie", "AC DC").inOrder()
      for (order in SortOrder.entries) {
        assertThat(
          repository.albums("Bowie, David", AlbumSortField.YEAR, order).asSnapshot().map {
            it.album
          }
        )
          .containsExactly("Low", "Unknown").inOrder()
      }
    }

  private fun addAlbum(
    artist: String,
    album: String,
    sort: String?,
    path: String,
    year: String,
    genre: String = "Rock"
  ) {
    db.albumDao().insert(listOf(AlbumEntity(artist, album, cover = "cover-$path")))
    db.artistDao().insertAll(artist.split(';').map { ArtistEntity(it.trim()) })
    db.trackDao().insertAll(listOf(track(path, artist, album, sort, year).copy(genre = genre)))
  }

  private fun track(path: String, artist: String, album: String, sort: String?, year: String) =
    TrackEntity(
      artist = artist, title = path, src = path, trackno = 1, disc = 1,
      albumArtist = artist, album = album, genre = "Rock", year = year, sortableYear = year,
      sortAlbumArtist = sort
    )
}
