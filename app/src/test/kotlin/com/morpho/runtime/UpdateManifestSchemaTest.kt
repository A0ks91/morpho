package com.morpho.runtime

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * Keeps docs/morpho-update-manifest.schema.json in step with the fields [MorphoUpdate]'s manifest
 * parser reads. When the parser gains or drops a field, update the schema and the expected sets here.
 */
@RunWith(RobolectricTestRunner::class)
class UpdateManifestSchemaTest {

    private val schema = JSONObject(File("../docs/morpho-update-manifest.schema.json").readText())

    private fun keys(o: JSONObject): Set<String> {
        val out = HashSet<String>()
        for (k in o.keys()) out += k
        return out
    }

    @Test fun topLevelFieldsMatchTheParser() {
        assertEquals(
            setOf("version", "channel", "minAppVersion", "maxAppVersion", "rollout", "retract", "modules", "layoutPatches"),
            keys(schema.getJSONObject("properties")),
        )
        assertEquals(listOf("version"), schema.getJSONArray("required").let { r -> (0 until r.length()).map { r.getString(it) } })
    }

    @Test fun moduleFieldsMatchTheParser() {
        val module = schema.getJSONObject("definitions").getJSONObject("module")
        assertEquals(
            setOf("name", "version", "entryClass", "sha256", "url", "patchUrl", "patches", "signature"),
            keys(module.getJSONObject("properties")),
        )
        assertEquals(4, module.getJSONArray("required").length())
    }

    @Test fun patchHopFieldsMatchTheParser() {
        val hop = schema.getJSONObject("definitions").getJSONObject("hop")
        assertEquals(setOf("from", "patchUrl"), keys(hop.getJSONObject("properties")))
        assertEquals(2, hop.getJSONArray("required").length())
    }

    @Test fun layoutPatchFieldsMatchTheParser() {
        val defs = schema.getJSONObject("definitions")
        val patch = defs.getJSONObject("layoutPatch")
        assertEquals(setOf("layout", "ops", "sha256", "signature", "clear", "url"), keys(patch.getJSONObject("properties")))
        assertEquals(listOf("layout"), patch.getJSONArray("required").let { r -> (0 until r.length()).map { r.getString(it) } })
        val op = defs.getJSONObject("viewOp")
        assertEquals(setOf("op", "target", "attrs", "layoutParams", "view"), keys(op.getJSONObject("properties")))
        val ops = op.getJSONObject("properties").getJSONObject("op").getJSONArray("enum")
        assertEquals(setOf("set", "remove", "replace"), (0 until ops.length()).map { ops.getString(it) }.toSet())
    }
}
