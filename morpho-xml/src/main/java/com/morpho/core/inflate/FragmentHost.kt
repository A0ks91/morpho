package com.morpho.core.inflate

import android.view.View
import android.view.ViewGroup
import com.morpho.core.parser.IncludeResolver

/**
 * Creates and attaches the fragments named by `Fragment` nodes. The inflated tree holds an empty
 * container per node, tagged `morpho.fragment:<class>`; this fills them. Needs androidx.fragment at
 * runtime; without it every slot reports a failure and nothing crashes.
 */
@com.morpho.annot.MorphoInternalApi public object FragmentHost {
    /** The class name of each fragment slot under [root], with its container view, in tree order. */
    public fun slots(root: View): List<Pair<ViewGroup, String>> {
        val out = ArrayList<Pair<ViewGroup, String>>()

        fun walk(v: View) {
            val tag = v.tag as? String
            if (v is ViewGroup && tag != null && tag.startsWith(IncludeResolver.FRAGMENT_TAG_PREFIX)) {
                out.add(v to tag.removePrefix(IncludeResolver.FRAGMENT_TAG_PREFIX))
            }
            if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(root)
        return out
    }

    /** One result per slot: the attached fragment, or why it could not be attached. */
    public fun attach(
        root: View,
        activity: Any,
    ): List<Result<Any>> {
        val slots = slots(root)
        if (slots.isEmpty()) return emptyList()
        return try {
            attachWith(slots, activity as androidx.fragment.app.FragmentActivity)
        } catch (t: Throwable) {
            // NoClassDefFoundError when androidx.fragment is absent, ClassCastException for a plain Activity
            slots.map { Result.failure(IllegalStateException("fragments are not available: ${t.javaClass.simpleName}", t)) }
        }
    }

    private fun attachWith(
        slots: List<Pair<ViewGroup, String>>,
        activity: androidx.fragment.app.FragmentActivity,
    ): List<Result<Any>> {
        val fm = activity.supportFragmentManager
        return slots.mapIndexed { index, (container, cls) ->
            try {
                // Deterministic, so a recreated activity finds the fragment the FragmentManager restored for this slot.
                if (container.id == View.NO_ID) container.id = ViewInflator.stableViewId("morpho.fragment.slot:$index:$cls")
                val existing = fm.findFragmentById(container.id)
                if (existing != null) {
                    // After a configuration change the restored fragment had no container yet: recreate its view inside this one.
                    if (existing.view?.parent !== container) {
                        fm.beginTransaction().detach(existing).commitNowAllowingStateLoss()
                        fm.beginTransaction().attach(existing).commitNowAllowingStateLoss()
                    }
                    return@mapIndexed Result.success<Any>(existing)
                }
                val fragment = fm.fragmentFactory.instantiate(activity.classLoader, cls)
                fm
                    .beginTransaction()
                    .replace(
                        container.id,
                        fragment,
                        IncludeResolver.FRAGMENT_TAG_PREFIX + cls,
                    ).commitNowAllowingStateLoss()
                Result.success<Any>(fragment)
            } catch (t: Exception) {
                Result.failure(t)
            }
        }
    }
}
