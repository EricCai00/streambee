package com.kelsos.mbrc.feature.library.artists

import com.kelsos.mbrc.core.common.data.splitArtistNames
import com.kelsos.mbrc.core.data.library.artist.AlbumArtistSortSource
import com.kelsos.mbrc.core.data.library.artist.ArtistGroupAlbumEntity
import com.kelsos.mbrc.core.data.library.artist.ArtistGroupAliasEntity
import com.kelsos.mbrc.core.data.library.artist.ArtistGroupEntity

internal data class ArtistGroupingIndex(
  val groups: List<ArtistGroupEntity>,
  val albums: List<ArtistGroupAlbumEntity>,
  val aliases: List<ArtistGroupAliasEntity>,
  val conflictingAlbums: Int = 0
)

/** Pure, deterministic projection of album metadata. The original tags are never changed. */
internal fun buildArtistGroupingIndex(sources: List<AlbumArtistSortSource>): ArtistGroupingIndex {
  // Do not change legacy-plugin browsing: null means the field was not sent.
  if (sources.none { it.sortAlbumArtist != null }) {
    return ArtistGroupingIndex(emptyList(), emptyList(), emptyList())
  }
  val members = linkedSetOf<ArtistGroupAlbumEntity>()
  val names = linkedMapOf<String, MutableSet<String>>()
  val explicitKeys = mutableSetOf<String>()
  var conflicts = 0
  sources.groupBy { it.albumArtist to it.album }.forEach { (album, rows) ->
    val originalNames = album.first.splitArtistNames().ifEmpty { listOf("") }
    val sortValues = rows.mapNotNull { it.sortAlbumArtist?.trim()?.takeIf(String::isNotEmpty) }
      .distinct()
    // Partial tagging is allowed. Conflicting nonblank values never split a
    // single album or let whichever track happened to sync first win.
    if (sortValues.size > 1) conflicts++
    val sortNames = sortValues.singleOrNull()?.splitArtistNames().orEmpty()
    val keys = sortNames.ifEmpty { originalNames }
    keys.forEach { key ->
      members += ArtistGroupAlbumEntity(key, album.first, album.second)
      val aliases = names.getOrPut(key) { linkedSetOf() }
      if (sortNames.isEmpty()) {
        aliases += key
      } else {
        explicitKeys += key
        // Multi-value fields are not positionally paired. A comma in
        // "Bowie, David" is part of the name, not a separator.
        aliases += originalNames
      }
    }
  }
  val groups = names.map { (key, aliases) ->
    val meaningfulNames = aliases.filter(String::isNotBlank).sorted()
    val displayName = meaningfulNames.singleOrNull() ?: key
    val artworkArtist = meaningfulNames.firstOrNull { it == key }
      ?: meaningfulNames.firstOrNull().orEmpty()
    val sortName = if (key !in explicitKeys && key.startsWith("the ", ignoreCase = true)) {
      key.substring(4)
    } else {
      key
    }
    ArtistGroupEntity(key, displayName, sortName, artworkArtist)
  }
  val aliases = names.flatMap { (key, values) ->
    (values + key).map { ArtistGroupAliasEntity(key, it) }
  }
  return ArtistGroupingIndex(groups, members.toList(), aliases, conflicts)
}
