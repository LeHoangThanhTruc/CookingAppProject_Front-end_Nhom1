package com.example.cookingapp;

import android.widget.TextView;

/** Formats translated UI text using the locale of the view's configuration. */
final class UiText {
    private UiText() { }

    static void set(TextView view, int resource, Object... arguments) {
        view.setText(view.getResources().getString(resource, arguments));
    }
}
