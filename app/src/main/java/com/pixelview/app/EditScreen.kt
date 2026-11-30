package com.pixelview.app

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.RotateLeft
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditScreen(image: MediaImage, onClose: () -> Unit, onSaved: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var source by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(image) {
        source = withContext(Dispatchers.IO) { ImageRepo.decode(ctx, image.uri, 4096) }
    }
    val previewSrc = remember(source) { source?.let { ImageRepo.scaleDown(it, 1280) } }

    var tab by remember { mutableIntStateOf(0) }
    var rotation by remember { mutableIntStateOf(0) }
    var flipH by remember { mutableStateOf(false) }
    var cl by remember { mutableFloatStateOf(0f) }
    var ct by remember { mutableFloatStateOf(0f) }
    var cr by remember { mutableFloatStateOf(0f) }
    var cb by remember { mutableFloatStateOf(0f) }
    var percent by remember { mutableIntStateOf(100) }
    var format by remember { mutableStateOf(OutFormat.JPG) }
    var quality by remember { mutableIntStateOf(90) }
    var saving by remember { mutableStateOf(false) }

    val preview = remember(previewSrc, rotation, flipH, cl, ct, cr, cb) {
        previewSrc?.let { ImageRepo.applyEdits(it, EditParams(rotation, flipH, cl, ct, cr, cb, 100), false) }
    }

    val outText = source?.let { s ->
        val swap = rotation % 180 != 0
        val rw = if (swap) s.height else s.width
        val rh = if (swap) s.width else s.height
        val w = (rw * (1f - cl - cr) * percent / 100f).toInt().coerceAtLeast(1)
        val h = (rh * (1f - ct - cb) * percent / 100f).toInt().coerceAtLeast(1)
        "Output: $w x $h px"
    } ?: "Loading..."

    Column(Modifier.fillMaxSize().background(Color(0xFF101318)).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = "Cancel", tint = Color.White) }
            Text("Edit", color = Color.White, modifier = Modifier.weight(1f))
            Text(outText, color = Color.Gray)
            Spacer(Modifier.width(8.dp))
            TextButton(
                enabled = source != null && !saving,
                onClick = {
                    val s = source ?: return@TextButton
                    saving = true
                    scope.launch {
                        val uri = withContext(Dispatchers.IO) {
                            val out = ImageRepo.applyEdits(
                                s, EditParams(rotation, flipH, cl, ct, cr, cb, percent), true
                            )
                            ImageRepo.saveBitmap(ctx, out, image.name.substringBeforeLast('.'), format, quality)
                        }
                        saving = false
                        if (uri != null) {
                            Toast.makeText(ctx, "Saved to Pictures/PixelView", Toast.LENGTH_SHORT).show()
                            onSaved()
                        } else {
                            Toast.makeText(ctx, "Save failed", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            ) {
                Icon(Icons.Default.Check, contentDescription = null)
                Text(if (saving) " Saving..." else " Save copy")
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth().background(Color.Black), contentAlignment = Alignment.Center) {
            preview?.let {
                Image(
                    bitmap = it.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(8.dp)
                )
            }
        }

        TabRow(selectedTabIndex = tab) {
            listOf("Rotate", "Crop", "Resize / Convert").forEachIndexed { i, t ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t, maxLines = 1) })
            }
        }

        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            when (tab) {
                0 -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    IconButton(onClick = { rotation = (rotation + 270) % 360 }) {
                        Icon(Icons.Default.RotateLeft, contentDescription = "Rotate left", tint = Color.White)
                    }
                    IconButton(onClick = { rotation = (rotation + 90) % 360 }) {
                        Icon(Icons.Default.RotateRight, contentDescription = "Rotate right", tint = Color.White)
                    }
                    IconButton(onClick = { flipH = !flipH }) {
                        Icon(Icons.Default.Flip, contentDescription = "Flip", tint = Color.White)
                    }
                }
                1 -> Column {
                    CropSlider("Left", cl) { cl = it }
                    CropSlider("Top", ct) { ct = it }
                    CropSlider("Right", cr) { cr = it }
                    CropSlider("Bottom", cb) { cb = it }
                }
                else -> Column {
                    Text("Size: $percent%", color = Color.White)
                    Slider(value = percent.toFloat(), onValueChange = { percent = it.toInt() }, valueRange = 10f..100f)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutFormat.values().forEach { f ->
                            FilterChip(selected = format == f, onClick = { format = f }, label = { Text(f.label) })
                        }
                    }
                    if (format != OutFormat.PNG) {
                        Text("Quality: $quality", color = Color.White)
                        Slider(value = quality.toFloat(), onValueChange = { quality = it.toInt() }, valueRange = 30f..100f)
                    }
                }
            }
        }
    }
}

@Composable
private fun CropSlider(label: String, value: Float, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, modifier = Modifier.width(56.dp))
        Slider(value = value, onValueChange = onChange, valueRange = 0f..0.45f, modifier = Modifier.weight(1f))
        Text("${(value * 100).toInt()}%", color = Color.Gray, modifier = Modifier.width(40.dp))
    }
}
