package com.morpho.tooling

import com.morpho.core.parser.MoshiStreamingParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TypedAutoDetectTest {
    private val plain = """<?xml version="1.0" encoding="utf-8"?>
<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:id="@+id/root"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:orientation="vertical">
    <TextView
        android:id="@+id/t"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:text="Orders" />
</LinearLayout>"""

    private val typed = """<?xml version="1.0" encoding="utf-8"?>
<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:id="is:root"
    android:layout_width="ps:match_parent"
    android:layout_height="ps:match_parent"
    android:orientation="as:vertical">
    <TextView
        android:id="is:t"
        android:layout_width="ps:match_parent"
        android:layout_height="ps:wrap_content"
        android:text="as:Orders" />
</LinearLayout>"""

    @Test fun detectsTypedAndPlain() {
        assertTrue(AndroidXmlImporter.looksTyped(typed))
        assertFalse(AndroidXmlImporter.looksTyped(plain))
    }

    @Test fun parserLoadsBothFormsToTheSameTree() {
        val p = MoshiStreamingParser()
        val a = p.parse(plain.byteInputStream())
        val b = p.parse(typed.byteInputStream())
        assertEquals(a.toString(), b.toString())
        assertEquals(a.children?.size, b.children?.size)
    }
}
