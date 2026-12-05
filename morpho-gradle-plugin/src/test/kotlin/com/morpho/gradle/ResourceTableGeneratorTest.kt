package com.morpho.gradle

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResourceTableGeneratorTest {
    private fun rtxt(body: String): File =
        File.createTempFile("rtxt", ".txt").apply { writeText(body); deleteOnExit() }

    @Test fun readsAppAndLibraryLinesAndSkipsStyleables() {
        val f =
            rtxt(
                """
                int color app_red 0x7f060001
                int string lib_name 0x7f0b0002
                int[] styleable Foo { 0x7f010001 }
                int styleable Foo_bar 0
                """.trimIndent(),
            )
        val scan = ResourceTableGenerator.scan(listOf(f)) {}
        assertEquals("7f060001", scan["color"]!!["app_red"])
        assertEquals("7f0b0002", scan["string"]!!["lib_name"])
        assertFalse(scan.containsKey("styleable"))
    }

    @Test fun hostileOrBrokenLinesAreSkippedNotWritten() {
        val warnings = mutableListOf<String>()
        val f = rtxt("int color ok 0x7f060001\nint color x\"->1}fun_evil() 0x7f060002\nint color bad 0xZZ")
        val out = ResourceTableGenerator.render("a.b", ResourceTableGenerator.scan(listOf(f)) { warnings += it })
        assertTrue(out.contains("color ok 7f060001"))
        assertFalse(out.contains("evil"))
        assertEquals(2, warnings.size)
    }

    @Test fun firstIdWinsAndOutputIsSorted() {
        val a = rtxt("int string b 0x7f0b0002\nint string a 0x7f0b0001")
        val b = rtxt("int string a 0x7f0b0099")
        val out = ResourceTableGenerator.render("p", ResourceTableGenerator.scan(listOf(a, b)) {})
        assertTrue(out.indexOf("string a 7f0b0001") < out.indexOf("string b 7f0b0002"))
        assertFalse(out.contains("7f0b0099"))
    }

    @Test fun bigTablesSplitIntoChunksBelowTheClassFileLimit() {
        val body = (1..5000).joinToString("\n") { "int string name_number_$it 0x7f0b${"%04x".format(it)}" }
        val out = ResourceTableGenerator.render("p", ResourceTableGenerator.scan(listOf(rtxt(body))) {})
        val chunkLines = out.lines().filter { it.startsWith("        \"") }
        assertTrue(chunkLines.size > 1)
        assertTrue(chunkLines.all { it.length < 40000 })
    }

    @Test fun anEmptyTableStillRendersKotlinThatCompiles() {
        val out = ResourceTableGenerator.render("p", emptyMap())
        assertTrue(out.contains("arrayOf<String>("))
    }

    @Test fun anUnreadableGroupEntryDropsThatGroupInsteadOfShiftingItsIds() {
        val f =
            File.createTempFile("pub", ".xml").apply {
                deleteOnExit()
                writeText(
                    """
                    <resources>
                      <public-group type="attr" first-id="0x01010a00">
                        <public name="alpha" />
                        <public type="attr" name="broken" id="0x01010a01" />
                        <public name="beta" />
                      </public-group>
                      <public type="string" name="ok" id="0x01040000" />
                    </resources>
                    """.trimIndent(),
                )
            }
        val warnings = mutableListOf<String>()
        val t = ResourceTableGenerator.addAndroid(emptyMap(), f) { warnings += it }
        assertFalse(t.containsKey("android:attr"))
        assertEquals("01040000", t["android:string"]!!["ok"])
        assertEquals(1, warnings.size)
    }

    @Test fun qualifiedNames() {
        assertTrue(ResourceTableGenerator.isQualifiedName("com.example.app"))
        assertFalse(ResourceTableGenerator.isQualifiedName("com..x"))
    }
}

class AndroidTableTest {
    @Test fun readsPublicAndGroupedFrameworkResources() {
        val f =
            File.createTempFile("pub", ".xml").apply {
                deleteOnExit()
                writeText(
                    """
                    <resources>
                      <public type="attr" name="theme" id="0x01010000" />
                      <public-group type="attr" first-id="0x01010a00">
                        <public name="alpha" />
                        <public name="beta" />
                      </public-group>
                      <public type="string" name="ok" id="0x01040000" />
                    </resources>
                    """.trimIndent(),
                )
            }
        val t = ResourceTableGenerator.addAndroid(mapOf("string" to mapOf("mine" to "7f0b0001")), f)
        assertEquals("01010000", t["android:attr"]!!["theme"])
        assertEquals("1010a00", t["android:attr"]!!["alpha"])
        assertEquals("1010a01", t["android:attr"]!!["beta"])
        assertEquals("01040000", t["android:string"]!!["ok"])
        assertEquals("7f0b0001", t["string"]!!["mine"])
        val out = ResourceTableGenerator.render("p", t)
        assertTrue(out.contains("android:attr theme"))
    }
}

class RealSdkTableTest {
    @Test fun realPlatformFileGivesThousandsOfEntries() {
        val sdk = System.getenv("ANDROID_HOME") ?: return
        val xml = File(sdk, "platforms").listFiles()?.map { File(it, "data/res/values/public-final.xml") }?.firstOrNull { it.isFile } ?: return
        val t = ResourceTableGenerator.addAndroid(emptyMap(), xml)
        assertTrue(t["android:attr"]!!.size > 1000)
        assertEquals("01010000", t["android:attr"]!!["theme"])
        assertEquals("0104000a", t["android:string"]!!["ok"])
    }
}
