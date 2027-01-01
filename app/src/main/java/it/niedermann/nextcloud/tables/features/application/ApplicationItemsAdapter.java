package it.niedermann.nextcloud.tables.features.application;

import android.annotation.SuppressLint;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.databinding.ItemApplicationItemBinding;

/// Lists the content of an application
public class ApplicationItemsAdapter extends RecyclerView.Adapter<ApplicationItemsAdapter.ViewHolder> {

    private final List<ApplicationItem> items = new ArrayList<>();
    private final Consumer<ApplicationItem> onClick;

    public ApplicationItemsAdapter(@NonNull Consumer<ApplicationItem> onClick) {
        this.onClick = onClick;
    }

    @SuppressLint("NotifyDataSetChanged")
    public void setItems(@NonNull List<ApplicationItem> items) {
        this.items.clear();
        this.items.addAll(items);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(ItemApplicationItemBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        final var item = items.get(position);
        holder.binding.emoji.setText(item.emoji());
        holder.binding.title.setText(item.title());
        holder.binding.type.setText(item.node().isView() ? R.string.application_type_view : R.string.application_type_table);
        holder.binding.getRoot().setOnClickListener(v -> onClick.accept(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {

        private final ItemApplicationItemBinding binding;

        public ViewHolder(@NonNull ItemApplicationItemBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
