package com.pixelview.app

import android.Manifest
import android.app.RecoverableSecurityException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface Screen {
    data object Gallery : Screen
    data class Viewer(val list: List<MediaImage>, val start: Int) : Screen
    data class Slideshow(val list: List<MediaImage>, val start: Int) : Screen
    data class Compare(val a: MediaImage, val b: MediaImage) : Screen
    data class Edit(val image: MediaImage) : Screen
}

class MainActivity : ComponentActivity() {

    private var pendingAction: (() -> Unit)? = null

    private val writeLauncher =
        registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
            val action = pendingAction
            pendingAction = null
            if (r.resultCode == RESULT_OK) action?.invoke()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                App(this)
            }
        }
    }

    fun share(items: List<MediaImage>) {
        if (items.isEmpty()) return
        val intent = if (items.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = "image/*"
                putExtra(Intent.EXTRA_STREAM, items[0].uri)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "image/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(items.map { it.uri }))
            }
        }
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        startActivity(Intent.createChooser(intent, "Share"))
    }

    /** Renames with the system's "allow this app to modify files?" prompt. */
    fun renameImages(items: List<MediaImage>, newNames: List<String>, done: () -> Unit) {
        val uris = items.map { it.uri }
        val doRename = {
            try {
                ImageRepo.rename(contentResolver, uris, newNames)
                done()
            } catch (e: Exception) {
                Toast.makeText(this, "Rename failed", Toast.LENGTH_SHORT).show()
            }
        }
        if (Build.VERSION.SDK_INT >= 30) {
            pendingAction = doRename
            val sender = MediaStore.createWriteRequest(contentResolver, uris).intentSender
            writeLauncher.launch(IntentSenderRequest.Builder(sender).build())
        } else {
            try {
                ImageRepo.rename(contentResolver, uris, newNames)
                done()
            } catch (e: RecoverableSecurityException) {
                pendingAction = doRename
                writeLauncher.launch(IntentSenderRequest.Builder(e.userAction.actionIntent.intentSender).build())
            } catch (e: Exception) {
                Toast.makeText(this, "Rename failed", Toast.LENGTH_SHORT).show()
            }
        }
    }
}

@Composable
fun App(act: MainActivity) {
    val ctx = LocalContext.current
    val perm = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES
    else Manifest.permission.READ_EXTERNAL_STORAGE

    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(ctx, perm) == PackageManager.PERMISSION_GRANTED)
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }

    var images by remember { mutableStateOf<List<MediaImage>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(granted, reloadKey) {
        if (granted) {
            loading = true
            images = withContext(Dispatchers.IO) { ImageRepo.load(ctx) }
            loading = false
        }
    }

    if (!granted) {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("PixelView needs permission to show your photos.")
            Button(onClick = { permLauncher.launch(perm) }, modifier = Modifier.padding(top = 16.dp)) {
                Text("Allow access")
            }
        }
        return
    }

    val stack = remember { mutableStateListOf<Screen>(Screen.Gallery) }
    var infoFor by remember { mutableStateOf<MediaImage?>(null) }
    var renameFor by remember { mutableStateOf<List<MediaImage>?>(null) }

    BackHandler(enabled = stack.size > 1) { stack.removeAt(stack.lastIndex) }

    when (val s = stack.last()) {
        Screen.Gallery -> GalleryScreen(
            images = images,
            loading = loading,
            onOpen = { list, i -> stack.add(Screen.Viewer(list, i)) },
            onSlideshow = { list, i -> if (list.isNotEmpty()) stack.add(Screen.Slideshow(list, i)) },
            onCompare = { a, b -> stack.add(Screen.Compare(a, b)) },
            onRename = { renameFor = it },
            onShare = { act.share(it) },
            onRefresh = { reloadKey++ }
        )
        is Screen.Viewer -> ViewerScreen(
            images = s.list,
            start = s.start,
            onBack = { stack.removeAt(stack.lastIndex) },
            onEdit = { stack.add(Screen.Edit(it)) },
            onSlideshow = { list, i -> stack.add(Screen.Slideshow(list, i)) },
            onShare = { act.share(listOf(it)) },
            onRename = { renameFor = listOf(it) },
            onInfo = { infoFor = it }
        )
        is Screen.Slideshow -> SlideshowScreen(s.list, s.start) { stack.removeAt(stack.lastIndex) }
        is Screen.Compare -> CompareScreen(s.a, s.b) { stack.removeAt(stack.lastIndex) }
        is Screen.Edit -> EditScreen(
            image = s.image,
            onClose = { stack.removeAt(stack.lastIndex) },
            onSaved = {
                reloadKey++
                stack.removeAt(stack.lastIndex)
            }
        )
    }

    infoFor?.let { InfoDialog(it) { infoFor = null } }

    renameFor?.let { items ->
        RenameDialog(
            count = items.size,
            initialBase = items.first().name.substringBeforeLast('.'),
            onDismiss = { renameFor = null },
            onOk = { base, start ->
                renameFor = null
                val names = items.mapIndexed { i, m ->
                    val ext = m.name.substringAfterLast('.', "")
                    val core = if (items.size == 1) base
                    else "${base}_${(start + i).toString().padStart(3, '0')}"
                    if (ext.isEmpty()) core else "$core.$ext"
                }
                act.renameImages(items, names) {
                    reloadKey++
                    stack.clear()
                    stack.add(Screen.Gallery)
                }
            }
        )
    }
}
