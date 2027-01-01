package it.niedermann.nextcloud.tables.features.column.edit.types.selection;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.LayoutRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.FragmentManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewbinding.ViewBinding;

import it.niedermann.nextcloud.tables.database.entity.attributes.SelectionAttributes;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.features.column.edit.types.ColumnEditView;

/// Common base for columns with selection options
abstract class SelectionManager<T extends ViewBinding> extends ColumnEditView<T> {

    protected SelectionOptionsModel model;
    protected SelectionOptionAdapter adapter;
    private View addOption;

    protected SelectionManager(@NonNull Context context) {
        super(context);
    }

    protected SelectionManager(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    protected SelectionManager(@NonNull Context context,
                               @NonNull T binding,
                               @Nullable FragmentManager fragmentManager) {
        super(context, binding, fragmentManager);
    }

    protected void setup(@NonNull RecyclerView options,
                         @NonNull View addOption,
                         @LayoutRes int itemLayout,
                         boolean multipleDefaults) {
        this.addOption = addOption;
        model = new SelectionOptionsModel(multipleDefaults);
        adapter = new SelectionOptionAdapter(itemLayout, model, this::onDefaultChanged);
        options.setAdapter(adapter);
        addOption.setOnClickListener(v -> {
            model.add();
            adapter.notifyItemInserted(model.size() - 1);
        });
    }

    protected void onDefaultChanged() {
        // Can be overridden
    }

    @NonNull
    @Override
    public FullColumn getFullColumn() {
        fullColumn.setSelectionOptions(model.getOptionsToSave());
        fullColumn.setDefaultSelectionOptions(model.getDefaultsToSave());
        fullColumn.getColumn().setSelectionAttributes(new SelectionAttributes());
        return super.getFullColumn();
    }

    @Override
    public void setFullColumn(@NonNull FullColumn fullColumn) {
        super.setFullColumn(fullColumn);
        model.set(fullColumn.getSelectionOptions(), fullColumn.getDefaultSelectionOptions());
        if (isCreateMode() && model.size() == 0) {
            model.add();
        }
        adapter.notifyDataSetChanged();
        onDefaultChanged();
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        adapter.setEnabled(enabled);
        addOption.setEnabled(enabled);
        onDefaultChanged();
    }
}
