package it.niedermann.nextcloud.tables.features.row;

import static java.util.Objects.requireNonNull;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import java.util.List;
import java.util.Map;

import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.Row;
import it.niedermann.nextcloud.tables.database.entity.SavedView;
import it.niedermann.nextcloud.tables.database.entity.Table;
import it.niedermann.nextcloud.tables.database.model.EDataType;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.database.model.FullData;
import it.niedermann.nextcloud.tables.database.model.FullTable;
import it.niedermann.nextcloud.tables.databinding.BottomSheetEditCellBinding;
import it.niedermann.nextcloud.tables.features.exception.ExceptionDialogFragment;
import it.niedermann.nextcloud.tables.features.row.editor.type.DataEditView;
import it.niedermann.nextcloud.tables.features.row.editor.type.DataEditViewFactory;
import it.niedermann.nextcloud.tables.repository.defaults.DataTypeDefaultServiceRegistry;

/// Edits a single cell without opening the editor for the whole row
public class EditCellBottomSheet extends BottomSheetDialogFragment {

    private static final String KEY_ACCOUNT = "account";
    private static final String KEY_TABLE = "table";
    private static final String KEY_VIEW = "view";
    private static final String KEY_ROW = "row";
    private static final String KEY_COLUMN_ID = "column_id";
    private static final String KEY_DATA = "data";

    private Account account;
    private Table table;
    @Nullable
    private SavedView view;
    private Row row;
    private BottomSheetEditCellBinding binding;
    private EditRowViewModel viewModel;
    /// `null` until the value is loaded
    @Nullable
    private DataEditView<?> editor;

    /// @return whether this is usually faster than opening the editor for the whole row
    public static boolean isPreferred(@NonNull FullColumn column) {
        return switch (column.getColumn().getDataType()) {
            case SELECTION_CHECK, SELECTION, SELECTION_MULTI, NUMBER_STARS, NUMBER_PROGRESS -> true;
            default -> false;
        };
    }

    public static boolean canEdit(@NonNull FullTable fullTable, @NonNull FullColumn column) {
        final var view = fullTable.getView();
        return fullTable.getTable() != null
                && fullTable.getTable().hasUpdatePermission()
                && column.getColumn().getDataType() != EDataType.UNKNOWN
                && (view == null || !view.isReadonly(column.getColumn().getRemoteId()));
    }

    @NonNull
    public static EditCellBottomSheet newInstance(@NonNull Account account, @NonNull FullTable fullTable, @NonNull Row row, @NonNull FullColumn column) {
        final var args = new Bundle();
        args.putSerializable(KEY_ACCOUNT, account);
        args.putSerializable(KEY_TABLE, fullTable.getTable());
        args.putSerializable(KEY_VIEW, fullTable.getView());
        args.putSerializable(KEY_ROW, row);
        args.putLong(KEY_COLUMN_ID, column.getColumn().getId());
        final var fragment = new EditCellBottomSheet();
        fragment.setArguments(args);
        return fragment;
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        final var args = requireArguments();
        account = (Account) requireNonNull(args.getSerializable(KEY_ACCOUNT));
        table = (Table) requireNonNull(args.getSerializable(KEY_TABLE));
        view = (SavedView) args.getSerializable(KEY_VIEW);
        row = (Row) requireNonNull(args.getSerializable(KEY_ROW));
        final var columnId = args.getLong(KEY_COLUMN_ID);

        binding = BottomSheetEditCellBinding.inflate(inflater, container, false);
        viewModel = new ViewModelProvider(this).get(EditRowViewModel.class);
        binding.save.setEnabled(false);
        binding.save.setOnClickListener(v -> save());
        binding.editRow.setOnClickListener(v -> {
            startActivity(EditRowActivity.createEditIntent(requireContext(), account, table, view, row));
            dismiss();
        });

        final var restored = savedInstanceState == null ? null : (FullData) savedInstanceState.getSerializable(KEY_DATA);
        viewModel.getEditableColumns(table, view)
                .thenCombineAsync(viewModel.getFullData(row.getId()), (columns, cells) -> {
                    if (binding != null) {
                        showEditor(columns, columnId, cells, restored);
                    }
                    return null;
                }, ContextCompat.getMainExecutor(requireContext()))
                .whenCompleteAsync((result, exception) -> {
                    if (exception != null) {
                        showException(exception);
                    }
                }, ContextCompat.getMainExecutor(requireContext()));
        return binding.getRoot();
    }

    private void showEditor(@NonNull List<FullColumn> columns, long columnId, @NonNull Map<Long, FullData> cells, @Nullable FullData restored) {
        final var column = columns.stream().filter(c -> c.getColumn().getId() == columnId).findAny().orElse(null);
        if (column == null) {
            // Has been deleted in the meantime
            dismissAllowingStateLoss();
            return;
        }

        final var dataType = column.getColumn().getDataType();
        final var fullData = new DataTypeDefaultServiceRegistry().getService(dataType).ensureDefaultValue(column, restored == null ? cells.get(columnId) : restored);
        fullData.getData().setRowId(row.getId());

        editor = new DataEditViewFactory(
                requireContext(),
                getChildFragmentManager(),
                viewModel::getSearchResultProposals,
                viewModel::getAutocompleteProposals)
                .createDataEditView(dataType, account, column);
        editor.setFullData(fullData);
        binding.title.setText(column.getColumn().getTitle());
        binding.editor.addView(editor);
        binding.save.setEnabled(true);
    }

    private void save() {
        final var editor = requireNonNull(this.editor);
        final var error = editor.validate();
        editor.setErrorMessage(error.orElse(null));
        final var fullData = editor.getFullData();
        if (error.isPresent() || fullData == null) {
            return;
        }

        binding.save.setEnabled(false);
        viewModel.updateRow(account, table, row, List.of(fullData)).whenCompleteAsync((result, exception) -> {
            if (exception == null) {
                dismissAllowingStateLoss();
            } else {
                showException(exception);
            }
        }, ContextCompat.getMainExecutor(requireContext()));
    }

    private void showException(@NonNull Throwable exception) {
        if (getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.STARTED)) {
            binding.save.setEnabled(editor != null);
            ExceptionDialogFragment.newInstance(exception, account).show(getChildFragmentManager(), ExceptionDialogFragment.class.getSimpleName());
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (editor != null) {
            outState.putSerializable(KEY_DATA, editor.getFullData());
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
        editor = null;
    }
}
