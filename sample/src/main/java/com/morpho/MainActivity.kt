package com.morpho

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.view.ViewTreeObserver
import android.os.SystemClock
import android.provider.OpenableColumns
import android.widget.LinearLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.morpho.api.Morpho
import com.morpho.core.inflate.LayoutBinaryCache
import com.morpho.ui.theme.MorphoTheme
import java.io.File

/** The formats the picker accepts; the library detects the format from the content, not the name. */
/**
 * How long the window's first frame may be held while a saved layout is restored. Short on
 * purpose: the shell (title, switch, status line) is drawn at once and the restored views appear
 * when they are ready, so a slow restore costs a swap, not a blank window. A hold only ever hides
 * work that finishes inside this budget; past it, drawing the shell beats drawing nothing.
 */
private const val FIRST_FRAME_LIMIT_MS = 150L

private val ACCEPTED_EXTENSIONS = setOf("mml", "json", "mrph", "xml")

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // One-time setup loads every widget adapter and costs hundreds of milliseconds: start it in the
        // background so the first frame draws at once; the first inflate waits for it off the main thread.
        com.morpho.core.startup.MorphoStartup.enabled = true
        com.morpho.core.startup.MorphoStartup.mark("activity-onCreate")
        Morpho.initializeAsync(this)

        // Only the window's very first frame is held, never the page: the draw is postponed until the saved layout
        // has been inflated into the view tree, so native controls and Morpho views are drawn together in frame 1.
        // With nothing to restore there is nothing to wait for. The limit means a slow or failed inflate cannot
        // keep the window from drawing.
        val restoring = getSharedPreferences("layout_demo", MODE_PRIVATE).let {
            it.getBoolean("saveLayouts", false) && it.getString("savedName", null) != null && File(filesDir, "saved_layout.bin").exists()
        }
        var released = !restoring
        val decor = window.decorView
        val start = SystemClock.uptimeMillis()
        com.morpho.core.startup.MorphoStartup.value("restoring", if (restoring) 1 else 0)
        decor.viewTreeObserver.addOnPreDrawListener(
            object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    if (released || SystemClock.uptimeMillis() - start >= FIRST_FRAME_LIMIT_MS) {
                        decor.viewTreeObserver.removeOnPreDrawListener(this)
                        com.morpho.core.startup.MorphoStartup.span("first-frame-hold", start)
                        com.morpho.core.startup.MorphoStartup.mark("first-draw")
                        return true
                    }
                    return false
                }
            },
        )
        val release = {
            if (!released) com.morpho.core.startup.MorphoStartup.span("restore-until-release", start)
            released = true
            decor.invalidate()
        }
        if (restoring) decor.postDelayed({ release() }, FIRST_FRAME_LIMIT_MS)

        setContent {
            MorphoTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    LayoutDemo(
                        modifier = Modifier.padding(innerPadding),
                        onContentReady = release,
                    )
                }
            }
        }
    }
}

@Composable
fun LayoutDemo(modifier: Modifier = Modifier, onContentReady: () -> Unit = {}) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("layout_demo", Context.MODE_PRIVATE) }
    val savedFile = remember { File(context.filesDir, "saved_layout.bin") }

    // The switch's own state persists. On: the picked layout is saved and shows again on the next
    // launch, and the library's binary cache is installed so reopening skips text parsing.
    var saveLayouts by remember { mutableStateOf(prefs.getBoolean("saveLayouts", false)) }
    var pickedName by remember { mutableStateOf(prefs.getString("savedName", null)) }
    // The saved layout is read off the main thread after the first frame, not during composition.
    var layoutBytes by remember { mutableStateOf<ByteArray?>(null) }
    var status by remember {
        mutableStateOf(
            if (saveLayouts && pickedName != null && savedFile.exists()) {
                "Restored saved layout: $pickedName"
            } else {
                "Pick a .mml, .json, .mrph or .xml layout file"
            }
        )
    }

    LaunchedEffect(Unit) {
        if (saveLayouts && savedFile.exists()) {
            layoutBytes = withContext(Dispatchers.IO) { savedFile.readBytes() }
        }
    }

    LaunchedEffect(saveLayouts) {
        if (saveLayouts) withContext(Dispatchers.IO) { LayoutBinaryCache.install(context) }
    }

    val container = remember { LinearLayout(context) }

    LaunchedEffect(layoutBytes) {
        container.removeAllViews()
        val bytes = layoutBytes ?: return@LaunchedEffect
        Morpho.inflateAsync(
            container = container,
            bytes = bytes,
            // Keyed by the content: one fixed key made a second, different file show the first one again.
            cacheKey = "demo-" + bytes.contentHashCode(),
            onError = {
                status = "Could not render $pickedName: ${it.message}"
                onContentReady()
            },
            // One frame later, so the new views are measured before the page is shown.
            onComplete = { container.post { onContentReady() } },
        )
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val name = displayName(context, uri)
        val ext = name.substringAfterLast('.', "").lowercase()
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        when {
            ext !in ACCEPTED_EXTENSIONS -> status = "Unsupported file .$ext - pick .mml, .json, .mrph or .xml"
            bytes == null -> status = "Could not read $name"
            else -> {
                pickedName = name
                layoutBytes = bytes
                status = "Showing $name"
                if (saveLayouts) {
                    savedFile.writeBytes(bytes)
                    prefs.edit().putString("savedName", name).apply()
                    status = "Showing $name (saved - it shows again on the next launch)"
                }
            }
        }
    }

    Column(modifier = modifier.padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Button(onClick = { picker.launch(arrayOf("*/*")) }) { Text("Pick layout file") }
            Spacer(Modifier.width(16.dp))
            Column {
                Text("Save layouts", style = MaterialTheme.typography.bodyLarge)
                Text("show again after close and reopen", style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = saveLayouts,
                onCheckedChange = { on ->
                    saveLayouts = on
                    prefs.edit().putBoolean("saveLayouts", on).apply()
                    if (on) {
                        LayoutBinaryCache.install(context)
                        val bytes = layoutBytes
                        if (bytes != null) {
                            savedFile.writeBytes(bytes)
                            prefs.edit().putString("savedName", pickedName).apply()
                        }
                    } else {
                        savedFile.delete()
                        prefs.edit().remove("savedName").apply()
                    }
                },
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(status, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(8.dp))
        // The picked file renders here: MRPH binary is decoded, JSON and MorphoML parsed, Android XML imported.
        AndroidView(factory = { container }, modifier = Modifier.fillMaxSize())
    }
}

private fun displayName(context: Context, uri: Uri): String {
    context.contentResolver.query(uri, null, null, null, null)?.use { c ->
        val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (c.moveToFirst() && i >= 0) return c.getString(i)
    }
    return uri.lastPathSegment ?: "layout"
}
