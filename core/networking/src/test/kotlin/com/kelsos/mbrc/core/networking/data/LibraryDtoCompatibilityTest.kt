package com.kelsos.mbrc.core.networking.data

import com.google.common.truth.Truth.assertThat
import com.kelsos.mbrc.core.networking.dto.TrackDto
import com.squareup.moshi.Moshi
import org.junit.Test

class LibraryDtoCompatibilityTest {
  private val adapter = Moshi.Builder().build().adapter(TrackDto::class.java)

  @Test
  fun `legacy plugin metadata remains valid and unsupported sort tag is distinguishable`() {
    val track =
      requireNotNull(
        adapter.fromJson("""{"artist":"Singer","album_artist":"Original","src":"path"}""")
      )
    assertThat(track.sortAlbumArtist).isNull()
    assertThat(track.artist).isEqualTo("Singer")
    assertThat(track.albumArtist).isEqualTo("Original")
    assertThat(track.src).isEqualTo("path")
  }

  @Test
  fun `empty and populated sort tags retain metadata and unknown fields remain compatible`() {
    val empty = requireNotNull(adapter.fromJson("""{"sort_album_artist":""}"""))
    val tagged =
      requireNotNull(
        adapter.fromJson(
          """{"album_artist":"D.A.D","sort_album_artist":"D-A-D","future_field":true}"""
        )
      )
    assertThat(empty.sortAlbumArtist).isEmpty()
    assertThat(tagged.sortAlbumArtist).isEqualTo("D-A-D")
    assertThat(tagged.albumArtist).isEqualTo("D.A.D")
  }
}
