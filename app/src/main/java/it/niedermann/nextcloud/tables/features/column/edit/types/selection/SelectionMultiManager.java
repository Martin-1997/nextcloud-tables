package it.niedermann.nextcloud.tables.features.column.edit.types.selection;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.FragmentManager;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.databinding.ManageSelectionMultiBinding;

public class SelectionMultiManager extends SelectionManager<ManageSelectionMultiBinding> {

    public SelectionMultiManager(@NonNull Context context) {
        super(context);
    }

    public SelectionMultiManager(@NonNull Context context,
                                 @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    public SelectionMultiManager(@NonNull Context context,
                                 @Nullable FragmentManager fragmentManager) {
        super(context, ManageSelectionMultiBinding.inflate(LayoutInflater.from(context)), fragmentManager);
        setup(binding.options, binding.addOption, R.layout.item_manage_option_multi, true);
    }
}
