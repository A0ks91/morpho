package com.morpho.view.adapter

import androidx.recyclerview.widget.RecyclerView
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class RecyclerResetTest {
    @Test fun resetPutsTheDefaultItemAnimatorBack() {
        val adapter = RecyclerViewAdapter()
        val rv = adapter.createView(RuntimeEnvironment.getApplication())
        rv.itemAnimator = null
        rv.setHasFixedSize(true)
        adapter.reset(rv)
        assertNotNull(rv.itemAnimator)
    }

    @Test fun thePoolResetsARecyclerViewWhenItIsRecycled() {
        val ctx = RuntimeEnvironment.getApplication()
        com.morpho.core.view.ViewFactoryRegistry.clear(); com.morpho.core.view.BuiltinAdapters.registerAll(ctx)
        com.morpho.core.pool.ViewPool.reset()
        val rv = RecyclerViewAdapter().createView(ctx)
        rv.itemAnimator = null
        rv.adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            override fun onCreateViewHolder(p: android.view.ViewGroup, t: Int) = object : RecyclerView.ViewHolder(android.view.View(p.context)) {}
            override fun onBindViewHolder(h: RecyclerView.ViewHolder, i: Int) {}
            override fun getItemCount() = 0
        }
        com.morpho.core.pool.ViewPool.reset(rv)
        org.junit.Assert.assertNull(rv.adapter)
        assertNotNull(rv.itemAnimator)
    }
}
