package it.niedermann.nextcloud.tables.features.table.view.viewholder.types.relation;

import android.widget.LinearLayout;

import androidx.annotation.NonNull;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.database.model.FullData;
import it.niedermann.nextcloud.tables.databinding.TableviewCellBinding;
import it.niedermann.nextcloud.tables.features.table.view.viewholder.CellViewHolder;
import it.niedermann.nextcloud.tables.repository.defaults.DefaultValueSupplier;
import it.niedermann.nextcloud.tables.util.CellValueFormatter;

/// Displays the label of the linked row
public class RelationViewHolder extends CellViewHolder {

    private final TableviewCellBinding binding;

    public RelationViewHolder(@NonNull TableviewCellBinding binding,
                              @NonNull DefaultValueSupplier defaultValueSupplier) {
        super(binding.getRoot(), defaultValueSupplier);
        this.binding = binding;
    }

    @Override
    public void bind(@NonNull Account account,
                     @NonNull FullData fullData,
                     @NonNull FullColumn fullColumn) {
        binding.data.setText(CellValueFormatter.formatRelation(
                binding.getRoot().getContext(),
                fullColumn,
                fullData.getData().getValue().getRelationRowRemoteId()));

        binding.data.getLayoutParams().width = LinearLayout.LayoutParams.WRAP_CONTENT;
        binding.data.requestLayout();

        binding.getRoot().getLayoutParams().width = LinearLayout.LayoutParams.WRAP_CONTENT;
        binding.getRoot().requestLayout();
    }

    @Override
    public void bindPending() {
        binding.data.setText(R.string.simple_loading);
    }
}
