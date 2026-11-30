package com.pixelview.app

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun GalleryScreen(
    images: List<MediaImage>,
    loading: Boolean,
    onOpen: (List<MediaImage>, Int) -> Unit,
    onSlideshow: (List<MediaImage>, Int) -> Unit,
    onCompare: (MediaImage, MediaImage) -> Unit,
    onRename: (List<MediaImage>) -> Unit,
    onShare: (List<MediaImage>) -> Unit,
    onRefresh: () -> Unit
) {
    val ctx = LocalContext.current
    var folder by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf(setOf<Long>()) }
    var thumbDp by remember { mutableIntStateOf(110) }

    val folders = remember(images) {
        images.groupingBy { it.folder }.eachCount().toList().sortedBy { it.first.lowercase() }
    }
    val visible = remember(images, folder) {
        if (folder == null) images else images.filter { it.folder == folder }
    }
    val selItems = images.filter { it.id in selected }
    val selecting = selected.isNotEmpty()

    Scaffold(
        containerColor = Color(0xFF101318),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (selecting) "${selected.size} selected"
                        else "${folder ?: "All photos"} (${visible.size})"
                    )
                },
                navigationIcon = {
                    if (selecting) {
                        IconButton(onClick = { selected = emptySet() }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear selection")
                        }
                    }
                },
                actions = {
                    if (!selecting) {
                        IconButton(onClick = {
                            thumbDp = when (thumbDp) { 80 -> 110; 110 -> 150; else -> 80 }
                        }) { Icon(Icons.Default.GridView, contentDescription = "Thumbnail size") }
                        IconButton(onClick = onRefresh) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                        }
                    } else {
                        IconButton(onClick = { onSlideshow(selItems, 0); selected = emptySet() }) {
                            Icon(Icons.Default.Slideshow, contentDescription = "Slideshow")
                        }
                        if (selItems.size == 2) {
                            IconButton(onClick = {
                                onCompare(selItems[0], selItems[1]); selected = emptySet()
                            }) { Icon(Icons.Default.Compare, contentDescription = "Compare") }
                        }
                        IconButton(onClick = { onRename(selItems); selected = emptySet() }) {
                            Icon(Icons.Default.DriveFileRenameOutline, contentDescription = "Rename")
                        }
                        IconButton(onClick = { onShare(selItems); selected = emptySet() }) {
                            Icon(Icons.Default.Share, contentDescription = "Share")
                        }
                    }
                }
            )
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = folder == null,
                        onClick = { folder = null },
                        label = { Text("All (${images.size})") }
                    )
                }
                items(folders) { (name, count) ->
                    FilterChip(
                        selected = folder == name,
                        onClick = { folder = name },
                        label = { Text("$name ($count)") }
                    )
                }
            }
            if (loading && images.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (visible.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No images found", color = Color.Gray)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(thumbDp.dp),
                    contentPadding = PaddingValues(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(visible, key = { it.id }) { img ->
                        val isSel = img.id in selected
                        Box(
                            Modifier
                                .aspectRatio(1f)
                                .combinedClickable(
                                    onClick = {
                                        if (selecting) {
                                            selected = if (isSel) selected - img.id else selected + img.id
                                        } else {
                                            onOpen(visible, visible.indexOf(img))
                                        }
                                    },
                                    onLongClick = {
                                        selected = if (isSel) selected - img.id else selected + img.id
                                    }
                                )
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(ctx).data(img.uri).size(300).crossfade(true).build(),
                                contentDescription = img.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (isSel) {
                                Box(
                                    Modifier.fillMaxSize().background(Color(0x662B8CFF)),
                                    contentAlignment = Alignment.TopEnd
                                ) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier
                                            .padding(4.dp)
                                            .background(Color(0xFF2B8CFF))
                                            .size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
