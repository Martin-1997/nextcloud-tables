package it.niedermann.nextcloud.tables.features.row.editor.type.relation;

import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.widget.ArrayAdapter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.text.Collator;
import java.util.Comparator;
import java.util.Optional;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.database.model.FullData;
import it.niedermann.nextcloud.tables.databinding.EditRelationBinding;
import it.niedermann.nextcloud.tables.features.row.editor.type.DataEditView;
import it.niedermann.nextcloud.tables.util.CellValueFormatter;

/// Choose one of the rows of the linked table. Typing filters the rows.
public class RelationEditor extends DataEditView<EditRelationBinding> {

    private FullColumn fullColumn;
    private boolean settingText = false;

    public RelationEditor(@NonNull Context context) {
        super(context, EditRelationBinding.inflate(LayoutInflater.from(context)));
    }

    public RelationEditor(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs, EditRelationBinding.inflate(LayoutInflater.from(context)));
    }

    public RelationEditor(@NonNull Context context, @NonNull FullColumn fullColumn) {
        super(context, EditRelationBinding.inflate(LayoutInflater.from(context)), fullColumn.getColumn());
        this.fullColumn = fullColumn;

        final var collator = Collator.getInstance();
        final var options = fullColumn.getRelationOptions().stream()
                .map(option -> new Option(option.getRowRemoteId(), getLabel(option.getRowRemoteId())))
                .sorted(Comparator.comparing(Option::label, collator::compare))
                .toList();

        binding.relationWrapper.setHint(column.getTitle());
        binding.relation.setAdapter(new ArrayAdapter<>(context, R.layout.item_option, options));
        binding.relation.setThreshold(0);
        binding.relation.setOnClickListener(v -> binding.relation.showDropDown());
        binding.relation.setOnItemClickListener((parent, view, position, id) ->
                select(((Option) parent.getItemAtPosition(position)).rowRemoteId()));
        binding.relation.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) {
                // Discards search terms
                showSelection();
            }
        });
        binding.relation.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (!settingText && s.length() == 0) {
                    select(null);
                }
            }
        });
    }

    private void select(@Nullable Long rowRemoteId) {
        if (fullData == null) {
            return;
        }

        fullData.getData().getValue().setRelationRowRemoteId(rowRemoteId);
        onValueChanged();
    }

    @Override
    public void setFullData(@NonNull FullData fullData) {
        super.setFullData(fullData);
        showSelection();
    }

    private void showSelection() {
        settingText = true;
        binding.relation.setText(getSelection().map(this::getLabel).orElse(null), false);
        settingText = false;
    }

    @NonNull
    private Optional<Long> getSelection() {
        return Optional.ofNullable(fullData).map(data -> data.getData().getValue().getRelationRowRemoteId());
    }

    @NonNull
    private String getLabel(long rowRemoteId) {
        return String.valueOf(CellValueFormatter.formatRelation(getContext(), fullColumn, rowRemoteId));
    }

    @Override
    public void setErrorMessage(@Nullable String message) {
        binding.relationWrapper.setError(message);
    }

    @NonNull
    @Override
    public Optional<String> validate() {
        return column.isMandatory() && getSelection().isEmpty()
                ? Optional.of(getContext().getString(R.string.validation_mandatory))
                : super.validate();
    }

    private record Option(long rowRemoteId, @NonNull String label) {

        /// Displayed and used for filtering by [ArrayAdapter]
        @NonNull
        @Override
        public String toString() {
            return label;
        }
    }
}
