package it.niedermann.nextcloud.tables.features.column.edit.types.selection;

import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.EditText;

import androidx.annotation.LayoutRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.entity.SelectionOption;
import it.niedermann.nextcloud.tables.features.row.editor.OnTextChangedListener;

class SelectionOptionAdapter extends RecyclerView.Adapter<SelectionOptionAdapter.OptionViewHolder> {

    @LayoutRes
    private final int itemLayout;
    private final SelectionOptionsModel model;
    private final Runnable onDefaultChanged;
    private boolean enabled = true;

    SelectionOptionAdapter(@LayoutRes int itemLayout,
                           @NonNull SelectionOptionsModel model,
                           @NonNull Runnable onDefaultChanged) {
        this.itemLayout = itemLayout;
        this.model = model;
        this.onDefaultChanged = onDefaultChanged;
    }

    void setEnabled(boolean enabled) {
        this.enabled = enabled;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public OptionViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new OptionViewHolder(LayoutInflater.from(parent.getContext()).inflate(itemLayout, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull OptionViewHolder holder, int position) {
        holder.bind(model.get(position));
    }

    @Override
    public int getItemCount() {
        return model.size();
    }

    class OptionViewHolder extends RecyclerView.ViewHolder {

        private final CompoundButton checkbox;
        private final EditText label;
        private final View delete;
        @Nullable
        private TextWatcher labelListener;

        private OptionViewHolder(@NonNull View itemView) {
            super(itemView);
            checkbox = itemView.findViewById(R.id.checkbox);
            label = itemView.findViewById(R.id.label);
            delete = itemView.findViewById(R.id.delete);
        }

        private void bind(@NonNull SelectionOption option) {
            // View holders are reused: Listeners of the previous option must not receive changes of this one
            checkbox.setOnCheckedChangeListener(null);
            if (labelListener != null) {
                label.removeTextChangedListener(labelListener);
            }

            label.setText(option.getLabel());
            checkbox.setChecked(model.isDefault(option));

            labelListener = (OnTextChangedListener) (content, start, before, count) -> option.setLabel(content.toString());
            label.addTextChangedListener(labelListener);
            checkbox.setOnCheckedChangeListener((v, checked) -> {
                model.setDefault(option, checked);
                // Other radio buttons might have to be unchecked
                itemView.post(SelectionOptionAdapter.this::notifyDataSetChanged);
                onDefaultChanged.run();
            });
            delete.setOnClickListener(v -> confirmRemoval(option));

            delete.setVisibility(enabled ? View.VISIBLE : View.GONE);
            checkbox.setEnabled(enabled);
            label.setEnabled(enabled);
        }

        private void confirmRemoval(@NonNull SelectionOption option) {
            if (option.getId() == 0L) {
                remove();
                return;
            }

            final var context = itemView.getContext();
            new MaterialAlertDialogBuilder(context)
                    .setTitle(context.getString(R.string.delete_item, option.getLabel()))
                    .setMessage(R.string.delete_option_message)
                    .setPositiveButton(R.string.simple_delete, (dialog, which) -> remove())
                    .setNegativeButton(android.R.string.cancel, null)
                    .show();
        }

        private void remove() {
            final int position = getBindingAdapterPosition();
            if (position != RecyclerView.NO_POSITION) {
                model.remove(position);
                notifyItemRemoved(position);
                onDefaultChanged.run();
            }
        }
    }
}
