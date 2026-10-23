package com.kelsos.mbrc.feature.library.artists

import com.google.common.truth.Truth.assertThat
import com.kelsos.mbrc.core.data.library.artist.AlbumArtistSortSource
import org.junit.Test

class ArtistGroupingBuilderTest {
  @Test
  fun `aliases merge without changing album identities and order does not affect the result`() {
    val sources = listOf(
      source("Disneyland After Dark", "1986", "D-A-D"),
      source("D.A.D", "1989", "D-A-D"),
      source("D-A-D", "1991", "D-A-D")
    )
    val index = buildArtistGroupingIndex(sources)
    assertThat(index.groups.single().displayName).isEqualTo("D-A-D")
    assertThat(index.groups.single().artworkArtist).isEqualTo("D-A-D")
    assertThat(index.albums.map { it.albumArtist })
      .containsExactly("Disneyland After Dark", "D.A.D", "D-A-D")
    assertThat(index.aliases.map { it.alias })
      .containsExactly("Disneyland After Dark", "D.A.D", "D-A-D")
    assertThat(buildArtistGroupingIndex(sources.reversed()).groups).isEqualTo(index.groups)
  }

  @Test
  fun `surname sorting keeps the display name and the real artwork artist`() {
    val group = buildArtistGroupingIndex(listOf(source("David Bowie", "Low", "Bowie, David")))
      .groups.single()
    assertThat(group.displayName).isEqualTo("David Bowie")
    assertThat(group.sortName).isEqualTo("Bowie, David")
    assertThat(group.artworkArtist).isEqualTo("David Bowie")
  }

  @Test
  fun `legacy payloads produce no alternate index`() {
    assertThat(buildArtistGroupingIndex(listOf(source("Artist", "Album", null))).groups).isEmpty()
  }

  @Test
  fun `missing values preserve multi-artist names and leading The ordering`() {
    val index = buildArtistGroupingIndex(listOf(source(" The Beatles ; Björk;; ", "Shared", "  ")))
    assertThat(index.groups.map { it.displayName }).containsExactly("The Beatles", "Björk")
    assertThat(index.groups.first { it.key == "The Beatles" }.sortName).isEqualTo("Beatles")
    assertThat(index.albums.map { it.albumArtist }.distinct())
      .containsExactly(" The Beatles ; Björk;; ")
  }

  @Test
  fun `explicit sort values do not have The removed a second time`() {
    val group = buildArtistGroupingIndex(listOf(source("Artist", "Album", "The Sort Name")))
      .groups.single()
    assertThat(group.sortName).isEqualTo("The Sort Name")
  }

  @Test
  fun `punctuation is not normalized and names are not split at commas or ampersands`() {
    val groups = buildArtistGroupingIndex(
      listOf(
        source("D.A.D", "One", ""),
        source("D-A-D", "Two", ""),
        source("A & B", "Three", "Bowie, David")
      )
    ).groups
    assertThat(groups.map { it.key }).containsExactly("D.A.D", "D-A-D", "Bowie, David")
  }

  @Test
  fun `conflicting tags fall back per album while partially tagged albums stay whole`() {
    val index = buildArtistGroupingIndex(
      listOf(
        source("Original", "Conflict", "Group A"),
        source("Original", "Conflict", "Group B"),
        source("Original", "Partial", "Group C"),
        source("Original", "Partial", "")
      )
    )
    assertThat(index.conflictingAlbums).isEqualTo(1)
    assertThat(index.albums.filter { it.album == "Conflict" }.map { it.groupKey })
      .containsExactly("Original")
    assertThat(index.albums.filter { it.album == "Partial" }.map { it.groupKey })
      .containsExactly("Group C")
  }

  @Test
  fun `multi-value sort fields do not pair aliases by position`() {
    val index = buildArtistGroupingIndex(listOf(source("A; B; C", "Shared", "X; Y")))
    assertThat(index.groups.map { it.displayName }).containsExactly("X", "Y")
    assertThat(index.albums.map { it.groupKey }).containsExactly("X", "Y")
    assertThat(index.aliases.filter { it.groupKey == "X" }.map { it.alias })
      .containsExactly("A", "B", "C", "X")
  }

  private fun source(artist: String, album: String, sort: String?) =
    AlbumArtistSortSource(artist, album, sort)
}
