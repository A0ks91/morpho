package com.morpho.core.inflate
import androidx.core.util.isEmpty

import android.content.Context
import android.view.ContextThemeWrapper
import android.view.View
import android.view.ViewGroup
import androidx.core.util.size
import com.morpho.core.interaction.AccessibilityInjector
import com.morpho.core.interaction.InteractionController
import com.morpho.core.lifecycle.PersistenceMode
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.LayoutParamsBlueprint
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.ViewFrame
import com.morpho.core.pool.ViewPool
import com.morpho.core.render.Attr
import com.morpho.core.view.ViewFactoryRegistry
import com.morpho.view.adapter.ViewAdapter

@com.morpho.annot.MorphoInternalApi public class ViewInflator(
    private val context: Context,
) {
    private val interactionController = InteractionController()

    /**
     * InteractionController.bind is what installs a node's events and what clears the ones a recycled view still
     * carries, so it cannot simply be skipped when the node declares none. It is skipped only when the node
     * declares nothing *and* the view carries nothing: the common case, where it would have looked up a tag to
     * find nothing and cleared nothing.
     */
    @com.morpho.annot.MorphoInternalApi
    public fun shouldBindInteractions(
        view: View,
        frame: ViewFrame,
    ): Boolean = frame.interactKeys.isNotEmpty() || MorphoTags.getInteractionData(view) != null

    private fun bindInteractions(
        view: View,
        frame: ViewFrame,
    ) {
        if (!shouldBindInteractions(view, frame)) return
        interactionController.bind(view, frame)
    }

    /** View ids in the tree being inflated, so two different ids sharing one View id fail loudly. */
    private var seenIds: ViewIdSet? = null

    /** One compiler per inflator: a document's roots share it instead of each root building its own. */
    private val compiler: BlueprintCompiler by lazy { BlueprintCompiler() }

    /** Style id -> themed context. A ContextThemeWrapper is immutable for a given style, so one serves every node that names it. */
    private val themeContexts = HashMap<String, Context>()

    /**
     * Inflates one node. A [ViewFrame] is all it takes: a compiled blueprint and a node read straight from a plan
     * document both go through here, and nothing in this path needs the blueprint's own fields.
     */
    public fun inflate(frame: ViewFrame): View {
        seenIds = ViewIdSet()
        val view =
            try {
                inflateInternal(frame)
            } finally {
                seenIds = null
            }
        com.morpho.core.view.ViewHooks
            .afterInflate(view)
        return view
    }

    /**
     * Inflates every root of a multi-root document, in declaration order. Each root is its own
     * tree with its own view ids, so they can be attached, patched and rolled back separately.
     */
    public fun inflateDocument(document: com.morpho.core.parser.LayoutDocument): List<View> =
        document.roots.map { inflate(compiler.compile(it)) }

    /**
     * Inflates the root carrying [rootId]. A root id the document does not have fails loudly
     * instead of inflating some other root.
     */
    public fun inflateRoot(
        document: com.morpho.core.parser.LayoutDocument,
        rootId: String,
    ): View {
        val root =
            document.root(rootId)
                ?: throw com.morpho.core.error.MorphoException(
                    com.morpho.core.error.MorphoException.Code.MISSING_ROOT,
                    "This layout has no root with id $rootId; roots are ${document.roots.mapNotNull { it.id }}",
                )
        return inflate(compiler.compile(root))
    }

    public companion object {
        /** Stable, positive View.id derived from a blueprint id string. */
        public fun stableViewId(blueprintId: String): Int {
            val h = blueprintId.hashCode() and 0x7FFFFFFF
            return if (h == 0) 1 else h
        }

        /** Returns [view] and the children Morpho inflated into it to the pool, deepest first; a view's own internal children stay. */
        @com.morpho.annot.MorphoInternalApi public fun release(view: View) {
            if (view is ViewGroup) {
                val baseline = MorphoTags.getChildBaseline(view) ?: view.childCount
                for (i in view.childCount - 1 downTo baseline) release(view.getChildAt(i))
                MorphoTags.removeMorphoChildren(view)
            }
            com.morpho.core.dispatch.EventDispatcher
                .evictView(view)
            val type = MorphoTags.getViewType(view)
            if (type != null) ViewPool.release(type, view)
        }

        /** Visibility, focusable and clickable from the blueprint flags; shared by inflate and patch. */
        @com.morpho.annot.MorphoInternalApi public fun applyStateFlags(
            view: View,
            blueprint: ViewFrame,
        ) {
            val vis =
                when ((blueprint.flags shr 2) and 0x3) {
                    1 -> View.INVISIBLE
                    2 -> View.GONE
                    else -> View.VISIBLE
                }
            // A ViewStub inflates when made visible and throws without a ViewGroup parent; it stays GONE until attached.
            if (view.visibility != vis && !(view is android.view.ViewStub && view.parent !is android.view.ViewGroup)) view.visibility = vis
            if (view.isFocusable != blueprint.isFocusable()) view.isFocusable = blueprint.isFocusable()
            if (view.isClickable != blueprint.isClickable()) view.isClickable = blueprint.isClickable()
        }
    }

    private fun inflateInternal(blueprint: ViewFrame): View {
        val prof = InflateProfile.enabled
        var mark = if (prof) System.nanoTime() else 0L
        val blueprintId = blueprint.id
        blueprintId?.let { checkUniqueViewId(it) }
        val resolvedContext = resolveThemeContext(blueprint)
        // One adapter lookup for the whole node: the pool needs it to construct, this method needs it to apply.
        @Suppress("UNCHECKED_CAST")
        val adapter = ViewFactoryRegistry.getAdapterOrFallback(blueprint.type) as? ViewAdapter<View>
        val view =
            ViewPool.acquire(
                resolvedContext,
                blueprint.type,
                blueprint.id,
                blueprint.persistence == PersistenceMode.PERSISTENT,
                com.morpho.view.adapter.PostChildrenAttrs
                    .wantedIndex(blueprint),
                blueprint.children.size,
                adapter?.constructionOverlay(blueprint) ?: 0,
                adapter,
            )
        if (prof) {
            val now = System.nanoTime()
            InflateProfile.add(blueprint.type, InflateProfile.ACQUIRE, now - mark)
            InflateProfile.countNode(blueprint.type)
            mark = now
        }

        // Pooled-view fast path: keyed by MorphoTags, never the default tag
        // slot (review round 1 #10). Requires a non-null id: with a null id the
        // null==null match let ANY widget with internal children (the pickers)
        // take this shortcut on its first inflate, skipping visibility,
        // focusable and clickable (full review F7).
        // Only a view already showing this exact blueprint can skip its children: a persistent view
        // kept by id can come back with different content, and its old children would stay on screen.
        if (blueprintId != null &&
            view.id == stableViewId(blueprintId) &&
            MorphoTags.getAppliedFrame(view) === blueprint &&
            ((view as? ViewGroup)?.childCount ?: 0) > 0
        ) {
            if (prof) InflateProfile.countReused(blueprint.type)
            adapter?.applyAttributes(view, blueprint)
            applyStateFlags(view, blueprint)
            bindInteractions(view, blueprint)
            AccessibilityInjector.inject(view, blueprint)
            RenderNodeFastPath.applyIfMarked(view, blueprint)
            (view as? ViewGroup)?.let {
                com.morpho.view.adapter.PostChildrenAttrs
                    .apply(it, blueprint)
            }
            MorphoTags.setAppliedFrame(view, blueprint)
            return view
        }

        MorphoTags.setViewType(view, blueprint.type)

        // StateManager save/restore keys off View.id; without this the whole
        // state-persistence path was a silent no-op (deep review D9).
        view.id = blueprintId?.let { stableViewId(it) } ?: View.NO_ID

        if (adapter == null) {
            throw com.morpho.core.error.MorphoInflateException("No adapter registered for this view type", null, com.morpho.core.error.ErrorContext(viewType = blueprint.type, viewId = blueprintId), com.morpho.core.error.MorphoException.Code.INFLATE_NO_ADAPTER)
        }

        // Simplified - both branches did the same thing
        adapter.applyAttributes(view, blueprint)
        if (prof) {
            val now = System.nanoTime()
            InflateProfile.add(blueprint.type, InflateProfile.APPLY, now - mark)
            mark = now
        }

        applyStateFlags(view, blueprint)
        if (prof) {
            val now = System.nanoTime()
            InflateProfile.add(blueprint.type, InflateProfile.STATE, now - mark)
            mark = now
        }

        bindInteractions(view, blueprint)
        if (prof) {
            val now = System.nanoTime()
            InflateProfile.add(blueprint.type, InflateProfile.INTERACT, now - mark)
            mark = now
        }
        AccessibilityInjector.inject(view, blueprint)
        RenderNodeFastPath.applyIfMarked(view, blueprint)
        if (prof) {
            val now = System.nanoTime()
            InflateProfile.add(blueprint.type, InflateProfile.A11Y, now - mark)
            mark = now
        }

        if (view is ViewGroup) {
            // Children already present on a fresh view are its own internals
            // (a picker's spinner); only children Morpho inflated may go.
            if (MorphoTags.getChildBaseline(view) == null) {
                MorphoTags.setChildBaseline(view, view.childCount)
            }
            MorphoTags.removeMorphoChildren(view)

            if (com.morpho.core.view.ViewHooks
                    .buildChildren(view, blueprint)
            ) {
                // a view set built the children itself (TabLayout builds tabs from the blueprint)
            } else {
                for (childBlueprint in blueprint.children) {
                    val childView = inflateInternal(childBlueprint)
                    view.addView(childView, createLayoutParams(view, childBlueprint.layoutParams))
                }
            }
            com.morpho.view.adapter.PostChildrenAttrs
                .apply(view, blueprint)
        }

        if (prof) InflateProfile.add(blueprint.type, InflateProfile.CHILDREN, System.nanoTime() - mark)
        MorphoTags.setAppliedFrame(view, blueprint)
        return view
    }

    private fun checkUniqueViewId(id: String) {
        val seen = seenIds ?: return
        val viewId = stableViewId(id)
        val other = seen.add(viewId, id)
        if (other != null) {
            throw com.morpho.core.error.MorphoInflateException(
                "Two blueprint ids map to the same View id ($viewId)",
                null,
                com.morpho.core.error.ErrorContext(viewId = id, expected = "unique ids", actual = "\"$other\" and \"$id\" collide", hint = "Rename \"$id\" or \"$other\"."),
                com.morpho.core.error.MorphoException.Code.INFLATE_DUPLICATE_ID,
            )
        }
    }

    private fun resolveThemeContext(blueprint: ViewFrame): Context {
        // Runs for every view: bail out before any lookup when the node holds nothing. A frame reports its key
        // capacity without allocating, which is what the old attrs.isEmpty() check did for a blueprint.
        if (blueprint.keyCapacity() == 0) return context
        val themeRef = blueprint.getAttr(themeAttrId())?.toString() ?: return context
        // Resolve @style/Name through the context's own resources
        // (review round 1: MorphoResources was KSP-generated, now gone).
        themeContexts[themeRef]?.let { return it }
        val name = themeRef.removePrefix("@style/")
        val id =
            com.morpho.core.render.MorphoResources
                .idOf(context, "@style/$name")
        if (id == 0) return context
        val themed = ContextThemeWrapper(context, id)
        themeContexts[themeRef] = themed
        return themed
    }

    private fun themeAttrId(): Int {
        val cached = themeId
        if (cached != 0) return cached
        return Attr.fromString("theme").also { themeId = it }
    }

    @Volatile private var themeId = 0

    @com.morpho.annot.MorphoInternalApi public fun createLayoutParams(
        parent: ViewGroup,
        blueprint: LayoutParamsBlueprint,
    ): ViewGroup.LayoutParams {
        // Default params case: fresh instance every time (review round 1 #12:
        // the old shared/cached LayoutParams were mutated in place by parents).
        if (blueprint.isDefaultShape()) return LayoutParamsFactory.createDefault(parent)
        return LayoutParamsFactory.create(parent, blueprint, ::stableViewId)
    }

    private fun LayoutParamsBlueprint.isDefaultShape(): Boolean =
        width == LayoutParamsBlueprint.WRAP_CONTENT &&
            height == LayoutParamsBlueprint.WRAP_CONTENT &&
            margins == com.morpho.core.parser.Margins.ZERO &&
            weight == 0f &&
            gravity == -1 &&
            extras == null
}
