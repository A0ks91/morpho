package com.morpho.tooling

import com.morpho.core.render.Attr
import com.morpho.core.view.BuiltinAdapters
import com.morpho.core.view.ViewFactoryRegistry
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * Keeps docs/morpho-layout.schema.json (used by editors for completion and
 * validation) in step with the code. Regenerate with UPDATE_SCHEMA=1.
 */
@RunWith(RobolectricTestRunner::class)
class LayoutSchemaTest {

    private val candidateTypes = listOf(
        "TextView", "LinearLayout", "ImageView", "Button", "ScrollView", "RecyclerView", "FrameLayout",
        "ConstraintLayout", "CoordinatorLayout", "GridLayout", "HorizontalScrollView", "NestedScrollView",
        "ViewPager2", "Toolbar", "TabLayout", "CardView", "Chip", "ChipGroup", "MaterialButton",
        "ExtendedFloatingActionButton", "BottomNavigationView", "SwitchCompat", "ProgressBar", "ListView",
        "GridView", "RatingBar", "WebView", "EditText", "CheckBox", "RadioButton", "RadioGroup", "Switch",
        "SeekBar", "Spinner", "View", "Space", "NumberPicker", "RelativeLayout", "TableLayout", "VideoView",
        "CalendarView", "SearchView", "AutoCompleteTextView"
    )

    private fun generate(): String {
        BuiltinAdapters.registerAll(RuntimeEnvironment.getApplication())
        val types = candidateTypes.filter { ViewFactoryRegistry.isRegistered(it) }.sorted()
        val attrs = (1..2000).mapNotNull { Attr.nameFor(it) }.distinct().sorted()
        fun arr(items: List<String>) = items.joinToString(",\n        ") { "\"$it\"" }
        return """{
  "${'$'}schema": "http://json-schema.org/draft-07/schema#",
  "title": "Morpho layout",
  "type": "object",
  "required": ["root"],
  "properties": {
    "version": { "type": "integer" },
    "name": { "type": "string" },
    "data": { "type": "object" },
    "root": { "${'$'}ref": "#/definitions/node" }
  },
  "additionalProperties": false,
  "definitions": {
    "node": {
      "type": "object",
      "required": ["type"],
      "properties": {
        "type": {
          "enum": [
        ${arr(types)}
          ]
        },
        "id": { "type": "string" },
        "persistence": { "type": "string" },
        "children": { "type": "array", "items": { "${'$'}ref": "#/definitions/node" } },
        "attributes": {
          "type": "object",
          "propertyNames": { "enum": [
        ${arr(attrs)}
          ] }
        },
        "layoutParams": { "type": "object" },
        "interaction": { "type": "object" },
        "accessibility": { "type": "object" },
        "focusable": { "type": "boolean" },
        "touchMode": { "type": "string" },
        "bindings": { "type": "object", "additionalProperties": { "type": "string" } }
      },
      "additionalProperties": false
    }
  }
}
"""
    }

    @Test fun schemaMatchesCode() {
        val file = File("../docs/morpho-layout.schema.json")
        val generated = generate()
        if (System.getenv("UPDATE_SCHEMA") == "1") file.writeText(generated)
        assertEquals(
            "docs/morpho-layout.schema.json is out of date. Run the tests with UPDATE_SCHEMA=1.",
            generated, file.readText()
        )
    }
}
