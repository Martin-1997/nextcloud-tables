package it.niedermann.nextcloud.tables.features.application;

import android.annotation.SuppressLint;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;
import java.util.function.IntConsumer;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.databinding.ItemApplicationNodeBinding;

/// Lets the user arrange and remove the tables and views of an [ApplicationDraft]
public class ApplicationNodesAdapter extends RecyclerView.Adapter<ApplicationNodesAdapter.ViewHolder> {

    private final ApplicationDraft draft;
    private final IntConsumer onEditPermissions;
    private final Runnable onRemoved;
    private List<ApplicationItem> items = List.of();

    public ApplicationNodesAdapter(@NonNull ApplicationDraft draft, @NonNull IntConsumer onEditPermissions, @NonNull Runnable onRemoved) {
        this.draft = draft;
        this.onEditPermissions = onEditPermissions;
        this.onRemoved = onRemoved;
    }

    /// @param items used to look up the titles
    @SuppressLint("NotifyDataSetChanged")
    public void setItems(@NonNull List<ApplicationItem> items) {
        this.items = items;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(ItemApplicationNodeBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        final var context = holder.itemView.getContext();
        final var node = draft.getNodes().get(position);
        final var item = ApplicationItem.find(node, items);
        final var title = item == null ? context.getString(R.string.application_unknown_item) : ApplicationFormatter.getTitle(item);
        holder.binding.title.setText(title);
        holder.binding.permissions.setText(ApplicationFormatter.getPermissions(context, node));
        holder.binding.remove.setContentDescription(context.getString(R.string.remove_item, title));
        holder.binding.remove.setOnClickListener(v -> {
            final var current = holder.getBindingAdapterPosition();
            if (current != RecyclerView.NO_POSITION) {
                draft.remove(current);
                notifyItemRemoved(current);
                onRemoved.run();
            }
        });
        holder.itemView.setOnClickListener(v -> {
            final var current = holder.getBindingAdapterPosition();
            if (current != RecyclerView.NO_POSITION) {
                onEditPermissions.accept(current);
            }
        });
    }

    @Override
    public int getItemCount() {
        return draft.getNodes().size();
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
                draft.move(from, to);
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

        private final ItemApplicationNodeBinding binding;

        public ViewHolder(@NonNull ItemApplicationNodeBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
