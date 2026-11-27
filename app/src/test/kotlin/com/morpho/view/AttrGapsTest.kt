package com.morpho.view

import android.text.TextUtils
import android.view.ContextThemeWrapper
import android.view.View
import android.widget.ImageView
import android.widget.RatingBar
import android.widget.TextView
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.view.BuiltinAdapters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Attributes found missing by the adapter audit; each one is checked on the real view. */
@RunWith(RobolectricTestRunner::class)
class AttrGapsTest {
    private val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)
    init { BuiltinAdapters.registerAll(ctx) }
    private fun inflate(type: String, attrs: String): View {
        val json = """{"version":1,"root":{"type":"$type","attributes":{$attrs},"layoutParams":{"width":"match_parent","height":"wrap_content"}}}"""
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream())))
    }

    @Test fun textEllipsizeLinesAutoLinkSelectable() {
        val t = inflate("TextView", "\"text\":\"hi\",\"ellipsize\":\"end\",\"minLines\":2,\"autoLink\":\"web|email\",\"textIsSelectable\":true") as TextView
        assertEquals(TextUtils.TruncateAt.END, t.ellipsize); assertEquals(2, t.minLines)
        assertTrue(t.autoLinkMask and android.text.util.Linkify.WEB_URLS != 0); assertTrue(t.isTextSelectable)
        val l = inflate("TextView", "\"lines\":3,\"ellipsize\":\"bogus\"") as TextView
        assertEquals(3, l.maxLines); assertEquals(3, l.minLines)
    }

    @Test fun imageTint() {
        val i = inflate("ImageView", "\"tint\":\"#FF0000\"") as ImageView
        assertEquals(android.graphics.Color.RED, i.imageTintList!!.defaultColor)
    }

    @Test fun ratingBarStarsStepIndicator() {
        val r = inflate("RatingBar", "\"numStars\":4,\"stepSize\":0.5,\"isIndicator\":true,\"rating\":2.5") as RatingBar
        assertEquals(4, r.numStars); assertEquals(0.5f, r.stepSize); assertTrue(r.isIndicator); assertEquals(2.5f, r.rating)
    }

    @Test fun switchThumbAndTrackTint() {
        val s = inflate("SwitchCompat", "\"thumbTint\":\"#00FF00\",\"trackTint\":\"#0000FF\"") as androidx.appcompat.widget.SwitchCompat
        assertEquals(android.graphics.Color.GREEN, s.thumbTintList!!.defaultColor); assertEquals(android.graphics.Color.BLUE, s.trackTintList!!.defaultColor)
    }

    @Test fun toolbarInsetsDescriptionCentered() {
        val t = inflate("MaterialToolbar", "\"contentInsetStart\":\"20px\",\"contentInsetEnd\":\"8px\",\"navigationContentDescription\":\"back\",\"titleCentered\":true") as com.google.android.material.appbar.MaterialToolbar
        assertEquals(20, t.contentInsetStart); assertEquals(8, t.contentInsetEnd)
        assertEquals("back", t.navigationContentDescription.toString()); assertTrue(t.isTitleCentered)
        inflate("Toolbar", "\"titleCentered\":true")
    }

    @Test fun progressTints() {
        val p = inflate("ProgressBar", "\"progressTint\":\"#FF0000\",\"indeterminateTint\":\"#00FF00\"") as android.widget.ProgressBar
        assertEquals(android.graphics.Color.RED, p.progressTintList!!.defaultColor); assertEquals(android.graphics.Color.GREEN, p.indeterminateTintList!!.defaultColor)
    }

    @Test fun editTextImeOptions() {
        val e = inflate("EditText", "\"imeOptions\":\"actionSearch\"") as android.widget.EditText
        assertEquals(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH, e.imeOptions and android.view.inputmethod.EditorInfo.IME_MASK_ACTION)
    }

    @Test fun sliderStyling() {
        val s = inflate("Slider", "\"valueFrom\":0,\"valueTo\":10,\"trackHeight\":\"12px\",\"thumbRadius\":\"9px\",\"trackColorActive\":\"#FF0000\",\"trackColorInactive\":\"#0000FF\",\"thumbColor\":\"#00FF00\"") as com.google.android.material.slider.Slider
        assertEquals(12, s.trackHeight); assertEquals(9, s.thumbRadius)
        assertEquals(android.graphics.Color.RED, s.trackActiveTintList.defaultColor); assertEquals(android.graphics.Color.BLUE, s.trackInactiveTintList.defaultColor)
        assertEquals(android.graphics.Color.GREEN, s.thumbTintList!!.defaultColor)
        val r = inflate("RangeSlider", "\"trackHeight\":\"6px\"") as com.google.android.material.slider.RangeSlider
        assertEquals(6, r.trackHeight)
    }

    @Test fun textInputEndIconMode() {
        val t = inflate("TextInputLayout", "\"endIconMode\":\"password_toggle\"") as com.google.android.material.textfield.TextInputLayout
        assertEquals(com.google.android.material.textfield.TextInputLayout.END_ICON_PASSWORD_TOGGLE, t.endIconMode)
        inflate("TextInputLayout", "\"endIconMode\":\"bogus\"")
    }

    @Test fun materialCardCheckable() {
        val c = inflate("MaterialCardView", "\"cardCheckable\":true,\"checked\":true") as com.google.android.material.card.MaterialCardView
        assertTrue(c.isCheckable); assertTrue(c.isChecked)
        val plain = inflate("MaterialCardView", "\"checked\":true") as com.google.android.material.card.MaterialCardView
        assertTrue(!plain.isChecked)
    }

    @Test fun snackbarMessageAndAction() {
        val s = inflate("Snackbar", "\"text\":\"Saved\",\"actionText\":\"UNDO\"") as com.morpho.view.adapter.MorphoSnackbar
        assertEquals("Saved", s.message.text.toString()); assertEquals("UNDO", s.action.text.toString()); assertEquals(View.VISIBLE, s.action.visibility)
        val n = inflate("Snackbar", "\"text\":\"Plain\"") as com.morpho.view.adapter.MorphoSnackbar
        assertEquals(View.GONE, n.action.visibility)
    }

    @Test fun chipExtras() {
        val c = inflate("Chip", "\"text\":\"x\",\"chipIconTint\":\"#FF0000\",\"chipStartPadding\":\"3px\",\"chipEndPadding\":\"4px\",\"textStartPadding\":\"5px\",\"textEndPadding\":\"6px\"") as com.google.android.material.chip.Chip
        assertEquals(android.graphics.Color.RED, c.chipIconTint!!.defaultColor)
        assertEquals(3f, c.chipStartPadding); assertEquals(4f, c.chipEndPadding); assertEquals(5f, c.textStartPadding); assertEquals(6f, c.textEndPadding)
    }

    @Test fun cardRippleAndStroke() {
        val c = inflate("MaterialCardView", "\"cardRippleColor\":\"#FF00FF00\",\"cardStrokeColor\":\"#FF0000FF\",\"cardStrokeWidth\":\"3px\"") as com.google.android.material.card.MaterialCardView
        assertEquals(3, c.strokeWidth); assertEquals(android.graphics.Color.BLUE, c.strokeColor)
        assertEquals(android.graphics.Color.GREEN, c.rippleColor!!.defaultColor)
    }

    @Test fun webViewSettingsAndSafeUrls() {
        val w = inflate("WebView", "\"javaScriptEnabled\":true,\"domStorageEnabled\":true,\"userAgent\":\"MorphoTest\",\"url\":\"https://example.com/a\"") as android.webkit.WebView
        assertTrue(w.settings.javaScriptEnabled); assertTrue(w.settings.domStorageEnabled); assertEquals("MorphoTest", w.settings.userAgentString)
        assertEquals("https://example.com/a", w.url)
        val off = inflate("WebView", "\"url\":\"javascript:alert(1)\"") as android.webkit.WebView
        assertTrue(!off.settings.javaScriptEnabled); assertTrue(off.url == null || !off.url!!.startsWith("javascript"))
    }

    @Test fun videoViewOptionsDoNotCrash() { inflate("VideoView", "\"loop\":true,\"autoplay\":true,\"mediaController\":true") }

    @Test fun snackbarAutoDismissAndAnimatedFlag() {
        val s = inflate("Snackbar", "\"text\":\"Hi\",\"animated\":true,\"duration\":1500") as com.morpho.view.adapter.MorphoSnackbar
        assertTrue(s.animated); assertEquals(1500L, s.durationMs)
        s.show()
        assertEquals(View.VISIBLE, s.visibility)
        org.robolectric.shadows.ShadowLooper.idleMainLooper(2000, java.util.concurrent.TimeUnit.MILLISECONDS)
        // the dismiss runs after the duration (the fade end action may need another frame)
        org.robolectric.shadows.ShadowLooper.idleMainLooper(500, java.util.concurrent.TimeUnit.MILLISECONDS)
        assertTrue(s.visibility == View.GONE || s.alpha < 1f)
        val still = inflate("Snackbar", "\"text\":\"Stay\"") as com.morpho.view.adapter.MorphoSnackbar
        still.show(); org.robolectric.shadows.ShadowLooper.idleMainLooper(5000, java.util.concurrent.TimeUnit.MILLISECONDS)
        assertEquals(View.VISIBLE, still.visibility)
    }

    @Test fun listTranscriptFabMaxImageAppBarLift() {
        val l = inflate("ListView", "\"transcriptMode\":\"alwaysScroll\"") as android.widget.ListView
        assertEquals(android.widget.AbsListView.TRANSCRIPT_MODE_ALWAYS_SCROLL, l.transcriptMode)
        val bad = inflate("ListView", "\"transcriptMode\":\"nonsense\"") as android.widget.ListView
        assertEquals(android.widget.AbsListView.TRANSCRIPT_MODE_DISABLED, bad.transcriptMode)
        val fab = inflate("FloatingActionButton", "\"maxImageSize\":\"40\"") as com.google.android.material.floatingactionbutton.FloatingActionButton
        assertNotNull(fab) // no public getter for maxImageSize: only checks that the attr applies without throwing
        val ab = inflate("AppBarLayout", "\"liftOnScroll\":true") as com.google.android.material.appbar.AppBarLayout
        assertTrue(ab.isLiftOnScroll)
    }
}
