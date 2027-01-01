package it.niedermann.nextcloud.tables.features.column.edit.types.selection;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.FragmentManager;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.databinding.ManageSelectionSingleBinding;

public class SelectionSingleManager extends SelectionManager<ManageSelectionSingleBinding> {

    public SelectionSingleManager(@NonNull Context context) {
        super(context);
    }

    public SelectionSingleManager(@NonNull Context context,
                                  @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    public SelectionSingleManager(@NonNull Context context,
                                  @Nullable FragmentManager fragmentManager) {
        super(context, ManageSelectionSingleBinding.inflate(LayoutInflater.from(context)), fragmentManager);
        setup(binding.options, binding.addOption, R.layout.item_manage_option_single, false);
        binding.clear.setOnClickListener(v -> {
            model.clearDefaults();
            adapter.notifyDataSetChanged();
            onDefaultChanged();
        });
    }

    @Override
    protected void onDefaultChanged() {
        binding.clear.setVisibility(isEnabled() && model.hasDefault() ? View.VISIBLE : View.INVISIBLE);
    }
}
