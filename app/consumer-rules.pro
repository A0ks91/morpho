# Morpho-Friendly Rules

# Keep the public API entry points
-keep class com.morpho.** { public *; }

# Keep all classes registered in ViewFactoryRegistry
-keep class * extends android.view.View {
    public <init>(android.content.Context);
    public <init>(android.content.Context, android.util.AttributeSet);
    public <init>(android.content.Context, android.util.AttributeSet, int);
}

# Keep all ActionHandlers registered in ActionRegistry
-keep class * implements com.morpho.core.events.ActionHandler {
    public <init>();
    public void handle(android.content.Context, android.view.View, com.morpho.core.parser.ActionBinding);
}

# Keep all ViewAdapters
-keep class * implements com.morpho.views.builtin.ViewAdapter {
    *;
}

# Remove unused reflection metadata
-dontwarn com.morpho.**

# Keep Moshi adapters
-keep class com.squareup.moshi.** { *; }
-keepclassmembers class ** {
    @com.squareup.moshi.Json <fields>;
}
