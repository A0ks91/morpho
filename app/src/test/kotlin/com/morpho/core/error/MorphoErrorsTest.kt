package com.morpho.core.error

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class MorphoErrorsTest {
    @Test fun everyLibraryExceptionIsAMorphoExceptionWithItsCode() {
        assertEquals(MorphoException.Code.PARSE_SYNTAX, com.morpho.core.parser.MorphoMlException("bad", 1, 2).code)
        assertEquals(MorphoException.Code.BINARY_FORMAT, com.morpho.core.parser.MorphoBinaryException("bad").code)
        assertEquals(MorphoException.Code.PATCH, com.morpho.core.patch.PatchException("bad").code)
        assertEquals(MorphoException.Code.INFLATE, com.morpho.api.InflateException("bad").code)
        assertEquals(MorphoException.Code.NETWORK, com.morpho.sdui.SduiException("bad", 500).code)
        assertEquals(MorphoException.Code.MODULE_LOAD, MorphoModuleException(message = "bad").code)
        assertEquals(MorphoException.Code.MODULE_SIGNATURE, MorphoSignatureException("bad").code)
    }

    @Test fun oneCatchGetsThemAll() {
        val all: List<Exception> =
            listOf(
                com.morpho.core.parser.MorphoMlException("a", 1, 1),
                com.morpho.core.parser.MorphoBinaryException("b"),
                com.morpho.core.patch.PatchException("c"),
                com.morpho.api.InflateException("d"),
                com.morpho.sdui.SduiException("e", 404),
                MorphoSignatureException("f"),
            )
        for (e in all) {
            try {
                throw e
            } catch (caught: MorphoException) {
                assertTrue(caught.code.name.isNotEmpty())
            }
        }
    }

    @Test fun parseBlueprintNeverLeaksRawExceptions() {
        val result = com.morpho.api.Morpho.parseBlueprint("this is not a layout at all")
        assertTrue(result.isFailure)
        val e = result.exceptionOrNull()
        assertTrue("expected a MorphoException, got $e", e is MorphoException)
    }


    @Test fun badModuleNameIsAModuleError() {
        try {
            com.morpho.runtime.MorphoModules.load(
                RuntimeEnvironment.getApplication(),
                "bad name!",
                java.io.File.createTempFile("mod", ".jar"),
                "x.Entry",
                "0".repeat(64),
            )
            fail("bad module name must throw")
        } catch (e: MorphoModuleException) {
            assertEquals(MorphoException.Code.MODULE_NAME, e.code)
        }
    }

    @Test fun badManifestEntryIsAnUpdateManifestError() {
        val json = """{"version": 1, "channel": "stable", "modules": [{"name": "a", "version": 1, "entryClass": "x.E", "sha256": "${"0".repeat(64)}", "url": "u", "patchUrl": "p"}]}"""
        com.morpho.runtime.MorphoUpdate.configure(
            com.morpho.runtime.MorphoUpdate.Config(
                endpoint = "endpoint",
                allowUnsigned = true,
                allowedEntryPackages = listOf("x."),
                fetch = { url, _, _ -> if (url == "endpoint") json.toByteArray() else ByteArray(0) },
            ),
        )
        val r = com.morpho.runtime.MorphoUpdate.checkNow(RuntimeEnvironment.getApplication())
        assertEquals(com.morpho.runtime.MorphoUpdate.Status.CHECK_FAILED, r.status)
        assertTrue(r.message!!.contains("url/patchUrl"))
    }
}
