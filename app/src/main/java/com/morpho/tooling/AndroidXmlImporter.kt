package com.morpho.tooling

import android.util.Xml
import com.morpho.core.parser.AccessibilityMetadata
import com.morpho.core.parser.ActionBinding
import com.morpho.core.parser.LayoutNode
import com.morpho.core.parser.MorphoBinary
import com.morpho.core.parser.MorphoMlWriter
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import java.io.InputStream
import java.io.StringReader

/**
 * Converts an Android layout XML file into a Morpho [LayoutNode] tree, which can then be
 * written as MorphoML or the MRPH binary format.
 *
 * One streaming pass over the XML (the platform pull parser), no intermediate DOM.
 *
 * Mapping:
 * - the tag's package is dropped (`android.widget.TextView` is `TextView`)
 * - `android:id="@+id/title"` becomes the node id `title`
 * - `layout_width`, `layout_height`, `layout_weight`, `layout_margin*` go to layout params
 *   (`fill_parent` becomes `match_parent`, `Start`/`End` margins become left/right)
 * - `onClick` becomes a click action with the method name as its action
 * - `contentDescription` goes to accessibility
 * - a value containing `@{...}` is a binding expression
 * - every other `android:` or `app:` attribute becomes a view attribute of the same name;
 *   `true`/`false` and whole numbers become Boolean and Int, everything else stays a string
 * - `tools:` attributes and `xmlns` declarations are design-time only and are skipped
 * - `merge` becomes a FrameLayout; `include`, `fragment` and `ViewStub` cannot be inlined and are
 *   skipped with a warning
 *
 * Warnings are collected in [Result.warnings] instead of failing, so a mostly convertible file
 * still converts.
 */
object AndroidXmlImporter {

    class Result(val root: LayoutNode, val warnings: List<String>)

    fun import(xml: String): Result = run(Xml.newPullParser().also { it.setInput(StringReader(xml)) })

    fun import(stream: InputStream): Result = run(Xml.newPullParser().also { it.setInput(stream, null) })

    fun toMorphoMl(xml: String): String = MorphoMlWriter.write(import(xml).root)

    fun toBinary(xml: String): ByteArray = MorphoBinary.encode(import(xml).root)

    private class Frame(val builder: NodeBuilder) { val children = ArrayList<LayoutNode>(4) }

    private fun run(p: XmlPullParser): Result {
        val warnings = ArrayList<String>()
        val stack = ArrayList<Frame>()
        var root: LayoutNode? = null
        try {
            var event = p.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        val name = simpleName(p.name)
                        if (name == "include" || name == "fragment" || name == "ViewStub" || name == "requestFocus") {
                            if (name != "requestFocus") warnings.add("line ${p.lineNumber}: <${p.name}> cannot be inlined and was skipped")
                            skipSubtree(p)
                        } else {
                            val b = NodeBuilder(if (name == "merge") "FrameLayout" else name)
                            for (i in 0 until p.attributeCount) b.put(p.getAttributeNamespace(i), p.getAttributeName(i), p.getAttributeValue(i), warnings, p.lineNumber)
                            stack.add(Frame(b))
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        val top = stack.removeAt(stack.size - 1)
                        val node = top.builder.build(top.children)
                        if (stack.isEmpty()) root = node else stack[stack.size - 1].children.add(node)
                    }
                }
                event = p.next()
            }
        } catch (e: XmlPullParserException) {
            throw IllegalArgumentException("Invalid layout XML: ${e.message}", e)
        }
        return Result(root ?: throw IllegalArgumentException("Layout XML has no root element"), warnings)
    }

    private fun skipSubtree(p: XmlPullParser) {
        var depth = 1
        while (depth > 0) {
            when (p.next()) {
                XmlPullParser.START_TAG -> depth++
                XmlPullParser.END_TAG -> depth--
                XmlPullParser.END_DOCUMENT -> return
            }
        }
    }

    private const val TOOLS_NS = "http://schemas.android.com/tools"

    private fun simpleName(tag: String): String {
        val dot = tag.lastIndexOf('.')
        return if (dot < 0) tag else tag.substring(dot + 1)
    }

    private class NodeBuilder(val type: String) {
        private val attributes = HashMap<String, Any>(8)
        private var layoutParams: HashMap<String, Any>? = null
        private var bindings: HashMap<String, String>? = null
        private var interaction: HashMap<String, ActionBinding>? = null
        private var description: String? = null
        private var id: String? = null

        fun put(namespace: String?, rawName: String, value: String, warnings: MutableList<String>, line: Int) {
            if (rawName == "xmlns" || rawName.startsWith("xmlns:")) return
            val colon = rawName.indexOf(':')
            val prefix = if (colon < 0) "" else rawName.substring(0, colon)
            if (prefix == "tools" || namespace == TOOLS_NS) return
            val name = if (colon < 0) rawName else rawName.substring(colon + 1)
            when (name) {
                "id" -> id = value.substringAfterLast('/')
                "contentDescription" -> description = value
                "layout_width" -> lp()["width"] = dimension(value)
                "layout_height" -> lp()["height"] = dimension(value)
                "layout_weight" -> value.toFloatOrNull()?.let { lp()["weight"] = it }
                "layout_margin" -> lp()["margin"] = value
                "layout_marginLeft", "layout_marginStart" -> lp()["marginLeft"] = value
                "layout_marginRight", "layout_marginEnd" -> lp()["marginRight"] = value
                "layout_marginTop" -> lp()["marginTop"] = value
                "layout_marginBottom" -> lp()["marginBottom"] = value
                "onClick" -> (interaction ?: HashMap<String, ActionBinding>().also { interaction = it })["onClick"] = ActionBinding(value)
                else ->
                    if (name.startsWith("layout_")) warnings.add("line $line: $rawName has no Morpho equivalent and was skipped")
                    else if (value.contains("@{")) (bindings ?: HashMap<String, String>().also { bindings = it })[name] = value
                    else attributes[name] = typed(value)
            }
        }

        private fun lp(): HashMap<String, Any> = layoutParams ?: HashMap<String, Any>().also { layoutParams = it }

        private fun dimension(v: String): Any = if (v == "fill_parent") "match_parent" else v

        private fun typed(v: String): Any {
            if (v == "true") return true
            if (v == "false") return false
            val c = if (v.isEmpty()) ' ' else v[0]
            if (c.isDigit() || c == '-') v.toIntOrNull()?.let { return it }
            return v
        }

        fun build(children: List<LayoutNode>) = LayoutNode(
            type = type,
            id = id,
            attributes = attributes.takeIf { it.isNotEmpty() },
            layoutParams = layoutParams,
            children = children.takeIf { it.isNotEmpty() },
            interaction = interaction,
            accessibility = description?.let { AccessibilityMetadata(contentDescription = it) },
            bindings = bindings
        )
    }
}
