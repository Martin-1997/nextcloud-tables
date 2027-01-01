package it.niedermann.nextcloud.tables.features.importfile;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

import java.util.function.IntConsumer;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.databinding.ItemImportColumnBinding;
import it.niedermann.nextcloud.tables.repository.importer.ColumnMapping;

/// Displays the columns of a file and where their values will be stored
public class ImportColumnsAdapter extends RecyclerView.Adapter<ImportColumnsAdapter.ViewHolder> {

    private final IntConsumer onColumnClicked;
    @Nullable
    private ImportViewModel.State state;

    public ImportColumnsAdapter(@NonNull IntConsumer onColumnClicked) {
        this.onColumnClicked = onColumnClicked;
    }

    public void setState(@NonNull ImportViewModel.State state) {
        this.state = state;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(ItemImportColumnBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        if (state == null) {
            return;
        }

        final var context = holder.binding.getRoot().getContext();
        final var examples = state.preview().getExamples(position);
        holder.binding.title.setText(state.preview().columns().get(position).title());
        holder.binding.examples.setText(examples.isEmpty()
                ? context.getString(R.string.import_no_examples)
                : context.getString(R.string.import_examples, String.join(", ", examples)));
        holder.binding.mapping.setText(getLabel(context, state.mappings().get(position)));
        holder.binding.getRoot().setOnClickListener(v -> {
            final var currentPosition = holder.getBindingAdapterPosition();
            if (currentPosition != RecyclerView.NO_POSITION) {
                onColumnClicked.accept(currentPosition);
            }
        });
    }

    @Override
    public int getItemCount() {
        return state == null ? 0 : state.mappings().size();
    }

    @NonNull
    public static String getLabel(@NonNull Context context, @NonNull ColumnMapping mapping) {
        return switch (mapping) {
            case ColumnMapping.Ignore ignore -> context.getString(R.string.import_mapping_ignore);
            case ColumnMapping.Existing existing ->
                    context.getString(R.string.import_mapping_existing, existing.title());
            case ColumnMapping.Create create ->
                    context.getString(R.string.import_mapping_create, create.dataType().toHumanReadableString(context));
        };
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {

        private final ItemImportColumnBinding binding;

        public ViewHolder(@NonNull ItemImportColumnBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
