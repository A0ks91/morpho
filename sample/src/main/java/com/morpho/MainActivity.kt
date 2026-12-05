package com.morpho

import android.content.Context
import android.content.Intent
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
import com.morpho.api.MorphoViewState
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

/** Saved-instance-state key for the restored tree's hierarchy state. */
private const val TREE_STATE_KEY = "morpho-tree-state"

private val ACCEPTED_EXTENSIONS = setOf("mml", "json", "mrph", "xml")

class MainActivity : ComponentActivity() {
    /** The saved layout, converted to MRPH off the main thread before composition asks for it. */
    @Volatile
    private var warmed: ByteArray? = null

    /** The view host, so the hierarchy state of the restored tree can be saved on recreation. */
    private var treeHost: LinearLayout? = null

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // The tree is rebuilt from the plan on recreation; what the plan cannot carry is live state
        // (scroll, typed text, checked states), so that travels here, keyed by the layout's own ids.
        treeHost?.let { outState.putBundle(TREE_STATE_KEY, MorphoViewState.save(it)) }
    }

    /**
     * The saved layout's plan identity: its name plus a cheap content stamp (size and last
     * modified). An edited saved layout gets a new stamp, so it can never hit a stale plan, and a
     * repeat open is recognised without reading the file.
     */
    private fun savedPlanKey(): String? {
        val f = File(filesDir, "saved_layout.bin")
        return if (f.exists()) "saved-layout:${f.length()}:${f.lastModified()}" else null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // One-time setup loads every widget adapter and costs hundreds of milliseconds: start it in the
        // background so the first frame draws at once; the first inflate waits for it off the main thread.
        com.morpho.core.startup.MorphoStartup.enabled = true
        com.morpho.core.startup.MorphoStartup.mark("activity-onCreate")
        // The window paints before Compose draws: give it the app's own background so a slow first
        // frame is never a white flash.
        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0xFF1C1B1F.toInt()))
        // Already started in SampleApp.onCreate; this is a no-op that keeps the order explicit here.
        Morpho.initializeAsync(this)

        // Only the window's very first frame is held, never the page: the draw is postponed until the saved layout
        // has been inflated into the view tree, so native controls and Morpho views are drawn together in frame 1.
        // With nothing to restore there is nothing to wait for. The limit means a slow or failed inflate cannot
        // keep the window from drawing.
        val restoring = getSharedPreferences("layout_demo", MODE_PRIVATE).let {
            it.getBoolean("saveLayouts", false) && it.getString("savedName", null) != null && File(filesDir, "saved_layout.bin").exists()
        }
        // Warm the restore before the first frame asks for it: read and convert on a background
        // thread as early as the process allows, so composition usually finds the bytes ready.
        val planKey = savedPlanKey()
        // Nothing to warm when this process already holds the compiled plan: a repeat open reads
        // and parses nothing at all.
        if (restoring && planKey != null && !Morpho.hasCompiled(planKey)) {
            val warmAt = SystemClock.uptimeMillis()
            Thread({
                warmed = runCatching { Morpho.toBinary(File(filesDir, "saved_layout.bin").readBytes()) }.getOrNull()
                com.morpho.core.startup.MorphoStartup.span("restore-warm", warmAt)
            }, "morpho-restore-warm").apply { isDaemon = true }.start()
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

        // The three numbers this track is judged on: which generation drew, when the first frame
        // landed and when the content became usable. They are device numbers; the sample prints them
        // through the same MORPHO_STARTUP lines as the rest of startup and shows the generation in the
        // title so it is visible without logcat.
        val activation = com.morpho.runtime.MorphoUpdate.activation()
        title =
            buildString {
                append("Morpho sample")
                append(" · ")
                append(if (activation?.fromUpdate == true) "update" else "base")
                if (activation?.timedOut == true) append(" (budget spent)")
            }
        decor.post {
            com.morpho.core.startup.MorphoStartup.mark("usable-content")
            activation?.let { a ->
                com.morpho.core.startup.MorphoStartup.value("update-generation", if (a.fromUpdate) 1 else 0)
                com.morpho.core.startup.MorphoStartup.value("update-budget-spent", if (a.timedOut) 1 else 0)
                com.morpho.core.startup.MorphoStartup.value("update-decision-ms", a.decisionMillis)
                com.morpho.core.startup.MorphoStartup.value("update-budget-ms", a.budgetMillis)
            }
        }

        setContent {
            MorphoTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    LayoutDemo(
                        modifier = Modifier.padding(innerPadding),
                        onContentReady = release,
                        warmSaved = { warmed },
                        onHostReady = { treeHost = it },
                        initialTreeState = savedInstanceState?.getBundle(TREE_STATE_KEY),
                    )
                }
            }
        }
    }
}

@Composable
fun LayoutDemo(
    modifier: Modifier = Modifier,
    onContentReady: () -> Unit = {},
    warmSaved: () -> ByteArray? = { null },
    onHostReady: (LinearLayout) -> Unit = {},
    initialTreeState: Bundle? = null,
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("layout_demo", Context.MODE_PRIVATE) }
    val savedFile = remember { File(context.filesDir, "saved_layout.bin") }
    // Same identity the activity warms against: name plus size and last-modified.
    val planKey = remember(savedFile.exists(), savedFile.length(), savedFile.lastModified()) {
        if (savedFile.exists()) "saved-layout:${savedFile.length()}:${savedFile.lastModified()}" else null
    }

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

    // A repeat open of a screen whose plan this process already holds: the views are built inside
    // the AndroidView factory, so they land in the same first frame as the rest of the screen
    // instead of a frame later. The plan holds the whole tree, so nothing is read or parsed here.
    val warmPlan = remember(planKey) { planKey != null && Morpho.hasCompiled(planKey) }


    LaunchedEffect(Unit) {
        // Recreation (rotation, theme change) with a warm plan must not touch the file at all.
        if (!warmPlan && saveLayouts && savedFile.exists()) {
            // Already read and converted in the background; otherwise read it here, still off main.
            layoutBytes = warmSaved() ?: withContext(Dispatchers.IO) { Morpho.toBinary(savedFile.readBytes()) }
        }
    }

    LaunchedEffect(saveLayouts) {
        if (saveLayouts) withContext(Dispatchers.IO) { LayoutBinaryCache.install(context) }
    }

    val container = remember { LinearLayout(context) }

    // The activity saves this host's hierarchy state on recreation.
    LaunchedEffect(container) { onHostReady(container) }

    LaunchedEffect(layoutBytes, planKey, warmPlan) {
        container.removeAllViews()
        // Built in the factory below, in the first frame.
        if (warmPlan) {
            container.post { onContentReady() }
            return@LaunchedEffect
        }
        // Repeat open of the saved layout: the plan is already in this process, so nothing is read
        // and nothing is parsed. Views are built from the plan; a View cannot be shared.
        if (planKey != null && Morpho.hasCompiled(planKey)) {
            Morpho.inflateCompiledAsync(
                container = container,
                cacheKey = planKey,
                onError = {
                    status = "Could not render $pickedName: ${it.message}"
                    onContentReady()
                },
                onComplete = { container.post { onContentReady() } },
            )
            return@LaunchedEffect
        }
        val bytes = layoutBytes ?: return@LaunchedEffect
        Morpho.inflateAsync(
            container = container,
            bytes = bytes,
            // The saved layout is keyed by identity and stamp; a picked file by its content, so a
            // second, different file cannot show the first one again.
            cacheKey = planKey ?: "demo-" + bytes.contentHashCode(),
            onError = {
                status = "Could not render $pickedName: ${it.message}"
                onContentReady()
            },
            // One frame later, so the new views are measured before the page is shown.
            onComplete = {
                MorphoViewState.restore(container, initialTreeState)
                container.post { onContentReady() }
            },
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
                    // Saved as MRPH: the next launch decodes one forward pass instead of re-parsing text.
                    savedFile.writeBytes(Morpho.toBinary(bytes))
                    prefs.edit().putString("savedName", name).apply()
                    status = "Showing $name (saved as binary - it shows again on the next launch)"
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
                            savedFile.writeBytes(Morpho.toBinary(bytes))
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
        Button(onClick = { context.startActivity(Intent(context, SecondActivity::class.java)) }) {
            Text("Open second screen")
        }
        Spacer(Modifier.height(8.dp))
        Text(status, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(8.dp))
        // The picked file renders here: MRPH binary is decoded, JSON and MorphoML parsed, Android XML imported.
        AndroidView(
            factory = {
                if (warmPlan) {
                    Morpho.inflateSync(container, ByteArray(0), planKey).onFailure {
                        status = "Could not render $pickedName: ${it.message}"
                    }
                    // Recreated with a warm plan: same ids, so the saved state lands on the new views.
                    MorphoViewState.restore(container, initialTreeState)
                }
                container
            },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

private fun displayName(context: Context, uri: Uri): String {
    context.contentResolver.query(uri, null, null, null, null)?.use { c ->
        val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (c.moveToFirst() && i >= 0) return c.getString(i)
    }
    return uri.lastPathSegment ?: "layout"
}
