package it.niedermann.nextcloud.tables.features.application;

import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.List;

/// Displays all icons which can be chosen for an application
class ApplicationIconAdapter extends BaseAdapter {

    private final List<String> names = ApplicationIcon.getNames();
    private final int size;

    ApplicationIconAdapter(int size) {
        this.size = size;
    }

    @Override
    public int getCount() {
        return names.size();
    }

    @Override
    public String getItem(int position) {
        return names.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
        final ImageView view;
        if (convertView instanceof ImageView imageView) {
            view = imageView;
        } else {
            view = new ImageView(parent.getContext());
            view.setLayoutParams(new AbsListView.LayoutParams(size, size));
            view.setScaleType(ImageView.ScaleType.CENTER);
        }
        view.setImageResource(ApplicationIcon.getDrawable(getItem(position)));
        // The names are only available in English
        view.setContentDescription(getItem(position));
        return view;
    }
}
