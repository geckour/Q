package com.geckour.q.ui.main.library

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.paging.LoadState
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.filter
import coil3.compose.AsyncImage
import com.geckour.q.R
import com.geckour.q.data.db.DB
import com.geckour.q.data.db.model.Artist
import com.geckour.q.core.model.MediaItem
import com.geckour.q.domain.model.SearchItem
import com.geckour.q.ui.component.QSwitch
import com.geckour.q.ui.compose.QTheme
import com.geckour.q.core.util.getTimeString
import com.geckour.q.util.isAllIncludingTracksDownloadedAsFlow
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private const val HEADER_ITEM_COUNT = 2

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Artists(
    endItemMargin: Dp,
    navController: NavController,
    isSearchActive: MutableState<Boolean>,
    isFavoriteOnly: MutableState<Boolean>,
    query: MutableState<String>,
    result: MutableState<ImmutableList<SearchItem>>,
    keyboardController: SoftwareKeyboardController?,
    onSelectArtist: (item: Artist) -> Unit,
    onDownload: (dropboxPaths: List<String>) -> Unit,
    onInvalidateDownloaded: (artistId: Long) -> Unit,
    initialScrollPosition: Pair<Int, Int>,
    scrollToTop: Long,
    onScrollPositionUpdated: (newIndex: Int, newOffset: Int) -> Unit,
    onToggleFavorite: (mediaItem: MediaItem?) -> MediaItem?,
    onSearchItemClicked: (item: SearchItem) -> Unit,
    onSearchItemLongClicked: (item: SearchItem) -> Unit,
    searchSpotify: suspend (query: String) -> List<SearchItem>,
) {
    val coroutineScope = rememberCoroutineScope()
    val db = DB.getInstance(LocalContext.current)
    val listState = rememberLazyListState()
    val pager = remember {
        Pager(
            config = PagingConfig(pageSize = 30, enablePlaceholders = true),
            initialKey = (initialScrollPosition.first - HEADER_ITEM_COUNT).coerceAtLeast(0)
        ) {
            db.artistDao().getAllOrientedAlbumAsPagingSource()
        }
    }
    val lazyPagingItems =
        (if (isFavoriteOnly.value) {
            pager.flow.map { pagingData -> pagingData.filter { it.isFavorite } }
        } else pager.flow)
            .collectAsLazyPagingItems()

    ScrollPositionEffect(
        listState = listState,
        initialScrollPosition = initialScrollPosition,
        headerItemCount = HEADER_ITEM_COUNT,
        isItemLoaded = { lazyPagingItems.itemSnapshotList.getOrNull(it) != null },
        onScrollPositionUpdated = onScrollPositionUpdated
    )

    ScrollToTopEffect(listState = listState, scrollToTop = scrollToTop)

    LazyColumn(
        state = listState,
        // Fills the screen even where the parent sets no minimum size, or the list shrinks to the
        // widest item in sight and leaves the search bar at the start once it covers the rest.
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            QSearchBar(
                isSearchActive = isSearchActive,
                query = query,
                result = result,
                keyboardController = keyboardController,
                onSearchItemClicked = onSearchItemClicked,
                onSearchItemLongClicked = onSearchItemLongClicked,
                searchSpotify = searchSpotify,
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    text = stringResource(id = R.string.dialog_switch_desc_filter_only_favorite),
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.width(4.dp))
                QSwitch(
                    checked = isFavoriteOnly.value,
                    onCheckedChange = { isFavoriteOnly.value = isFavoriteOnly.value.not() }
                )
            }
        }
        items(lazyPagingItems.itemCount) { index ->
            val artist = lazyPagingItems[index] ?: return@items
            val showDownloadButton by db.artistDao().containDropboxContentAsFlow(artist.id)
                .collectAsState(initial = false)
            val allDownloaded by db.artistDao().isAllIncludingTracksDownloadedAsFlow(artist.id)
                .collectAsState(initial = false)

            Surface(
                color = QTheme.colors.colorBackground,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .containerTransform(artistContainerKey(artist.id))
                    .combinedClickable(
                        onClick = { navController.navigate(route = "albums?artistId=${artist.id}") },
                        onLongClick = { onSelectArtist(artist) }
                    ),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    AsyncImage(
                        model = artist.artworkUriString ?: R.drawable.ic_empty,
                        contentDescription = null,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = artist.title,
                        fontSize = 20.sp,
                        color = QTheme.colors.colorTextPrimary,
                        modifier = Modifier
                            .padding(horizontal = 8.dp)
                            .weight(1f)
                            .width(IntrinsicSize.Max)
                    )
                    Text(
                        text = artist.totalDuration.getTimeString(),
                        fontSize = 12.sp,
                        color = QTheme.colors.colorTextPrimary,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    if (showDownloadButton) {
                        IconButton(
                            onClick = {
                                if (allDownloaded) onInvalidateDownloaded(artist.id)
                                else coroutineScope.launch {
                                    onDownload(db.trackDao().getAllDropboxPathsByArtist(artist.id))
                                }
                            },
                            modifier = Modifier
                                .padding(8.dp)
                                .size(24.dp)
                        ) {
                            Icon(
                                imageVector = if (allDownloaded) Icons.Outlined.DownloadForOffline else Icons.Outlined.Download,
                                contentDescription = null,
                                tint = QTheme.colors.colorTextPrimary
                            )
                        }
                    }
                    IconButton(
                        onClick = { onToggleFavorite(artist) },
                        modifier = Modifier
                            .padding(8.dp)
                            .size(24.dp)
                    ) {
                        Icon(
                            imageVector = if (artist.isFavorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                            contentDescription = null,
                            tint = QTheme.colors.colorTextPrimary
                        )
                    }
                    IconButton(
                        onClick = { onSelectArtist(artist) },
                        modifier = Modifier
                            .padding(8.dp)
                            .size(24.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_option),
                            contentDescription = null,
                            tint = QTheme.colors.colorTextPrimary
                        )
                    }
                }
            }
        }
        if (lazyPagingItems.loadState.append == LoadState.Loading) {
            item {
                CircularWavyProgressIndicator(
                    color = QTheme.colors.colorPrimary,
                    trackColor = QTheme.colors.colorPrimaryStrong,
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentWidth(Alignment.CenterHorizontally)
                        .size(40.dp)
                )
            }
        }
        item {
            Spacer(modifier = Modifier.height(endItemMargin))
        }
    }
}