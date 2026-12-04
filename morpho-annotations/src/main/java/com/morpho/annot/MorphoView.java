package com.morpho.annot;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a class as a Morpho-compatible view adapter.
 * 
 * This annotation is fully compatible with both Kotlin and Java.
 * KSP will generate registration code at compile time.
 * 
 * Example (Java):
 * ```java
 * @MorphoView(type = "CustomCardView", priority = 10)
 * public class CustomCardViewAdapter extends ViewAdapter<CustomCardView> {
 *     @Override
 *     public CustomCardView createView(Context context) {
 *         return new CustomCardView(context);
 *     }
 *     
 *     @Override
 *     public void applyAttributes(CustomCardView view, ViewBlueprint blueprint) {
 *         super.applyAttributes(view, blueprint);
 *         Integer titleAttrId = Attr.forName("title");
 *         if (titleAttrId != null && blueprint.getAttr(titleAttrId) != null) {
 *             view.setTitle(blueprint.getAttr(titleAttrId).toString());
 *         }
 *     }
 * }
 * ```
 * 
 * Example (Kotlin):
 * ```kotlin
 * @MorphoView(type = "CustomCardView", priority = 10)
 * class CustomCardViewAdapter : ViewAdapter<CustomCardView>() {
 *     override fun createView(context: Context) = CustomCardView(context)
 *     
 *     override fun applyAttributes(view: CustomCardView, blueprint: ViewBlueprint) {
 *         super.applyAttributes(view, blueprint)
 *         Attr.forName("title")?.let {
 *             blueprint.getAttr(it)?.toString()?.let { view.setTitle(it) }
 *         }
 *     }
 * }
 * ```
 * 
 * @param type The view type string used in layout JSON (required)
 * @param priority Adapter priority (higher = checked first for unknown types). Default: 0
 * @param attrs List of attribute names this view handles. Default: empty
 */
@Target(ElementType.TYPE)
// CLASS, not SOURCE: a third-party view library's annotations have to survive into its class
// files, because that is the only place Morpho's processor can read them from a dependency.
@Retention(RetentionPolicy.CLASS)
public @interface MorphoView {
    
    /**
     * The view type string used in layout JSON.
     * This is the value used in the "type" field of layout nodes.
     * 
     * @return the view type identifier
     */
    String type();
    
    /**
     * Adapter priority for conflict resolution.
     * Higher values are checked first when multiple adapters
     * claim the same view type.
     * 
     * @return the adapter priority (default: 0)
     */
    int priority() default 0;
    
    /**
     * List of attribute names this view adapter handles.
     * This helps KSP optimize code generation.
     * 
     * @return array of attribute names
     */
    String[] attrs() default {};
}