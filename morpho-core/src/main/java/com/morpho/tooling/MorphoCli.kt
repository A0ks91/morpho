package com.morpho.tooling

import com.morpho.core.parser.MorphoBinary
import com.morpho.core.parser.MorphoMlParser
import com.morpho.core.parser.MorphoMlWriter
import com.morpho.core.patch.BinaryDelta
import java.io.File
import java.io.PrintStream

/**
 * Command line tool for build machines and scripts. Pure JVM code: no Android classes are needed.
 *
 * ```
 * import-xml  <layout.xml>  <out.morphoml>   Android XML to MorphoML (warnings go to stderr)
 * to-binary   <in.morphoml> <out.mrph>       MorphoML to the MRPH binary
 * to-text     <in.mrph>     <out.morphoml>   MRPH binary back to MorphoML
 * delta       <old.jar> <new.jar> <out.mdlt> small update file for a module
 * apply-delta <old.jar> <in.mdlt> <out.jar>  rebuild the new module (check its SHA-256 before loading!)
 * sha256      <file>                          hash to pin in the app
 * init        <dir>                           new project folder: layout, module skeleton, notes
 * ```
 * Exit code 0 is success, 1 is a failed command, 2 is a usage error.
 */
public object MorphoCli {
    @JvmStatic
    public fun main(args: Array<String>) {
        val code = run(args, System.out, System.err)
        if (code != 0) System.exit(code)
    }

    public fun run(
        args: Array<String>,
        out: PrintStream,
        err: PrintStream,
    ): Int {
        fun usage(): Int {
            err.println("Usage: morpho <import-xml|to-binary|to-text|delta|apply-delta|sha256|init> <files...>")
            return 2
        }
        val cmd = args.firstOrNull() ?: return usage()
        val a = args.drop(1)
        return try {
            when (cmd) {
                "import-xml" -> {
                    if (a.size != 2) return usage()
                    val r = AndroidXmlImporter.import(File(a[0]).readText())
                    r.warnings.forEach { err.println("warning: $it") }
                    File(a[1]).writeText(MorphoMlWriter.write(r.root))
                    out.println("wrote ${a[1]}")
                    0
                }
                "to-binary" -> {
                    if (a.size != 2) return usage()
                    File(a[1]).writeBytes(MorphoBinary.encode(MorphoMlParser().parse(File(a[0]).readText())))
                    out.println("wrote ${a[1]}")
                    0
                }
                "to-text" -> {
                    if (a.size != 2) return usage()
                    File(a[1]).writeText(MorphoMlWriter.write(MorphoBinary.decode(File(a[0]).readBytes())))
                    out.println("wrote ${a[1]}")
                    0
                }
                "delta" -> {
                    if (a.size != 3) return usage()
                    val old = File(a[0]).readBytes()
                    val new = File(a[1]).readBytes()
                    val d = BinaryDelta.diff(old, new)
                    File(a[2]).writeBytes(d)
                    out.println("wrote ${a[2]} (${d.size} bytes instead of ${new.size})")
                    0
                }
                "apply-delta" -> {
                    if (a.size != 3) return usage()
                    val built = BinaryDelta.apply(File(a[0]).readBytes(), File(a[1]).readBytes())
                    File(a[2]).writeBytes(built)
                    out.println("wrote ${a[2]} sha256=${sha256(built)}")
                    0
                }
                "sha256" -> {
                    if (a.size != 1) return usage()
                    out.println(sha256(File(a[0]).readBytes()))
                    0
                }
                "init" -> {
                    if (a.size != 1) return usage()
                    val written = ProjectTemplate.write(File(a[0]))
                    written.forEach { out.println("created $it") }
                    0
                }
                else -> usage()
            }
        } catch (e: Exception) {
            err.println("error: ${e.message ?: e.javaClass.simpleName}")
            1
        }
    }

    private fun sha256(bytes: ByteArray): String = java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}

/** The files `morpho init` writes. It never overwrites a file that already exists. */
public object ProjectTemplate {
    public fun write(dir: File): List<String> {
        val files =
            linkedMapOf(
                "layouts/main.morphoml" to
                    """
                    Column(padding=16, width=match_parent) {
                      Text("Hello @{user.name}", size=18sp, color=#333333)
                      Button("Go", onClick=navigate:detail)
                    }
                    """.trimIndent() + "\n",
                "module/HelloModule.kt" to
                    """
                    package app.module

                    import com.morpho.runtime.ModuleScope
                    import com.morpho.runtime.MorphoModule

                    /** A module is loaded at run time. Build it to a dex jar, hash or sign it, then load it with MorphoModules. */
                    class HelloModule : MorphoModule {
                        override fun install(scope: ModuleScope) {
                            scope.registerService("greeting", "hello")
                        }
                    }
                    """.trimIndent() + "\n",
                "README.md" to
                    """
                    # Morpho project

                    - `layouts/main.morphoml`: your screen. Convert it with `morpho to-binary layouts/main.morphoml main.mrph`.
                    - `module/HelloModule.kt`: a run-time module. Pin its SHA-256 (`morpho sha256 hello.jar`) in the app, or sign it.
                    - Send updates as small files: `morpho delta old.jar new.jar update.mdlt`, then `morpho apply-delta` on the device side.
                    """.trimIndent() + "\n",
            )
        val created = ArrayList<String>()
        for ((rel, text) in files) {
            val f = File(dir, rel)
            if (f.exists()) continue
            f.parentFile?.mkdirs()
            f.writeText(text)
            created += f.path
        }
        return created
    }
}
