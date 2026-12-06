package com.morpho.fixtures.java;

import android.content.Context;
import com.morpho.annot.MorphoView;
import com.morpho.core.parser.ViewFrame;
import com.morpho.core.render.Attr;
import com.morpho.view.adapter.ViewAdapter;

@MorphoView(type = "JavaTestView", priority = 20)
public class JavaTestViewAdapter implements ViewAdapter<JavaTestView> {

    @Override
    public JavaTestView createView(Context context) {
        return new JavaTestView(context);
    }

    @Override
    public void applyAttributes(JavaTestView view, ViewFrame frame) {
        Integer titleAttrId = Attr.fromString("title");
        if (titleAttrId != null && titleAttrId != 0) {
            Object titleValue = frame.getAttr(titleAttrId);
            if (titleValue != null) {
                view.setTitle(titleValue.toString());
            }
        }
    }
}
