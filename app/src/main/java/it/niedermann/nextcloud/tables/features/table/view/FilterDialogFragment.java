package it.niedermann.nextcloud.tables.features.table.view;

import static java.util.Objects.requireNonNull;

import android.app.Dialog;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.ArrayAdapter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;

import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import it.niedermann.nextcloud.tables.util.SimpleTextWatcher;
import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.model.EDataType;
import it.niedermann.nextcloud.tables.database.model.FilterOperator;
import it.niedermann.nextcloud.tables.database.model.FilterPlaceholder;
import it.niedermann.nextcloud.tables.database.model.FilterRule;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.databinding.DialogFilterBinding;
import it.niedermann.nextcloud.tables.repository.query.RowFilter;
import it.niedermann.nextcloud.tables.util.FilterFormatter;

/// Creates a [FilterRule] for a column. The value is either typed or chosen from the suggestions.
public class FilterDialogFragment extends DialogFragment {

    public static final String REQUEST_KEY = "filter";
    private static final String KEY_ACCOUNT = "account";
    private static final String KEY_COLUMN = "column";
    private static final String KEY_FILTER = "filter";
    private static final String KEY_OPERATOR = "operator";
    private static final String KEY_SUGGESTION = "suggestion";
    private static final int MAX_RELATION_SUGGESTIONS = 500;

    private FullColumn column;
    private RowFilter rowFilter;
    private DialogFilterBinding binding;
    private FilterFormatter formatter;
    private FilterOperator operator;
    /// `null` if the value has been typed
    @Nullable
    private String suggestion;
    private boolean settingText = false;

    @NonNull
    public static FilterDialogFragment newInstance(@NonNull Account account, @NonNull FullColumn column) {
        final var fragment = new FilterDialogFragment();
        final var args = new Bundle();
        args.putSerializable(KEY_ACCOUNT, account);
        args.putSerializable(KEY_COLUMN, limitRelations(column));
        fragment.setArguments(args);
        return fragment;
    }

    /// Arguments of fragments must not become too large. Other rows can be found by typing their label.
    @NonNull
    private static FullColumn limitRelations(@NonNull FullColumn column) {
        final var result = column.withoutRelationOptions();
        result.setRelationOptions(new ArrayList<>(column.getRelationOptions().stream().limit(MAX_RELATION_SUGGESTIONS).toList()));
        return result;
    }

    @NonNull
    public static FilterRule getFilter(@NonNull Bundle result) {
        return (FilterRule) requireNonNull(result.getSerializable(KEY_FILTER));
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        column = (FullColumn) requireNonNull(requireArguments().getSerializable(KEY_COLUMN));
        rowFilter = new RowFilter((Account) requireNonNull(requireArguments().getSerializable(KEY_ACCOUNT)));
        formatter = new FilterFormatter(requireContext());
        binding = DialogFilterBinding.inflate(getLayoutInflater());

        final var dataType = column.getColumn().getDataType();
        final var operators = FilterOperator.getSupportedOperators(dataType);
        operator = operators.get(0);

        if (savedInstanceState != null) {
            operator = (FilterOperator) savedInstanceState.getSerializable(KEY_OPERATOR);
            suggestion = savedInstanceState.getString(KEY_SUGGESTION);
        }

        binding.operator.setAdapter(createAdapter(operators.stream().map(o -> getString(o.label)).toList()));
        binding.operator.setOnItemClickListener((parent, view, position, id) -> {
            operator = operators.get(position);
            updateViews();
        });

        final var suggestions = getSuggestions();
        binding.value.setInputType(switch (dataType) {
            case NUMBER, NUMBER_PROGRESS, NUMBER_STARS ->
                    InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED;
            case SELECTION_CHECK -> InputType.TYPE_NULL;
            default -> InputType.TYPE_CLASS_TEXT;
        });
        binding.value.setAdapter(new ArrayAdapter<>(requireContext(), R.layout.item_option, suggestions));
        binding.value.setThreshold(0);
        binding.value.setOnClickListener(v -> binding.value.showDropDown());
        binding.value.setOnItemClickListener((parent, view, position, id) -> onSuggestionSelected(((Suggestion) parent.getItemAtPosition(position)).value()));
        binding.value.addTextChangedListener(new SimpleTextWatcher(() -> {
            if (!settingText) {
                suggestion = null;
                binding.daysWrapper.setVisibility(View.GONE);
                binding.valueWrapper.setError(null);
            }
        }));
        binding.valueWrapper.setHelperText(switch (dataType) {
            case DATETIME -> getString(R.string.filter_format, "2026-12-24 18:00");
            case DATETIME_DATE -> getString(R.string.filter_format, "2026-12-24");
            case DATETIME_TIME -> getString(R.string.filter_format, "18:00");
            default -> null;
        });

        final var dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(getString(R.string.filter_item, column.getColumn().getTitle()))
                .setView(binding.getRoot())
                .setPositiveButton(R.string.filter_apply, null)
                .setNeutralButton(android.R.string.cancel, null)
                .create();
        // Must not be closed if the value is invalid
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> apply()));

        updateViews();
        return dialog;
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putSerializable(KEY_OPERATOR, operator);
        outState.putString(KEY_SUGGESTION, suggestion);
    }

    @NonNull
    private List<Suggestion> getSuggestions() {
        final var dataType = column.getColumn().getDataType();
        final var result = new ArrayList<Suggestion>();
        column.getSelectionOptions().stream()
                .filter(option -> option.getRemoteId() != null)
                .map(option -> FilterPlaceholder.toItemValue(dataType, option.getRemoteId()))
                .map(this::toSuggestion)
                .forEach(result::add);
        if (dataType == EDataType.RELATION) {
            column.getRelationOptions().stream()
                    .map(option -> FilterPlaceholder.toItemValue(dataType, option.getRowRemoteId()))
                    .map(this::toSuggestion)
                    .forEach(result::add);
        }
        FilterPlaceholder.getSupportedPlaceholders(dataType).stream()
                .map(placeholder -> new Suggestion(placeholder.toValue(), getString(placeholder.label)))
                .forEach(result::add);
        return result;
    }

    @NonNull
    private Suggestion toSuggestion(@NonNull String value) {
        return new Suggestion(value, formatter.formatValue(value, column));
    }

    private void onSuggestionSelected(@NonNull String value) {
        final var needsDate = FilterPlaceholder.findByValue(value)
                .filter(placeholder -> placeholder.parameter == FilterPlaceholder.Parameter.DATE)
                .isPresent();

        if (!needsDate) {
            suggestion = value;
            updateViews();
            return;
        }

        setValueText("");
        suggestion = null;
        final var picker = MaterialDatePicker.Builder.datePicker().build();
        picker.addOnPositiveButtonClickListener(millis -> {
            if (binding != null) {
                setValueText(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toString());
            }
        });
        picker.show(getChildFragmentManager(), MaterialDatePicker.class.getSimpleName());
    }

    private void setValueText(@NonNull String text) {
        settingText = true;
        binding.value.setText(text, false);
        binding.value.setSelection(binding.value.length());
        settingText = false;
    }

    private void updateViews() {
        binding.operator.setText(getString(operator.label), false);
        binding.valueWrapper.setVisibility(operator.needsValue ? View.VISIBLE : View.GONE);
        binding.valueWrapper.setError(null);

        final var placeholder = suggestion == null ? null : FilterPlaceholder.findByValue(suggestion).orElse(null);
        if (suggestion != null) {
            setValueText(placeholder == null ? formatter.formatValue(suggestion, column) : getString(placeholder.label));
        }
        binding.daysWrapper.setVisibility(operator.needsValue && placeholder != null && placeholder.parameter == FilterPlaceholder.Parameter.NUMBER
                ? View.VISIBLE
                : View.GONE);
    }

    private void apply() {
        final var value = getValue();
        if (!rowFilter.isValid(column.getColumn().getDataType(), operator, value)) {
            binding.valueWrapper.setError(getString(R.string.filter_invalid_value));
            return;
        }

        final var result = new Bundle();
        result.putSerializable(KEY_FILTER, new FilterRule(requireNonNull(column.getColumn().getRemoteId()), operator, value));
        getParentFragmentManager().setFragmentResult(REQUEST_KEY, result);
        dismiss();
    }

    @NonNull
    private String getValue() {
        if (!operator.needsValue) {
            return "";
        }

        if (suggestion == null) {
            return binding.value.getText().toString().trim();
        }

        return FilterPlaceholder.findByValue(suggestion)
                .filter(placeholder -> placeholder.parameter == FilterPlaceholder.Parameter.NUMBER)
                .map(placeholder -> placeholder.toValue(String.valueOf(binding.days.getText()).trim()))
                .orElse(suggestion);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    @NonNull
    private ArrayAdapter<String> createAdapter(@NonNull List<String> items) {
        return new ArrayAdapter<>(requireContext(), R.layout.item_option, items);
    }

    private record Suggestion(@NonNull String value, @NonNull String label) {

        /// Displayed by [ArrayAdapter]
        @NonNull
        @Override
        public String toString() {
            return label;
        }
    }
}
