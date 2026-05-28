package com.morpho.integration

import android.os.Bundle
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.LifecycleOwner
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.state.StateManager
import java.io.InputStream

/**
 * Simplest Tier: Just extend this activity.
 */
abstract class MorphoActivity : AppCompatActivity() {

    abstract fun getLayoutSource(): InputStream
    abstract fun getCacheKey(): String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val container = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        setContentView(container)

        val delegate = MorphoDelegate(this, container, getLayoutSource(), getCacheKey())
        delegate.bind(this)
    }
}

