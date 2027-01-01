package it.niedermann.nextcloud.tables.features.view.edit;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;

import java.util.function.LongFunction;

import it.niedermann.nextcloud.tables.databinding.ItemViewColumnBinding;

/// Lets the user choose and arrange the columns of a [ViewDraft]
public class ViewColumnsAdapter extends RecyclerView.Adapter<ViewColumnsAdapter.ViewHolder> {

    private final ViewDraft draft;
    private final LongFunction<String> titleProvider;

    public ViewColumnsAdapter(@NonNull ViewDraft draft, @NonNull LongFunction<String> titleProvider) {
        this.draft = draft;
        this.titleProvider = titleProvider;
        setHasStableIds(true);
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(ItemViewColumnBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        final var column = draft.getColumns().get(position);
        final var remoteId = column.column().columnRemoteId();
        holder.binding.column.setOnCheckedChangeListener(null);
        holder.binding.column.setText(titleProvider.apply(remoteId));
        holder.binding.column.setChecked(column.selected());
        holder.binding.column.setOnCheckedChangeListener((button, checked) -> draft.setSelected(remoteId, checked));
    }

    @Override
    public long getItemId(int position) {
        return draft.getColumns().get(position).column().columnRemoteId();
    }

    @Override
    public int getItemCount() {
        return draft.getColumns().size();
    }

    @NonNull
    public ItemTouchHelper createTouchHelper() {
        return new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0) {
            @Override
            public boolean onMove(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder, @NonNull RecyclerView.ViewHolder target) {
                final var from = viewHolder.getBindingAdapterPosition();
                final var to = target.getBindingAdapterPosition();
                if (from == RecyclerView.NO_POSITION || to == RecyclerView.NO_POSITION) {
                    return false;
                }
                draft.moveColumn(from, to);
                notifyItemMoved(from, to);
                return true;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
                // We do not support swipe gestures here
            }
        });
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {

        private final ItemViewColumnBinding binding;

        public ViewHolder(@NonNull ItemViewColumnBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
