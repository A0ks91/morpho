package com.morpho.core.state

import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Review round 4 F12 (supertype lookup, ProgressBar) and F13 (truncated stream). */
@RunWith(RobolectricTestRunner::class)
class StateLowsTest {
    private val ctx get() = org.robolectric.RuntimeEnvironment.getApplication()

    @Test fun subclassesUseParentSerializer() {
        assertNotNull(ViewStateRegistry.getSerializer(EditText::class.java))
        assertNotNull(ViewStateRegistry.getSerializer(Button::class.java))
        assertNotNull(ViewStateRegistry.getSerializer(TextView::class.java))
    }

    @Test fun progressBarRoundTrips() {
        val ser = ViewStateRegistry.getSerializer(ProgressBar::class.java)!!
        val a = ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100; progress = 42 }
        val state = ser.serialize(a)
        val b = ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100 }
        ser.deserialize(b, state!!)
        assertEquals(42, b.progress)
    }

    @Test(timeout = 5000) fun truncatedCompressedStateDoesNotHang() {
        val f = Files.createTempDirectory("morpho-trunc").resolve("s.state").toFile()
        StateSyncEngine.writeAtomically(f, mapOf<String, ViewState>("1" to TextState("hello ".repeat(500))))
        val bytes = f.readBytes()
        // keep header (-1, size) but chop the deflate body, patching the declared size to match
        val keep = 8 + 10
        val chopped = bytes.copyOf(keep)
        java.nio.ByteBuffer.wrap(chopped).putInt(4, keep - 8)
        f.writeBytes(chopped)
        val r = StateSyncEngine.readFile(f)
        assertEquals(true, r == null || r.isEmpty())
    }

    @Test fun hugeDeclaredCompressedSizeIsRejectedWithoutAllocating() {
        val f = Files.createTempDirectory("morpho-huge").resolve("s.state").toFile()
        val bos = java.io.ByteArrayOutputStream()
        java.io.DataOutputStream(bos).use { it.writeInt(-1); it.writeInt(2_000_000_000); it.write(ByteArray(16)) }
        f.writeBytes(bos.toByteArray())
        assertNull(StateSyncEngine.readFile(f))
    }

    @Test fun inflateBombIsCapped() {
        val f = Files.createTempDirectory("morpho-bomb").resolve("s.state").toFile()
        val d = java.util.zip.Deflater()
        d.setInput(ByteArray(40 * 1024 * 1024))
        d.finish()
        val out = java.io.ByteArrayOutputStream()
        val chunk = ByteArray(8192)
        while (!d.finished()) out.write(chunk, 0, d.deflate(chunk))
        d.end()
        val body = out.toByteArray()
        val bos = java.io.ByteArrayOutputStream()
        java.io.DataOutputStream(bos).use { it.writeInt(-1); it.writeInt(body.size); it.write(body) }
        f.writeBytes(bos.toByteArray())
        val r = StateSyncEngine.readFile(f)
        assertEquals(true, r == null || r.isEmpty())
    }
}
