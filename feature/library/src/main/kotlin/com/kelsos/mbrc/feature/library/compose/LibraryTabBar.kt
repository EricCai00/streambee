package com.kelsos.mbrc.feature.library.compose

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private const val FIXED_TAB_LIMIT = 4

@Composable
fun LibraryTabBar(
  tabs: List<LibraryTab>,
  selectedTabIndex: Int,
  onTabClick: (Int) -> Unit,
  modifier: Modifier = Modifier
) {
  val tabContent: @Composable () -> Unit = {
    tabs.forEachIndexed { index, tab ->
      Tab(
        selected = selectedTabIndex == index,
        onClick = { onTabClick(index) },
        text = {
          Text(
            text = stringResource(tab.titleResId),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      )
    }
  }

  if (tabs.size <= FIXED_TAB_LIMIT) {
    PrimaryTabRow(
      selectedTabIndex = selectedTabIndex,
      modifier = modifier.fillMaxWidth(),
      tabs = tabContent
    )
  } else {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
      PrimaryScrollableTabRow(
        selectedTabIndex = selectedTabIndex,
        // Keep the same starting alignment and tab width as the four-tab layout.
        edgePadding = 0.dp,
        minTabWidth = maxWidth / FIXED_TAB_LIMIT,
        tabs = tabContent
      )
    }
  }
}
