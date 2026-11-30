# morpho-material
# SearchBar stroke fallback reads this private field when setStrokeColor is unavailable
-keepclassmembers class com.google.android.material.search.SearchBar { private com.google.android.material.shape.MaterialShapeDrawable backgroundShape; }
-dontwarn com.google.android.material.search.SearchBar
# MorphoTabLayout overrides this package-private method for tabMaxWidth; it must keep its name and not be inlined
-keepclassmembers class com.google.android.material.tabs.TabLayout { int getTabMaxWidth(); }
-keep class com.google.android.material.tabs.MorphoTabLayout { *; }
