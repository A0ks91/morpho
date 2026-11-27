package fixture

import com.google.devtools.ksp.processing.Dependencies
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.processing.SymbolProcessor
import com.google.devtools.ksp.processing.SymbolProcessorEnvironment
import com.google.devtools.ksp.processing.SymbolProcessorProvider
import com.google.devtools.ksp.symbol.KSAnnotated

/** Emits an annotated adapter on round 1 so the Morpho processor sees it only on round 2. */
class RoundOneProcessor(private val env: SymbolProcessorEnvironment) : SymbolProcessor {
    private var done = false

    override fun process(resolver: Resolver): List<KSAnnotated> {
        if (done) return emptyList()
        done = true
        env.codeGenerator.createNewFile(Dependencies(false), "com.morpho.sample.roundtwo", "RoundTwoViewAdapter")
            .use {
                it.write(
                    """
                    package com.morpho.sample.roundtwo

                    import android.content.Context
                    import android.view.View
                    import com.morpho.annot.MorphoView
                    import com.morpho.view.adapter.ViewAdapter

                    class RoundTwoView(context: Context) : View(context)

                    @MorphoView(type = "RoundTwoView")
                    class RoundTwoViewAdapter : ViewAdapter<RoundTwoView> {
                        override fun createView(context: Context): RoundTwoView = RoundTwoView(context)
                        override fun reset(view: RoundTwoView) {}
                    }
                    """.trimIndent().toByteArray()
                )
            }
        return emptyList()
    }
}

class RoundOneProcessorProvider : SymbolProcessorProvider {
    override fun create(environment: SymbolProcessorEnvironment): SymbolProcessor = RoundOneProcessor(environment)
}
