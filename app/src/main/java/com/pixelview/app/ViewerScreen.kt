package com.pixelview.app

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ViewerScreen(
    images: List<MediaImage>,
    start: Int,
    onBack: () -> Unit,
    onEdit: (MediaImage) -> Unit,
    onSlideshow: (List<MediaImage>, Int) -> Unit,
    onShare: (MediaImage) -> Unit,
    onRename: (MediaImage) -> Unit,
    onInfo: (MediaImage) -> Unit
) {
    val pager = rememberPagerState(initialPage = start.coerceIn(0, images.lastIndex)) { images.size }
    var bars by remember { mutableStateOf(true) }
    val current = images[pager.currentPage.coerceIn(0, images.lastIndex)]

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 1
        ) { page ->
            ZoomableImage(
                model = images[page].uri,
                modifier = Modifier.fillMaxSize(),
                onTap = { bars = !bars }
            )
        }
        if (bars) {
            Row(
                Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .background(Color(0x99000000))
                    .statusBarsPadding()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Text(
                    "${pager.currentPage + 1}/${images.size}  ${current.name}",
                    color = Color.White,
                    maxLines = 1
                )
            }
            Row(
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(Color(0x99000000))
                    .navigationBarsPadding()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                IconButton(onClick = { onEdit(current) }) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit", tint = Color.White)
                }
                IconButton(onClick = { onSlideshow(images, pager.currentPage) }) {
                    Icon(Icons.Default.Slideshow, contentDescription = "Slideshow", tint = Color.White)
                }
                IconButton(onClick = { onInfo(current) }) {
                    Icon(Icons.Default.Info, contentDescription = "Info", tint = Color.White)
                }
                IconButton(onClick = { onRename(current) }) {
                    Icon(Icons.Default.DriveFileRenameOutline, contentDescription = "Rename", tint = Color.White)
                }
                IconButton(onClick = { onShare(current) }) {
                    Icon(Icons.Default.Share, contentDescription = "Share", tint = Color.White)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SlideshowScreen(images: List<MediaImage>, start: Int, onBack: () -> Unit) {
    val pager = rememberPagerState(initialPage = start.coerceIn(0, images.lastIndex)) { images.size }
    var playing by remember { mutableStateOf(true) }
    var sec by remember { mutableIntStateOf(3) }
    var controls by remember { mutableStateOf(true) }

    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    LaunchedEffect(playing, sec) {
        while (playing && images.size > 1) {
            delay(sec * 1000L)
            pager.animateScrollToPage((pager.currentPage + 1) % images.size)
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
            ZoomableImage(
                model = images[page].uri,
                modifier = Modifier.fillMaxSize(),
                onTap = { controls = !controls }
            )
        }
        if (controls) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.align(Alignment.TopStart).statusBarsPadding()
            ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White) }
            Row(
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(16.dp)
                    .background(Color(0x99000000)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { playing = !playing }) {
                    Icon(
                        if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Play/Pause", tint = Color.White
                    )
                }
                IconButton(onClick = { if (sec > 1) sec-- }) {
                    Icon(Icons.Default.Remove, contentDescription = "Faster", tint = Color.White)
                }
                Text("${sec}s", color = Color.White)
                IconButton(onClick = { if (sec < 30) sec++ }) {
                    Icon(Icons.Default.Add, contentDescription = "Slower", tint = Color.White)
                }
                Text("${pager.currentPage + 1}/${images.size}  ", color = Color.White)
            }
        }
    }
}
