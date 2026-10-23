package com.kelsos.mbrc.core.data.library.artist

import androidx.paging.PagingSource
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.kelsos.mbrc.core.data.Database
import com.kelsos.mbrc.core.data.library.album.AlbumEntity
import com.kelsos.mbrc.core.data.library.genre.GenreEntity
import com.kelsos.mbrc.core.data.library.track.TrackEntity
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executor
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ArtistDaoTest {
  private lateinit var database: Database
  private lateinit var dao: ArtistDao
  private val queries = CopyOnWriteArrayList<Pair<String, List<Any?>>>()

  @Before
  fun setUp() {
    database = Room.inMemoryDatabaseBuilder(
      ApplicationProvider.getApplicationContext(),
      Database::class.java
    ).allowMainThreadQueries()
      .setQueryCallback({ sql, args ->
        if (sql.trimStart().startsWith("SELECT", ignoreCase = true) ||
          sql.trimStart().startsWith("WITH", ignoreCase = true)
        ) {
          queries.add(sql to args.toList())
        }
      }, Executor { it.run() })
      .build()
    dao = database.artistDao()
  }

  @After
  fun tearDown() {
    database.close()
  }

  @Test
  fun listsAndSearchMatchWholeNamesWithoutDuplicatesAndPreserveSorting() = runBlocking {
    dao.insertAll(
      listOf("AC", "AC/DC", "The Beatles", "Björk", "The Who", "Track Only", "")
        .map { ArtistEntity(it) }
    )
    database.albumDao().insert(
      listOf(
        AlbumEntity(artist = "AC/DC", album = "Solo"),
        AlbumEntity(artist = "  The Beatles  ; Björk;The Who;; ", album = "Collaboration"),
        AlbumEntity(artist = "The Beatles; Björk", album = "Another collaboration")
      )
    )

    val ascending = listOf("AC/DC", "The Beatles", "Björk", "The Who")
    assertThat(dao.getAlbumArtistsAscList().first().map { it.artist })
      .containsExactlyElementsIn(ascending).inOrder()
    assertThat(dao.getAlbumArtistsDescList().first().map { it.artist })
      .containsExactlyElementsIn(ascending.reversed()).inOrder()
    assertThat(dao.searchAlbumArtistsAscList("THE").first().map { it.artist })
      .containsExactly("The Beatles", "The Who").inOrder()
    assertThat(dao.searchAlbumArtistsDescList("the").first().map { it.artist })
      .containsExactly("The Who", "The Beatles").inOrder()
    assertThat(dao.searchAlbumArtistsAscList("Track Only").first()).isEmpty()
    assertThat(dao.getAlbumArtistsAscList().first().map { it.id }.toSet().size)
      .isEqualTo(ascending.size)
  }

  @Test
  fun blankArtistAppearsOnlyWhenAnAlbumHasNoArtist() = runBlocking {
    dao.insertAll(listOf(ArtistEntity(""), ArtistEntity("Known")))
    assertThat(dao.getAlbumArtistsAscList().first()).isEmpty()
    database.albumDao().insert(listOf(AlbumEntity("Known; ;", "Known album")))
    assertThat(dao.getAlbumArtistsAscList().first().map { it.artist })
      .containsExactly("Known")
    database.albumDao().insert(listOf(AlbumEntity("", "Unknown artist album")))
    assertThat(dao.getAlbumArtistsAscList().first().map { it.artist })
      .containsExactly("", "Known").inOrder()
  }

  @Test
  fun genreListsSplitRepeatedAlbumArtistsWithinTheSelectedGenre() = runBlocking {
    val genreId = insertGenre()
    dao.insertAll(
      listOf("The Beatles", "Björk", "Other genre", "Track Only").map {
        ArtistEntity(it)
      }
    )
    database.trackDao().insertAll(
      listOf(
        track("first", "The Beatles; Björk"),
        track("second", "The Beatles; Björk"),
        track("other", "Other genre", genre = "Pop")
      )
    )

    assertThat(dao.getArtistByGenreAscList(genreId).first().map { it.artist })
      .containsExactly("The Beatles", "Björk").inOrder()
    assertThat(dao.getArtistByGenreDescList(genreId).first().map { it.artist })
      .containsExactly("Björk", "The Beatles").inOrder()
  }

  @Test
  fun albumAndArtistChangesRefreshTheObservedList() = runBlocking {
    val updates = Channel<List<String>>(Channel.UNLIMITED)
    val collection = launch {
      dao.getAlbumArtistsAscList().collect { updates.send(it.map { artist -> artist.artist }) }
    }
    try {
      assertThat(withTimeout(5_000) { updates.receive() }).isEmpty()
      database.albumDao().insert(listOf(AlbumEntity("New artist", "New album")))
      assertThat(withTimeout(5_000) { updates.receive() }).isEmpty()
      dao.insertAll(listOf(ArtistEntity("New artist")))
      assertThat(withTimeout(5_000) { updates.receive() }).containsExactly("New artist")
      database.albumDao().removePreviousEntries(1)
      assertThat(withTimeout(5_000) { updates.receive() }).isEmpty()
    } finally {
      collection.cancel()
      updates.close()
    }
  }

  @Test
  fun trackAndGenreChangesRefreshTheObservedGenreList() = runBlocking {
    val genreId = insertGenre()
    dao.insertAll(listOf(ArtistEntity("New artist")))
    val updates = Channel<List<String>>(Channel.UNLIMITED)
    val collection = launch {
      dao.getArtistByGenreAscList(genreId).collect {
        updates.send(it.map { artist -> artist.artist })
      }
    }
    try {
      assertThat(withTimeout(5_000) { updates.receive() }).isEmpty()
      database.trackDao().insertAll(listOf(track("new", "New artist")))
      assertThat(withTimeout(5_000) { updates.receive() }).containsExactly("New artist")
      database.genreDao().removePreviousEntries(1)
      assertThat(withTimeout(5_000) { updates.receive() }).isEmpty()
    } finally {
      collection.cancel()
      updates.close()
    }
  }

  @Test
  fun everyBrowseAndSearchQueryUsesTheArtistNameIndex() = runBlocking {
    val genreId = insertGenre()
    dao.insertAll(listOf(ArtistEntity("The Beatles"), ArtistEntity("Björk")))
    database.albumDao().insert(listOf(AlbumEntity("The Beatles; Björk", "Shared album")))
    database.trackDao().insertAll(listOf(track("shared", "The Beatles; Björk")))
    val browseQueries: List<suspend () -> List<ArtistEntity>> = listOf(
      { dao.getAlbumArtistsAscList().first() },
      { dao.getAlbumArtistsDescList().first() },
      { dao.searchAlbumArtistsAscList("B").first() },
      { dao.searchAlbumArtistsDescList("B").first() },
      { dao.getArtistByGenreAscList(genreId).first() },
      { dao.getArtistByGenreDescList(genreId).first() },
      { load(dao.getAlbumArtistsAsc()) },
      { load(dao.getAlbumArtistsDesc()) },
      { load(dao.searchAlbumArtistsAsc("B")) },
      { load(dao.searchAlbumArtistsDesc("B")) },
      { load(dao.getArtistByGenreAsc(genreId)) },
      { load(dao.getArtistByGenreDesc(genreId)) }
    )

    for (browse in browseQueries) {
      assertThat(browse().map { it.artist }).containsExactly("The Beatles", "Björk")
      val (sql, args) = queries.last()
      val plan = database.openHelper.readableDatabase
        .query("EXPLAIN QUERY PLAN $sql", args.toTypedArray()).use { cursor ->
          buildList {
            while (cursor.moveToNext()) {
              add(
                cursor.getString(cursor.getColumnIndexOrThrow("detail"))
              )
            }
          }
        }
      assertThat(plan.any { it.contains("SEARCH artist USING INDEX artist_artist_idx") }).isTrue()
    }
  }

  private fun insertGenre(): Long {
    database.genreDao().insertAll(listOf(GenreEntity(genre = "Rock")))
    return database.genreDao().genres().single().id
  }

  private fun track(src: String, albumArtist: String, genre: String = "Rock") = TrackEntity(
    artist = "Track Only",
    title = src,
    src = src,
    trackno = 1,
    disc = 1,
    albumArtist = albumArtist,
    album = "Shared album",
    genre = genre,
    year = "2026",
    sortableYear = "2026"
  )

  private suspend fun load(source: PagingSource<Int, ArtistEntity>): List<ArtistEntity> {
    try {
      val result = source.load(PagingSource.LoadParams.Refresh(null, 20, false))
      assertThat(result).isInstanceOf(PagingSource.LoadResult.Page::class.java)
      return (result as PagingSource.LoadResult.Page).data
    } finally {
      source.invalidate()
    }
  }
}
