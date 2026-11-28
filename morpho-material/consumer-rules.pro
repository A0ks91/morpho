# morpho-material
# SearchBar stroke fallback reads this private field when setStrokeColor is unavailable
-keepclassmembers class com.google.android.material.search.SearchBar { private com.google.android.material.shape.MaterialShapeDrawable backgroundShape; }
-dontwarn com.google.android.material.search.SearchBar
