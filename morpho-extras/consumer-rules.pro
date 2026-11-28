# morpho-extras
# Optional views are created by name when the library is present (OptionalViews)
-keep class androidx.slidingpanelayout.widget.SlidingPaneLayout { <init>(android.content.Context); }
-keep class androidx.viewpager.widget.ViewPager { <init>(android.content.Context); }
-keep class androidx.viewpager.widget.PagerTabStrip { <init>(android.content.Context); }
-keep class androidx.viewpager.widget.PagerTitleStrip { <init>(android.content.Context); }
-keep class androidx.swiperefreshlayout.widget.CircularProgressDrawable { <init>(android.content.Context); }
-dontwarn androidx.slidingpanelayout.**
-dontwarn androidx.viewpager.**
-dontwarn androidx.swiperefreshlayout.**
