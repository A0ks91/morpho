package com.morpho.view

import android.view.View
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.view.BuiltinAdapters
import com.morpho.core.view.ViewFactoryRegistry
import com.morpho.compose.nativeui.NativeMapper
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Unknown views, unknown attrs and garbage values must never crash either path. */
@RunWith(RobolectricTestRunner::class)
class NeverCrashTest {
    private val ctx: android.content.Context = android.view.ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)
    init { BuiltinAdapters.registerAll(ctx) }

    private fun inflate(json: String): View =
        ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream())))

    private val garbage = """"background":"notacolor","alpha":"x","elevation":"qq","cornerRadius":"-5dp","padding":"lots","visibility":"sideways","enabled":"maybe","totallyUnknownAttr":"1","another_one":{"a":1}"""

    @Test fun unknownViewTypeWithChildrenInflates() {
        val v = inflate("""{"version":1,"root":{"type":"HologramView","attributes":{"mystery":"x"},"layoutParams":{"width":"match_parent","height":"match_parent"},
            "children":[{"type":"TextView","attributes":{"text":"hi"},"layoutParams":{"width":"wrap_content","height":"wrap_content"}}]}}""")
        assertNotNull(v)
        assertTrue(v is android.view.ViewGroup && v.childCount == 1)
    }

    @Test fun everyBuiltinTypeSurvivesGarbageAttrs() {
        val types = listOf("AppBarLayout", "AppCompatEditText", "AutoCompleteTextView", "Barrier", "BottomAppBar", "BottomNavigationView", "Button", "CalendarView", "CardView", "CheckBox", "Chip", "ChipGroup", "Chronometer", "CircularProgressIndicator", "CollapsingToolbarLayout", "ConstraintLayout", "CoordinatorLayout", "DatePicker", "DrawerLayout", "EditText", "ExtendedFloatingActionButton", "FlexboxLayout", "FloatingActionButton", "FrameLayout", "GridLayout", "GridView", "Guideline", "HorizontalScrollView", "ImageButton", "ImageView", "LinearLayout", "LinearProgressIndicator", "ListView", "MaterialButton", "MaterialCardView", "MaterialDivider", "MaterialSwitch", "MaterialToolbar", "NavigationView", "NestedScrollView", "NumberPicker", "ProgressBar", "RadioButton", "RadioGroup", "RangeSlider", "RatingBar", "RecyclerView", "ScrollView", "SearchView", "SeekBar", "Slider", "Space", "Spinner", "SwipeRefreshLayout", "Switch", "SwitchCompat", "TabLayout", "TextClock", "TextInputEditText", "TextInputLayout", "TextView", "TimePicker", "ToggleButton", "Toolbar", "View", "ViewFlipper")
        types.forEach { assertNotNull("$it not registered", ViewFactoryRegistry.getAdapter(it)) }
        assertTrue("expected many builtin types, got ${types.size}", types.size > 40)
        val failures = mutableListOf<String>()
        for (t in types) {
            try {
                inflate("""{"version":1,"root":{"type":"$t","attributes":{$garbage},"layoutParams":{"width":"banana","height":"10dp","margin":"x"}}}""")
            } catch (e: Throwable) { failures += "$t: ${e.javaClass.simpleName} ${e.message?.take(80)}" }
        }
        assertTrue("types that crashed: $failures", failures.isEmpty())
    }

    @Test fun composePathMapsUnknownTypesAndGarbageWithoutThrowing() {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"HologramView","attributes":{$garbage},"layoutParams":{"width":"banana"},
            "children":[{"type":"Wat","children":[{"type":"TextView","attributes":{"text":"x","gradient":"nonsense(","backgroundPressed":"zzz"}}]}]}}""".byteInputStream())
        assertNotNull(NativeMapper.map(node))
    }
}
