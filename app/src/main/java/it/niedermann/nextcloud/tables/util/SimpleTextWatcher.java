package it.niedermann.nextcloud.tables.util;

import android.text.Editable;
import android.text.TextWatcher;

import androidx.annotation.NonNull;

/// Runs something after the text has been changed
public class SimpleTextWatcher implements TextWatcher {

    private final Runnable onChanged;

    public SimpleTextWatcher(@NonNull Runnable onChanged) {
        this.onChanged = onChanged;
    }

    @Override
    public void beforeTextChanged(CharSequence s, int start, int count, int after) {
    }

    @Override
    public void onTextChanged(CharSequence s, int start, int before, int count) {
    }

    @Override
    public void afterTextChanged(Editable s) {
        onChanged.run();
    }
}
