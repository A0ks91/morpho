package com.morpho.fixtures.java;

import android.view.View;
import com.morpho.annot.AttrType;
import com.morpho.annot.MorphoAttr;

@MorphoAttr(value = "javaColor", type = AttrType.COLOR)
class JavaColorAttr {
    public static final int ID = 1003;
    public static void apply(View view, int color) {}
}

class JavaAttrConstants {
    @MorphoAttr(value = "javaDimension", type = AttrType.DIMENSION)
    public static final int JAVA_DIMENSION = 1004;

    @MorphoAttr(value = "javaFloat", type = AttrType.FLOAT)
    public static final float JAVA_FLOAT = 1005;
}
