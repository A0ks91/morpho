package com.morpho.view.custom

import android.content.Context
import android.graphics.SurfaceTexture
import android.view.TextureView
import com.morpho.core.parser.ViewBlueprint
import java.nio.ByteBuffer
import java.nio.ByteOrder

class MorphoTextureView(context: Context) : TextureView(context), TextureView.SurfaceTextureListener {
    // Shared buffer for Zero-Allocation UI state (1MB should be enough for most UIs)
    private val uiStateBuffer: ByteBuffer = ByteBuffer.allocateDirect(1024 * 1024)
        .order(ByteOrder.nativeOrder())

    private external fun nativeUpdateScene(buffer: ByteBuffer, nodeCount: Int)
    private external fun nativeRender(canvas: Any)

    init {
        System.loadLibrary("morpho")
        surfaceTextureListener = this
        isOpaque = false
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {}
    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {}
    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean = true
    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {}

    fun setContent(blueprint: ViewBlueprint) {
        uiStateBuffer.rewind()
        val count = flattenToBuffer(blueprint, uiStateBuffer)
        nativeUpdateScene(uiStateBuffer, count)
    }

    private fun flattenToBuffer(node: ViewBlueprint, buffer: ByteBuffer): Int {
        var count = 1
        buffer.putInt(node.type.hashCode())
        buffer.putInt(node.layoutParams.margins.left)
        buffer.putInt(node.layoutParams.margins.top)
        buffer.putInt(node.layoutParams.width)
        buffer.putInt(node.layoutParams.height)
        buffer.putInt(node.flags)
        
        for (child in node.children) {
            count += flattenToBuffer(child, buffer)
        }
        return count
    }
}
