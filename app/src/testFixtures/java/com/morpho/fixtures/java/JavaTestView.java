package com.morpho.fixtures.java;

import android.content.Context;
import android.view.View;

public class JavaTestView extends View {

    private String title = "";
    private String subtitle = "";

    public JavaTestView(Context context) {
        super(context);
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public void setSubtitle(String subtitle) {
        this.subtitle = subtitle;
    }

    public String getTitle() {
        return title;
    }

    public String getSubtitle() {
        return subtitle;
    }
}
