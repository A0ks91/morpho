package com.morpho.core.view

import android.content.Context
import android.view.ContextThemeWrapper
import com.morpho.tooling.AndroidXmlImporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** A bare view name means the Material version; a fully qualified AppCompat class name keeps meaning AppCompat. */
@RunWith(RobolectricTestRunner::class)
class MaterialOverAppCompatTest {
    private fun ctx(): Context = ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)

    private fun made(type: String, c: Context = ctx()): Class<*> {
        ViewFactoryRegistry.clear()
        BuiltinAdapters.registerAll(c)
        return ViewFactoryRegistry.getAdapter(type)!!.createView(c).javaClass
    }

    @Test fun bareNamesMakeTheMaterialView() {
        val expected =
            mapOf(
                "Button" to "com.google.android.material.button.MaterialButton",
                "TextView" to "com.google.android.material.textview.MaterialTextView",
                "CheckBox" to "com.google.android.material.checkbox.MaterialCheckBox",
                "RadioButton" to "com.google.android.material.radiobutton.MaterialRadioButton",
                "Switch" to "com.google.android.material.materialswitch.MaterialSwitch",
                "EditText" to "com.google.android.material.textfield.TextInputEditText",
                "Toolbar" to "com.google.android.material.appbar.MaterialToolbar",
                "ImageView" to "com.google.android.material.imageview.ShapeableImageView",
                "AutoCompleteTextView" to "com.google.android.material.textfield.MaterialAutoCompleteTextView",
            )
        for ((bare, cls) in expected) assertEquals(bare, cls, made(bare).name)
    }

    @Test fun appCompatNamesStayAppCompat() {
        val expected =
            mapOf(
                "AppCompatButton" to "androidx.appcompat.widget.AppCompatButton",
                "AppCompatTextView" to "androidx.appcompat.widget.AppCompatTextView",
                "AppCompatCheckBox" to "androidx.appcompat.widget.AppCompatCheckBox",
                "AppCompatRadioButton" to "androidx.appcompat.widget.AppCompatRadioButton",
                "SwitchCompat" to "androidx.appcompat.widget.SwitchCompat",
                "AppCompatEditText" to "androidx.appcompat.widget.AppCompatEditText",
                "AppCompatImageView" to "androidx.appcompat.widget.AppCompatImageView",
                "AppCompatToolbar" to "androidx.appcompat.widget.Toolbar",
            )
        for ((name, cls) in expected) assertEquals(name, cls, made(name).name)
    }

    @Test fun aQualifiedAppCompatToolbarKeepsItsOwnTypeName() {
        fun typeOf(tag: String) =
            AndroidXmlImporter.import("""<$tag xmlns:android="http://schemas.android.com/apk/res/android" android:layout_width="match_parent" android:layout_height="wrap_content"/>""").root.type
        assertEquals("AppCompatToolbar", typeOf("androidx.appcompat.widget.Toolbar"))
        assertEquals("Toolbar", typeOf("Toolbar"))
        assertEquals("AppCompatButton", typeOf("androidx.appcompat.widget.AppCompatButton"))
        assertEquals("Button", typeOf("Button"))
    }

    @Test fun bareButtonOnANonMaterialThemeFallsBackToTheFrameworkButton() {
        val plain = ContextThemeWrapper(RuntimeEnvironment.getApplication(), android.R.style.Theme_Holo)
        val cls = made("Button", plain)
        assertTrue(cls.name, cls == android.widget.Button::class.java)
    }
}
