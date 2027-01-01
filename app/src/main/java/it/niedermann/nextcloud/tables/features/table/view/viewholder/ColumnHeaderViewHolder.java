package it.niedermann.nextcloud.tables.features.table.view.viewholder;

import android.view.Gravity;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;

import com.evrencoskun.tableview.adapter.recyclerview.holder.AbstractSorterViewHolder;
import com.evrencoskun.tableview.sort.SortState;

import android.view.View;
import androidx.annotation.Nullable;
import it.niedermann.nextcloud.tables.database.model.SortRule;
import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.entity.Column;
import it.niedermann.nextcloud.tables.databinding.TableviewColumnHeaderBinding;

/**
 * Created by evrencoskun on 1.12.2017.
 */

public class ColumnHeaderViewHolder extends AbstractSorterViewHolder {

    private final TableviewColumnHeaderBinding binding;

    public ColumnHeaderViewHolder(@NonNull TableviewColumnHeaderBinding binding) {
        super(binding.getRoot());
        this.binding = binding;
    }

    /// @param sorting `null` if the user did not sort by this column
    public void bind(@NonNull Column column, @Nullable SortRule sorting) {
        binding.columnHeaderTextView.setGravity(getGravity(column));
        binding.columnHeaderTextView.setText(column.getTitle());
        binding.columnHeaderTextView.setContentDescription(column.getDescription());
        binding.sorting.setVisibility(sorting == null ? View.GONE : View.VISIBLE);
        if (sorting != null) {
            final var context = binding.getRoot().getContext();
            binding.sorting.setRotation(sorting.descending() ? 180 : 0);
            binding.sorting.setContentDescription(context.getString(sorting.descending() ? R.string.sorted_descending : R.string.sorted_ascending));
        }

        binding.getRoot().getLayoutParams().width = LinearLayout.LayoutParams.WRAP_CONTENT;
        binding.getRoot().requestLayout();
    }

    private int getGravity(@NonNull Column column) {
        return switch (column.getDataType()) {
            case NUMBER -> Gravity.CENTER_VERTICAL | Gravity.END;
            case SELECTION_CHECK -> Gravity.CENTER;
            default -> Gravity.CENTER_VERTICAL | Gravity.START;
        };
    }

    @Override
    public void onSortingStatusChanged(@NonNull SortState sortState) {
        super.onSortingStatusChanged(sortState);
        binding.columnHeaderContainer.getLayoutParams().width = LinearLayout.LayoutParams.WRAP_CONTENT;
        binding.columnHeaderTextView.requestLayout();
        binding.columnHeaderContainer.requestLayout();
        itemView.requestLayout();
    }
}
