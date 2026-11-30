package com.pixelview.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun InfoDialog(image: MediaImage, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var rows by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    LaunchedEffect(image) {
        rows = withContext(Dispatchers.IO) { ImageRepo.info(ctx, image) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        title = { Text("Image info") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                rows.forEach { (k, v) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                        Text(k, modifier = Modifier.weight(0.4f))
                        Text(v, modifier = Modifier.weight(0.6f))
                    }
                }
            }
        }
    )
}

/** One image: edit the file name. Several images: base name + running number (Holiday_001, Holiday_002 ...). */
@Composable
fun RenameDialog(count: Int, initialBase: String, onDismiss: () -> Unit, onOk: (String, Int) -> Unit) {
    var base by remember { mutableStateOf(initialBase) }
    var start by remember { mutableStateOf("1") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (count == 1) "Rename" else "Rename $count images") },
        text = {
            Column {
                OutlinedTextField(
                    value = base,
                    onValueChange = { base = it.filter { c -> c != '/' && c != '\\' } },
                    label = { Text(if (count == 1) "New name (no extension)" else "Base name") },
                    singleLine = true
                )
                if (count > 1) {
                    OutlinedTextField(
                        value = start,
                        onValueChange = { start = it.filter { c -> c.isDigit() }.take(6) },
                        label = { Text("Start number") },
                        singleLine = true,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = base.isNotBlank(),
                onClick = { onOk(base.trim(), start.toIntOrNull() ?: 1) }
            ) { Text("Rename") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
