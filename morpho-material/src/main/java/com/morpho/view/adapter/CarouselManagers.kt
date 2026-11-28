package com.morpho.view.adapter

import com.google.android.material.carousel.CarouselLayoutManager
import com.google.android.material.carousel.CarouselStrategy
import com.google.android.material.carousel.FullScreenCarouselStrategy
import com.google.android.material.carousel.HeroCarouselStrategy
import com.google.android.material.carousel.MultiBrowseCarouselStrategy
import com.google.android.material.carousel.UncontainedCarouselStrategy

/**
 * Material Carousel as a list layout: `layoutManager="carousel"` (multi-browse) or one of `multibrowse`, `hero`,
 * `uncontained`, `fullscreen`. `orientation` and `reverseLayout` apply as for the other managers.
 */
@com.morpho.annot.MorphoInternalApi public object CarouselManagers {
    private val strategies: Map<String, () -> CarouselStrategy> =
        mapOf(
            "carousel" to { MultiBrowseCarouselStrategy() },
            "multibrowse" to { MultiBrowseCarouselStrategy() },
            "hero" to { HeroCarouselStrategy() },
            "uncontained" to { UncontainedCarouselStrategy() },
            "fullscreen" to { FullScreenCarouselStrategy() },
        )

    public fun register() {
        for ((name, strategy) in strategies) {
            ListLayoutManagers.register(
                name,
                CarouselLayoutManager::class.java,
                { (it as CarouselLayoutManager).orientation },
            ) { _, orientation, _, _ -> CarouselLayoutManager(strategy(), orientation) }
        }
    }
}
