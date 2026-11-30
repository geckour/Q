package com.geckour.q.ui.main.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.paging.LoadState
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.filter
import coil3.compose.AsyncImage
import com.geckour.q.R
import com.geckour.q.data.db.DB
import com.geckour.q.core.model.MediaItem
import com.geckour.q.domain.model.SearchItem
import com.geckour.q.domain.model.UiTrack
import com.geckour.q.ui.component.QSwitch
import com.geckour.q.ui.compose.QTheme
import com.geckour.q.util.DownloadState
import com.geckour.q.util.isDownloaded
import com.geckour.q.util.toUiTrack
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.map

private const val HEADER_ITEM_COUNT = 2

@Composable
fun Tracks(
    endItemMargin: Dp,
    albumId: Long = -1,
    genreName: String? = null,
    isSearchActive: MutableState<Boolean>,
    isFavoriteOnly: MutableState<Boolean>,
    query: MutableState<String>,
    result: MutableState<ImmutableList<SearchItem>>,
    keyboardController: SoftwareKeyboardController?,
    changeTopBarTitle: (title: String) -> Unit,
    onTrackSelected: (item: UiTrack) -> Unit,
    onDownload: (item: UiTrack) -> Unit,
    onInvalidateDownloaded: (item: UiTrack) -> Unit,
    initialScrollPosition: Pair<Int, Int>,
    scrollToTop: Long,
    onScrollPositionUpdated: (newIndex: Int, newOffset: Int) -> Unit,
    onToggleFavorite: (mediaItem: MediaItem?) -> MediaItem?,
    onSearchItemClicked: (item: SearchItem) -> Unit,
    onSearchItemLongClicked: (item: SearchItem) -> Unit,
    searchSpotify: suspend (query: String) -> List<SearchItem>,
) {
    val db = DB.getInstance(LocalContext.current)
    val listState = rememberLazyListState()
    val pager = remember {
        Pager(
            config = PagingConfig(pageSize = 20, enablePlaceholders = true),
            initialKey = (initialScrollPosition.first - HEADER_ITEM_COUNT).coerceAtLeast(0)
        ) {
            when {
                albumId > 0 -> db.trackDao().getAllByAlbumAsPagingSource(albumId)
                genreName != null -> db.trackDao().getAllByGenreNameAsPagingSource(genreName)
                else -> db.trackDao().getAllAsPagingSource()
            }
        }
    }
    val lazyPagingItems =
        (if (isFavoriteOnly.value) {
            pager.flow.map { pagingData -> pagingData.filter { it.track.isFavorite } }
        } else pager.flow)
            .collectAsLazyPagingItems()
    val defaultTabBarTitle = stringResource(id = R.string.nav_track)

    LaunchedEffect(albumId, genreName) {
        changeTopBarTitle(
            when {
                albumId > 0 -> db.albumDao().get(albumId)?.album?.title ?: defaultTabBarTitle
                genreName != null -> genreName
                else -> defaultTabBarTitle
            }
        )
    }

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
        items(count = lazyPagingItems.itemCount) { index ->
            val domainTrack = lazyPagingItems[index]?.toUiTrack() ?: return@items

            Surface(
                shadowElevation = 0.dp,
                color = QTheme.colors.colorBackground,
                onClick = { onTrackSelected(domainTrack) }
            ) {
                Row(
                    modifier = Modifier.padding(start = 16.dp, top = 20.dp, end = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                modifier = Modifier.size(48.dp),
                                model = domainTrack.artworkUriString ?: R.drawable.ic_empty,
                                contentDescription = null
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .width(IntrinsicSize.Max)
                                    .padding(horizontal = 12.dp)
                            ) {
                                Text(
                                    text = domainTrack.title,
                                    color = QTheme.colors.colorTextPrimary,
                                    fontSize = 16.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${domainTrack.artist.title} - ${domainTrack.album.title}",
                                    color = QTheme.colors.colorTextPrimary,
                                    fontSize = 12.sp
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.height(20.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.width(48.dp),
                                horizontalArrangement = Arrangement.Center
                            ) {
                                domainTrack.discNum?.let {
                                    Text(
                                        text = it.toString(),
                                        color = QTheme.colors.colorTextPrimary,
                                        fontSize = 10.sp
                                    )
                                    Text(
                                        text = "-",
                                        color = QTheme.colors.colorAccent,
                                        fontSize = 10.sp,
                                        modifier = Modifier.padding(horizontal = 2.dp)
                                    )
                                }
                                domainTrack.trackNum?.let {
                                    Text(
                                        text = it.toString(),
                                        color = QTheme.colors.colorTextPrimary,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                            Text(
                                text = "${domainTrack.codec}・${domainTrack.bitrate}kbps・${domainTrack.sampleRate}kHz",
                                color = QTheme.colors.colorTextPrimary,
                                fontSize = 10.sp,
                                textAlign = TextAlign.End,
                                modifier = Modifier
                                    .weight(1f)
                                    .width(IntrinsicSize.Max),
                            )
                            Text(
                                text = domainTrack.durationString,
                                color = QTheme.colors.colorTextPrimary,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                        }
                    }
                    if (domainTrack.dropboxPath != null) {
                        val downloadChangedCount by DownloadState.changedCount.collectAsState()
                        val isDownloaded = remember(
                            domainTrack.sourcePath,
                            downloadChangedCount
                        ) { domainTrack.isDownloaded }

                        IconButton(
                            onClick = {
                                if (isDownloaded) onInvalidateDownloaded(
                                    domainTrack
                                )
                                else onDownload(domainTrack)
                            },
                            modifier = Modifier
                                .padding(8.dp)
                                .size(24.dp)
                        ) {
                            Icon(
                                imageVector = if (isDownloaded) Icons.Outlined.DownloadForOffline else Icons.Outlined.Download,
                                contentDescription = null,
                                tint = QTheme.colors.colorTextPrimary
                            )
                        }
                    }
                    IconButton(
                        onClick = { onToggleFavorite(domainTrack) },
                        modifier = Modifier
                            .padding(8.dp)
                            .size(24.dp)
                    ) {
                        Icon(
                            imageVector = if (domainTrack.isFavorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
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