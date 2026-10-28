package com.morpho.core.state

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.util.SparseArray
import com.morpho.core.parser.ViewBlueprint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object BlueprintHotReloader {
    private const val HOT_RELOAD_PORT = 7890
    private var serverSocket: java.net.ServerSocket? = null
    private val scope = CoroutineScope(Dispatchers.IO)
    private val handlers = Handler(Looper.getMainLooper())
    private val blueprintCache = SparseArray<ViewBlueprint>()
    private val watchers = mutableListOf<() -> Unit>()
    private var isRunning = false
    
    fun start(context: Context) {
        if (isRunning) return
        
        scope.launch {
            try {
                serverSocket = java.net.ServerSocket(HOT_RELOAD_PORT)
                isRunning = true

                while (isRunning) {
                    val client = serverSocket?.accept() ?: break
                    handleClient(client)
                }
            } catch (e: Exception) {
                Log.w("BlueprintHotReloader", "Hot reload server error", e)
            }
        }
    }

    fun stop() {
        isRunning = false
        serverSocket?.close()
        serverSocket = null
    }

    private fun handleClient(client: java.net.Socket) {
        val input = client.getInputStream()
        val buffer = ByteArray(1024)
        val bytesRead = input.read(buffer)
        
        if (bytesRead > 0) {
            val data = String(buffer, 0, bytesRead)
            parseAndReload(data)
        }
        
        client.close()
    }

    private fun parseAndReload(json: String) {
        val parser = com.morpho.core.parser.MoshiStreamingParser()
        try {
            val inputStream = java.io.ByteArrayInputStream(json.toByteArray())
            val node = parser.parse(inputStream)
            val compiler = com.morpho.core.parser.BlueprintCompiler()
            val blueprint = compiler.compile(node)

            val viewId = blueprint.id?.hashCode() ?: 0
            blueprintCache.put(viewId, blueprint)

            notifyWatchers(blueprint)
        } catch (e: Exception) {
            Log.w("BlueprintHotReloader", "Failed to parse and reload blueprint", e)
        }
    }

    fun notifyWatchers(blueprint: ViewBlueprint) {
        handlers.post {
            watchers.forEach { it() }
        }
    }

    fun registerWatcher(callback: () -> Unit) {
        watchers.add(callback)
    }

    fun unregisterWatcher(callback: () -> Unit) {
        watchers.remove(callback)
    }

    fun getBlueprint(viewId: Int): ViewBlueprint? = blueprintCache.get(viewId)
}

object LiveReloadServer {
    private const val RELOAD_PORT = 7890
    private const val RELOAD_URL = "http://localhost:$RELOAD_PORT/reload"
    
    fun sendReload(json: String) {
        try {
            val url = java.net.URL(RELOAD_URL)
            val connection = url.openConnection() as java.net.HttpURLConnection
            connection.requestMethod = "POST"
            connection.doOutput = true

            val output = connection.outputStream
            output.write(json.toByteArray())
            output.flush()
            output.close()

            connection.responseCode
            connection.disconnect()
        } catch (e: Exception) {
            Log.d("LiveReloadServer", "Failed to send reload - server may not be running", e)
        }
    }
}

object BlueprintWatcher {
    private val fileWatchers = mutableMapOf<String, Long>()
    private var isWatching = false
    
    fun watch(directory: String, extensions: List<String> = listOf("json", "morpho")) {
        if (isWatching) return
        isWatching = true
        
        Thread {
            while (isWatching) {
                checkFiles(directory, extensions)
                Thread.sleep(1000)
            }
        }.start()
    }

    fun stopWatching() {
        isWatching = false
    }

    private fun checkFiles(directory: String, extensions: List<String>) {
        val dir = java.io.File(directory)
        
        dir.listFiles()?.forEach { file ->
            if (extensions.any { file.name.endsWith(".$it") }) {
                val lastModified = file.lastModified()
                val key = file.absolutePath
                
                if (fileWatchers[key] != null && fileWatchers[key] != lastModified) {
                    onFileChanged(file)
                }
                
                fileWatchers[key] = lastModified
            }
        }
    }

    private fun onFileChanged(file: java.io.File) {
        val json = file.readText()
        LiveReloadServer.sendReload(json)
    }
}

object DebugHotReload {
    fun enable(context: Context) {
        if (context.packageManager.getApplicationInfo(context.packageName, 0).flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            BlueprintHotReloader.start(context)
            BlueprintWatcher.watch(context.filesDir.absolutePath)
        }
    }

    fun disable() {
        BlueprintHotReloader.stop()
        BlueprintWatcher.stopWatching()
    }
}