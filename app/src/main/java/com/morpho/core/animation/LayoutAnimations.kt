package com.morpho.core.animation

import android.animation.Animator
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

data class AnimationDef(
    val property: String,
    val from: Float? = null,
    val to: Float,
    val durationMs: Long = 300,
    val delayMs: Long = 0,
    val interpolator: String = "ease_in_out"
)

data class TransitionDef(
    val enter: List<AnimationDef> = emptyList(),
    val exit: List<AnimationDef> = emptyList(),
    val staggerMs: Long = 50
)

object LayoutAnimations {

    private val interpolators = mapOf(
        "linear" to LinearInterpolator(),
        "ease_in" to AccelerateDecelerateInterpolator(),
        "ease_out" to DecelerateInterpolator(),
        "ease_in_out" to AccelerateDecelerateInterpolator(),
        "overshoot" to OvershootInterpolator()
    )

    fun animate(view: View, anim: AnimationDef): Animator {
        val prop = parseProperty(anim.property)
        val animator = ObjectAnimator.ofFloat(view, prop, anim.from ?: getCurrent(view, prop), anim.to)
        animator.duration = anim.durationMs
        animator.startDelay = anim.delayMs
        interpolators[anim.interpolator]?.let { animator.interpolator = it }
        animator.start()
        return animator
    }

    fun animateAll(view: View, animations: List<AnimationDef>): AnimatorSet {
        val set = AnimatorSet()
        set.playTogether(animations.map { animate(view, it) })
        set.start()
        return set
    }

    fun playTransition(view: View, transition: TransitionDef, onEnd: (() -> Unit)? = null) {
        val animators = mutableListOf<Animator>()
        var delay = 0L
        for (anim in transition.enter) {
            val a = animate(view, anim.copy(delayMs = anim.delayMs + delay))
            animators.add(a)
            delay += transition.staggerMs
        }
        val set = AnimatorSet()
        set.playTogether(animators)
        set.addListener(object : Animator.AnimatorListener {
            override fun onAnimationEnd(animation: Animator) { onEnd?.invoke() }
            override fun onAnimationStart(animation: Animator) {}
            override fun onAnimationCancel(animation: Animator) {}
            override fun onAnimationRepeat(animation: Animator) {}
        })
        set.start()
    }

    suspend fun animateSuspend(view: View, anim: AnimationDef) = suspendCancellableCoroutine { cont ->
        val a = animate(view, anim)
        a.addListener(object : Animator.AnimatorListener {
            override fun onAnimationEnd(animation: Animator) { if (cont.isActive) cont.resume(Unit) }
            override fun onAnimationStart(animation: Animator) {}
            override fun onAnimationCancel(animation: Animator) { if (cont.isActive) cont.resume(Unit) }
            override fun onAnimationRepeat(animation: Animator) {}
        })
        cont.invokeOnCancellation { a.cancel() }
    }

    fun parseFromJson(json: Map<String, Any>): TransitionDef {
        val enter = parseAnimationList(json["enter"])
        val exit = parseAnimationList(json["exit"])
        val stagger = (json["staggerMs"] as? Number)?.toLong() ?: 0
        return TransitionDef(enter, exit, stagger)
    }

    private fun parseAnimationList(value: Any?): List<AnimationDef> {
        if (value !is List<*>) return emptyList()
        return value.mapNotNull { item ->
            @Suppress("UNCHECKED_CAST")
            val map = item as? Map<String, Any> ?: return@mapNotNull null
            AnimationDef(
                property = map["property"] as? String ?: "alpha",
                from = (map["from"] as? Number)?.toFloat(),
                to = (map["to"] as? Number)?.toFloat() ?: 1f,
                durationMs = (map["duration"] as? Number)?.toLong() ?: 300,
                delayMs = (map["delay"] as? Number)?.toLong() ?: 0,
                interpolator = map["interpolator"] as? String ?: "ease_in_out"
            )
        }
    }

    private fun parseProperty(name: String): String = when (name) {
        "x" -> "translationX"
        "y" -> "translationY"
        "rotation" -> "rotation"
        "scale_x", "scaleX" -> "scaleX"
        "scale_y", "scaleY" -> "scaleY"
        "alpha" -> "alpha"
        else -> name
    }

    private fun getCurrent(view: View, property: String): Float = when (property) {
        "translationX" -> view.translationX
        "translationY" -> view.translationY
        "rotation" -> view.rotation
        "scaleX" -> view.scaleX
        "scaleY" -> view.scaleY
        "alpha" -> view.alpha
        else -> 0f
    }
}
