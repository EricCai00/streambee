package com.kelsos.mbrc.feature.library.compose.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kelsos.mbrc.core.common.data.ConnectionSettings
import com.kelsos.mbrc.core.data.library.album.Album
import com.kelsos.mbrc.core.data.library.artist.Artist
import com.kelsos.mbrc.core.data.library.genre.Genre
import com.kelsos.mbrc.core.data.library.genre.GenreCategory
import com.kelsos.mbrc.core.data.library.track.Track
import com.kelsos.mbrc.core.queue.Queue
import com.kelsos.mbrc.core.ui.R as CoreUiR
import com.kelsos.mbrc.core.ui.compose.AddToPlaylistDialog
import com.kelsos.mbrc.core.ui.compose.DoubleLineRow
import com.kelsos.mbrc.core.ui.compose.MoreOptionsButton
import com.kelsos.mbrc.core.ui.compose.SingleLineRow
import com.kelsos.mbrc.core.ui.compose.TrackNavigationMenuItems
import com.kelsos.mbrc.core.ui.compose.TrackPositionIndicator
import com.kelsos.mbrc.feature.library.R

@Composable
fun GenreListItem(
  genre: Genre,
  onClick: () -> Unit,
  onQueue: (Queue) -> Unit,
  modifier: Modifier = Modifier,
  albumPreviews: List<Album> = emptyList()
) {
  var menuExpanded by remember { mutableStateOf(false) }

  SingleLineRow(
    text = genre.genre,
    onClick = onClick,
    onLongClick = { menuExpanded = true },
    modifier = modifier,
    leadingContent = {
      StackedAlbumCovers(
        albums = albumPreviews,
        size = 40.dp,
        layerOffsetX = 6.dp,
        layerOffsetY = 4.dp
      )
    },
    trailingContent = {
      Box(modifier = Modifier.wrapContentSize(Alignment.TopEnd)) {
        MoreOptionsButton(onClick = { menuExpanded = true })
        LibraryItemMenu(
          expanded = menuExpanded,
          onDismiss = { menuExpanded = false },
          onQueue = onQueue
        )
      }
    }
  )
}

@Composable
fun GenreCategoryListItem(
  category: GenreCategory,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  albumPreviews: List<Album> = emptyList()
) {
  SingleLineRow(
    text = category.category.ifEmpty { stringResource(R.string.unknown_genre_category) },
    onClick = onClick,
    modifier = modifier,
    leadingContent = {
      StackedAlbumCovers(
        albums = albumPreviews,
        size = 40.dp,
        layerOffsetX = 6.dp,
        layerOffsetY = 4.dp
      )
    }
  )
}

@Composable
fun ArtistListItem(
  artist: Artist,
  onClick: () -> Unit,
  onQueue: (Queue) -> Unit,
  modifier: Modifier = Modifier,
  artistPictureConnection: ConnectionSettings? = null
) {
  var menuExpanded by remember { mutableStateOf(false) }

  SingleLineRow(
    text = artist.artist,
    onClick = onClick,
    onLongClick = { menuExpanded = true },
    modifier = modifier,
    leadingContent = {
      ArtistPicture(
        artist = artist.artworkArtist,
        connection = artistPictureConnection
      )
    },
    trailingContent = {
      Box(modifier = Modifier.wrapContentSize(Alignment.TopEnd)) {
        MoreOptionsButton(onClick = { menuExpanded = true })
        LibraryItemMenu(
          expanded = menuExpanded,
          onDismiss = { menuExpanded = false },
          onQueue = onQueue
        )
      }
    }
  )
}

@Composable
fun AlbumListItem(
  album: Album,
  onClick: () -> Unit,
  onQueue: (Queue) -> Unit,
  modifier: Modifier = Modifier,
  showPlayButton: Boolean = true
) {
  var menuExpanded by remember { mutableStateOf(false) }
  // Special case: grouped empty albums (both album and artist are empty)
  val isGroupedEmptyAlbum = album.album.isEmpty() && album.artist.isEmpty()
  val title = when {
    isGroupedEmptyAlbum -> stringResource(R.string.empty_album)
    album.album.isEmpty() -> stringResource(R.string.unknown_album)
    else -> album.album
  }
  val subtitle = when {
    isGroupedEmptyAlbum -> ""
    album.artist.isEmpty() -> stringResource(R.string.unknown_artist)
    else -> album.artist
  }

  DoubleLineRow(
    title = title,
    subtitle = subtitle,
    onClick = onClick,
    onLongClick = { menuExpanded = true },
    modifier = modifier,
    leadingContent = {
      AlbumCoverByKey(
        artist = album.artist,
        album = album.album,
        size = 48.dp
      )
    },
    trailingContent = {
      Box(modifier = Modifier.wrapContentSize(Alignment.TopEnd)) {
        if (showPlayButton) {
          IconButton(onClick = { onQueue(Queue.Now) }) {
            Icon(
              imageVector = Icons.Default.PlayArrow,
              contentDescription = stringResource(R.string.menu_play)
            )
          }
        } else {
          MoreOptionsButton(onClick = { menuExpanded = true })
        }
        LibraryItemMenu(
          expanded = menuExpanded,
          onDismiss = { menuExpanded = false },
          onQueue = onQueue
        )
      }
    }
  )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AlbumGridItem(
  album: Album,
  onClick: () -> Unit,
  onQueue: (Queue) -> Unit,
  modifier: Modifier = Modifier,
  showPlayButton: Boolean = false
) {
  var menuExpanded by remember { mutableStateOf(false) }
  val isGroupedEmptyAlbum = album.album.isEmpty() && album.artist.isEmpty()
  val title = when {
    isGroupedEmptyAlbum -> stringResource(R.string.empty_album)
    album.album.isEmpty() -> stringResource(R.string.unknown_album)
    else -> album.album
  }
  val subtitle = when {
    isGroupedEmptyAlbum -> ""
    album.artist.isEmpty() -> stringResource(R.string.unknown_artist)
    else -> album.artist
  }

  Card(
    shape = RoundedCornerShape(4.dp),
    modifier = modifier
      .combinedClickable(
        onClick = onClick,
        onLongClick = { menuExpanded = true }
      )
  ) {
    Box {
      Column {
        Box {
          HighResolutionAlbumGridCover(
            artist = album.artist,
            album = album.album,
            modifier = Modifier
              .fillMaxWidth()
              .aspectRatio(1f)
              .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
          )
          if (showPlayButton) {
            FilledIconButton(
              onClick = { onQueue(Queue.Now) },
              modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp)
                .size(40.dp)
            ) {
              Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = stringResource(R.string.menu_play)
              )
            }
          }
        }
        Text(
          text = title,
          style = MaterialTheme.typography.bodySmall,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .padding(top = 6.dp)
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .padding(bottom = 6.dp)
        )
      }

      Box(modifier = Modifier.align(Alignment.TopEnd)) {
        LibraryItemMenu(
          expanded = menuExpanded,
          onDismiss = { menuExpanded = false },
          onQueue = onQueue
        )
      }
    }
  }
}

@Composable
fun TrackListItem(
  track: Track,
  onClick: () -> Unit,
  onQueue: (Queue) -> Unit,
  onNavigateToAlbum: ((album: String, artist: String) -> Unit)? = null,
  onNavigateToArtist: ((artist: String) -> Unit)? = null,
  onNavigateToGenre: ((genre: String) -> Unit)? = null,
  modifier: Modifier = Modifier,
  showCover: Boolean = true,
  showAlbum: Boolean = true,
  showNavigationActions: Boolean = true,
  trackNumber: Int? = null,
  isPlaying: Boolean = false
) {
  var menuExpanded by remember { mutableStateOf(false) }
  var addToPlaylist by remember { mutableStateOf(false) }
  val title = track.title.ifEmpty { stringResource(R.string.unknown_title) }
  val artist = track.artist.ifEmpty { stringResource(R.string.unknown_artist) }
  val albumArtist = track.albumArtist.ifBlank { track.artist }
  val goToAlbum: (() -> Unit)? = if (track.album.isNotBlank() && onNavigateToAlbum != null) {
    { onNavigateToAlbum(track.album, albumArtist) }
  } else {
    null
  }
  val goToArtist: (() -> Unit)? = if (track.artist.isNotBlank() && onNavigateToArtist != null) {
    { onNavigateToArtist(track.artist) }
  } else {
    null
  }
  val goToGenre: (() -> Unit)? = if (track.genre.isNotBlank() && onNavigateToGenre != null) {
    { onNavigateToGenre(track.genre) }
  } else {
    null
  }
  val subtitle = if (showAlbum) {
    val album = track.album.ifEmpty { stringResource(R.string.unknown_album) }
    "$artist - $album"
  } else {
    artist
  }

  DoubleLineRow(
    title = title,
    subtitle = subtitle,
    onClick = onClick,
    onLongClick = { menuExpanded = true },
    modifier = modifier,
    leadingContent = {
      if (trackNumber != null) {
        TrackPositionIndicator(
          position = trackNumber,
          isPlaying = isPlaying
        )
      } else if (showCover) {
        AlbumCoverByKey(
          artist = track.albumArtist.ifEmpty { track.artist },
          album = track.album,
          size = 48.dp
        )
      } else {
        Icon(
          imageVector = Icons.Default.MusicNote,
          contentDescription = null,
          modifier = Modifier.size(24.dp),
          tint = MaterialTheme.colorScheme.primary
        )
      }
    },
    trailingContent = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        if (track.loved) {
          Icon(
            imageVector = Icons.Default.Favorite,
            contentDescription = stringResource(R.string.track_loved_description),
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.primary
          )
        }
        Box(modifier = Modifier.wrapContentSize(Alignment.TopEnd)) {
          MoreOptionsButton(onClick = { menuExpanded = true })
          TrackItemMenu(
            expanded = menuExpanded,
            onDismiss = { menuExpanded = false },
            onQueue = onQueue,
            onAddToPlaylist = { addToPlaylist = true },
            showNavigationActions = showNavigationActions,
            onGoToAlbum = goToAlbum,
            onGoToArtist = goToArtist,
            onGoToGenre = goToGenre
          )
        }
      }
    }
  )

  if (addToPlaylist) {
    AddToPlaylistDialog(
      trackPath = track.src,
      onDismiss = { addToPlaylist = false }
    )
  }
}

@Composable
private fun TrackItemMenu(
  expanded: Boolean,
  onDismiss: () -> Unit,
  onQueue: (Queue) -> Unit,
  onAddToPlaylist: () -> Unit,
  showNavigationActions: Boolean,
  onGoToAlbum: (() -> Unit)?,
  onGoToArtist: (() -> Unit)?,
  onGoToGenre: (() -> Unit)?
) {
  DropdownMenu(
    expanded = expanded,
    onDismissRequest = onDismiss
  ) {
    if (showNavigationActions) {
      TrackNavigationMenuItems(
        onGoToAlbum = onGoToAlbum?.let { navigate ->
          {
            onDismiss()
            navigate()
          }
        },
        onGoToArtist = onGoToArtist?.let { navigate ->
          {
            onDismiss()
            navigate()
          }
        },
        onGoToGenre = onGoToGenre?.let { navigate ->
          {
            onDismiss()
            navigate()
          }
        }
      )
    }
    DropdownMenuItem(
      text = { Text(stringResource(R.string.menu_queue_next)) },
      onClick = {
        onDismiss()
        onQueue(Queue.Next)
      }
    )
    DropdownMenuItem(
      text = { Text(stringResource(R.string.menu_queue_last)) },
      onClick = {
        onDismiss()
        onQueue(Queue.Last)
      }
    )
    DropdownMenuItem(
      text = { Text(stringResource(CoreUiR.string.add_to_playlist)) },
      onClick = {
        onDismiss()
        onAddToPlaylist()
      }
    )
  }
}

@Composable
private fun LibraryItemMenu(expanded: Boolean, onDismiss: () -> Unit, onQueue: (Queue) -> Unit) {
  DropdownMenu(
    expanded = expanded,
    onDismissRequest = onDismiss
  ) {
    DropdownMenuItem(
      text = { Text(stringResource(R.string.menu_play)) },
      onClick = {
        onDismiss()
        onQueue(Queue.Now)
      }
    )
    DropdownMenuItem(
      text = { Text(stringResource(R.string.menu_queue_next)) },
      onClick = {
        onDismiss()
        onQueue(Queue.Next)
      }
    )
    DropdownMenuItem(
      text = { Text(stringResource(R.string.menu_queue_last)) },
      onClick = {
        onDismiss()
        onQueue(Queue.Last)
      }
    )
  }
}
