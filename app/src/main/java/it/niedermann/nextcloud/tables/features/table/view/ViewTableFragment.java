package it.niedermann.nextcloud.tables.features.table.view;

import it.niedermann.nextcloud.tables.features.history.HistoryActivity;
import it.niedermann.nextcloud.tables.features.importfile.ImportActivity;
import it.niedermann.nextcloud.tables.features.row.EditCellBottomSheet;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import androidx.recyclerview.widget.StaggeredGridLayoutManager;
import it.niedermann.nextcloud.tables.database.model.EViewLayout;
import it.niedermann.nextcloud.tables.database.model.FullRow;
import it.niedermann.nextcloud.tables.features.table.view.card.CardFactory;
import it.niedermann.nextcloud.tables.features.table.view.card.CardsAdapter;
import java.util.Objects;
import it.niedermann.nextcloud.tables.features.view.edit.EditViewActivity;
import it.niedermann.nextcloud.tables.features.view.edit.ViewDraft;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Range;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.PopupMenu;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.android.material.chip.Chip;
import it.niedermann.nextcloud.tables.repository.activity.ActivityTarget;
import it.niedermann.nextcloud.tables.util.SimpleTextWatcher;
import it.niedermann.nextcloud.tables.util.CsvExporter;
import it.niedermann.nextcloud.tables.util.FilterFormatter;
import it.niedermann.nextcloud.tables.repository.query.TableQuery;
import it.niedermann.nextcloud.tables.database.model.FullTable;
import it.niedermann.nextcloud.tables.database.model.FilterOperator;
import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.entity.Column;
import it.niedermann.nextcloud.tables.database.entity.LocalChange;
import it.niedermann.nextcloud.tables.databinding.FragmentTableBinding;
import it.niedermann.nextcloud.tables.features.column.edit.EditColumnActivity;
import it.niedermann.nextcloud.tables.features.exception.ExceptionDialogFragment;
import it.niedermann.nextcloud.tables.features.main.MainViewModel;
import it.niedermann.nextcloud.tables.features.row.EditRowActivity;
import it.niedermann.nextcloud.tables.features.table.view.viewholder.CellViewHolderFactory;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.EPermissionV2Dto;
import it.niedermann.nextcloud.tables.repository.defaults.DataTypeDefaultServiceRegistry;
import it.niedermann.nextcloud.tables.shared.FeatureToggle;

public class ViewTableFragment extends Fragment {

    private static final Logger logger = Logger.getLogger(ViewTableFragment.class.getSimpleName());

    private static final int CARD_WIDTH_DP = 200;

    private FragmentTableBinding binding;
    private MainViewModel mainViewModel;
    private ViewTableViewModel viewTableViewModel;
    private TableViewAdapter adapter;
    private CardsAdapter cardsAdapter;
    private CardFactory cardFactory;

    private FilterFormatter filterFormatter;
    /// `null` as long as no table is displayed
    @Nullable
    private TableQuery currentQuery = null;
    private Long lastTableId = null;
    @Nullable
    private Long lastViewId = null;
    @Nullable
    private ViewTableViewModel.UiState currentState = null;

    private final ActivityResultLauncher<String> createCsvFile = registerForActivityResult(
            new ActivityResultContracts.CreateDocument(CsvExporter.MIME_TYPE), this::saveCsv);

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
    }

    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        final var cellViewHolderFactory = new CellViewHolderFactory(new DataTypeDefaultServiceRegistry());
        binding = FragmentTableBinding.inflate(inflater, container, false);
        mainViewModel = new ViewModelProvider(requireActivity()).get(MainViewModel.class);
        viewTableViewModel = new ViewModelProvider(this).get(ViewTableViewModel.class);
        filterFormatter = new FilterFormatter(requireContext());
        currentQuery = null;
        adapter = new TableViewAdapter(cellViewHolderFactory);
        binding.tableView.setAdapter(adapter);
        binding.tableView.setHasFixedWidth(false);
        binding.tableView.getCellRecyclerView().addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                super.onScrollStateChanged(recyclerView, newState);
                final var first = binding.tableView.getRowHeaderLayoutManager().findFirstVisibleItemPosition();
                final var last = binding.tableView.getRowHeaderLayoutManager().findLastVisibleItemPosition();
                final var requestedPositionRange = new Range<>((long) first, (long) last);
                viewTableViewModel.requestRowPositionRange(requestedPositionRange);
                mainViewModel.setIsNestedFragmentScrolledToTop(binding.tableView.getScrollHandler().getRowPosition() == 0);
            }
        });

        cardFactory = new CardFactory(requireContext());
        cardsAdapter = new CardsAdapter(new CardsAdapter.Listener() {
            @Override
            public void onCardClicked(@NonNull FullRow row) {
                final var fullTable = currentState == null ? null : currentState.currentFullTable();
                if (fullTable != null && fullTable.getTable().hasUpdatePermission()) {
                    startActivity(EditRowActivity.createEditIntent(requireContext(), currentState.account(), fullTable.getTable(), fullTable.getView(), row.getRow()));
                }
            }

            @Override
            public void onCardLongClicked(@NonNull View anchor, @NonNull FullRow row) {
                if (currentState != null && currentState.currentFullTable() != null) {
                    showRowMenu(currentState, currentState.currentFullTable(), row, anchor, null);
                }
            }
        });
        final var columns = Math.max(2, getResources().getConfiguration().screenWidthDp / CARD_WIDTH_DP);
        binding.cards.setLayoutManager(new StaggeredGridLayoutManager(columns, StaggeredGridLayoutManager.VERTICAL));
        binding.cards.setAdapter(cardsAdapter);
        binding.cards.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                mainViewModel.setIsNestedFragmentScrolledToTop(!recyclerView.canScrollVertically(-1));
            }
        });

        viewTableViewModel.getUiState().observe(getViewLifecycleOwner(), this::applyUiState);
        viewTableViewModel.getUnresolvedChanges().observe(getViewLifecycleOwner(), this::applyUnresolvedChanges);

        binding.search.addTextChangedListener(new SimpleTextWatcher(() -> {
            final var term = String.valueOf(binding.search.getText());
            getCurrentQuery()
                    .filter(query -> !query.search().equals(term))
                    .ifPresent(query -> setQuery(query.withSearch(term)));
        }));
        binding.searchWrapper.setEndIconOnClickListener(v -> closeSearch());

        getChildFragmentManager().setFragmentResultListener(FilterDialogFragment.REQUEST_KEY, getViewLifecycleOwner(), (key, result) -> {
            final var filter = FilterDialogFragment.getFilter(result);
            getCurrentQuery().ifPresent(query -> setQuery(query.withFilter(filter)));
        });

        return binding.getRoot();
    }

    /// Shows the text field for searching in the current table
    public void openSearch() {
        if (binding == null || currentQuery == null) {
            return;
        }

        binding.searchWrapper.setVisibility(View.VISIBLE);
        binding.search.requestFocus();
        WindowCompat.getInsetsController(requireActivity().getWindow(), binding.search).show(WindowInsetsCompat.Type.ime());
    }

    private void closeSearch() {
        WindowCompat.getInsetsController(requireActivity().getWindow(), binding.search).hide(WindowInsetsCompat.Type.ime());
        binding.search.setText(null);
        binding.search.clearFocus();
        binding.searchWrapper.setVisibility(View.GONE);
    }

    /// Opens the editor for a new view which uses the current columns, filters and sorting
    public void saveAsView() {
        final var fullTable = Optional.ofNullable(currentState).map(ViewTableViewModel.UiState::currentFullTable).orElse(null);
        if (binding == null || fullTable == null) {
            Toast.makeText(requireContext(), R.string.export_no_table, Toast.LENGTH_SHORT).show();
        } else if (!fullTable.getTable().hasManagePermission()) {
            Toast.makeText(requireContext(), R.string.view_manage_permission_required, Toast.LENGTH_LONG).show();
        } else {
            startActivity(EditViewActivity.createIntent(requireContext(), currentState.account(), fullTable.getTable(), ViewDraft.createView(fullTable, currentState.query())));
        }
    }

    /// Lets the user save or share the displayed rows
    public void exportCsv() {
        final var fullTable = Optional.ofNullable(currentState).map(ViewTableViewModel.UiState::currentFullTable).orElse(null);
        if (binding == null || fullTable == null) {
            Toast.makeText(requireContext(), R.string.export_no_table, Toast.LENGTH_SHORT).show();
            return;
        }

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.export_csv)
                .setMessage(currentState.query().isRestricting() ? getString(R.string.export_csv_message) : null)
                .setPositiveButton(R.string.export_save, (dialog, which) -> createCsvFile.launch(CsvExporter.getFileName(fullTable.getTable(), LocalDateTime.now())))
                .setNegativeButton(R.string.export_share, (dialog, which) -> shareCsv(fullTable))
                .setNeutralButton(android.R.string.cancel, null)
                .show();
    }

    /// Opens the import for the current table
    public void importFile() {
        final var fullTable = Optional.ofNullable(currentState).map(ViewTableViewModel.UiState::currentFullTable).orElse(null);
        if (binding == null || fullTable == null) {
            Toast.makeText(requireContext(), R.string.export_no_table, Toast.LENGTH_SHORT).show();
        } else if (fullTable.getView() != null) {
            Toast.makeText(requireContext(), R.string.import_open_table, Toast.LENGTH_LONG).show();
        } else if (fullTable.getTable().getRemoteId() == null) {
            Toast.makeText(requireContext(), R.string.import_not_synchronized, Toast.LENGTH_LONG).show();
        } else if (!fullTable.getTable().hasCreatePermission()) {
            Toast.makeText(requireContext(), R.string.import_permission_required, Toast.LENGTH_LONG).show();
        } else {
            startActivity(ImportActivity.createIntent(requireContext(), currentState.account(), fullTable.getTable()));
        }
    }

    /// @param uri `null` if the user did not choose a file
    private void saveCsv(@Nullable Uri uri) {
        if (uri == null) {
            return;
        }

        final var context = requireContext().getApplicationContext();
        viewTableViewModel.exportCsv(uri).whenCompleteAsync((result, exception) -> {
            if (exception == null) {
                Toast.makeText(context, R.string.export_done, Toast.LENGTH_SHORT).show();
            } else {
                showException(exception);
            }
        }, ContextCompat.getMainExecutor(context));
    }

    private void shareCsv(@NonNull FullTable fullTable) {
        viewTableViewModel.exportCsvForSharing(fullTable).whenCompleteAsync((uri, exception) -> {
            if (exception != null) {
                showException(exception);
            } else if (isAdded()) {
                final var intent = new Intent(Intent.ACTION_SEND)
                        .setType(CsvExporter.MIME_TYPE)
                        .putExtra(Intent.EXTRA_STREAM, uri)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                // Required to grant the permission to the preview of the system dialog, too
                intent.setClipData(ClipData.newRawUri(null, uri));
                startActivity(Intent.createChooser(intent, getString(R.string.export_csv)));
            }
        }, ContextCompat.getMainExecutor(requireContext()));
    }

    private void showException(@NonNull Throwable exception) {
        if (isAdded() && !getChildFragmentManager().isStateSaved()) {
            final var account = Optional.ofNullable(currentState).map(ViewTableViewModel.UiState::account).orElse(null);
            ExceptionDialogFragment.newInstance(exception, account).show(getChildFragmentManager(), ExceptionDialogFragment.class.getSimpleName());
        } else {
            logger.log(Level.SEVERE, exception.getMessage(), exception);
        }
    }

    @NonNull
    private Optional<TableQuery> getCurrentQuery() {
        return Optional.ofNullable(currentQuery);
    }

    private void setQuery(@NonNull TableQuery query) {
        // The state is calculated in background, further changes must be based on this query
        currentQuery = query;
        viewTableViewModel.setQuery(query);
    }

    /// @param query belongs to the displayed rows and might be older than [#currentQuery]
    private void applyQuery(@NonNull FullTable fullTable, @NonNull TableQuery query) {
        if (currentQuery == null || currentQuery.tableId() != query.tableId() || !Objects.equals(currentQuery.viewId(), query.viewId())) {
            currentQuery = query;
            binding.search.setText(query.search());
            binding.searchWrapper.setVisibility(query.search().isEmpty() ? View.GONE : View.VISIBLE);
        }

        final var columns = fullTable.getColumns();
        binding.activeQuery.removeAllViews();
        query.sort().forEach(rule -> addQueryChip(
                filterFormatter.format(rule, columns),
                () -> getCurrentQuery().ifPresent(current -> setQuery(current.withoutSorting()))));
        query.filters().forEach(filter -> addQueryChip(
                filterFormatter.format(filter, columns),
                () -> getCurrentQuery().ifPresent(current -> setQuery(current.withoutFilter(filter)))));
        binding.activeQueryWrapper.setVisibility(binding.activeQuery.getChildCount() == 0 ? View.GONE : View.VISIBLE);
        binding.noMatches.setVisibility(query.isRestricting() && fullTable.getRows().isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void addQueryChip(@NonNull String label, @NonNull Runnable onRemove) {
        final var chip = new Chip(requireContext());
        chip.setText(label);
        chip.setCloseIconVisible(true);
        chip.setCloseIconContentDescription(getString(R.string.remove_item, label));
        chip.setOnCloseIconClickListener(v -> onRemove.run());
        binding.activeQuery.addView(chip);
    }

    private void applyUnresolvedChanges(@NonNull List<LocalChange> changes) {
        // The decision about a deleted row covers all of its cells
        final var count = (int) changes.stream()
                .map(change -> change.isRowDeletedOnServer() ? "row " + change.getRowId() : change.getRowId() + ":" + change.getColumnId())
                .distinct()
                .count();

        binding.conflicts.setVisibility(count == 0 ? View.GONE : View.VISIBLE);
        binding.conflictsText.setText(getResources().getQuantityString(R.plurals.conflicts, count, count));
        binding.conflictsResolve.setOnClickListener(v -> {
            final var account = Optional.ofNullable(currentState).map(ViewTableViewModel.UiState::account).orElse(null);
            if (account != null && !changes.isEmpty() && !getChildFragmentManager().isStateSaved()) {
                ResolveConflictDialogFragment.show(getChildFragmentManager(), account, changes);
            }
        });
    }

    private void applyUiState(@NonNull ViewTableViewModel.UiState state) {
        currentState = state;
        final var fullTable = state.currentFullTable();

        if (fullTable == null) {
            logger.info(() -> "Current table: " + null);
            adapter.setAllItems(state.account(), Collections.emptyList(), Collections.emptyList(), Collections.emptyList(), 0, List.of());
            binding.tableView.setTableViewListener(null);
            binding.cards.setVisibility(View.GONE);
            binding.tableView.setVisibility(View.VISIBLE);
            lastTableId = null;
            lastViewId = null;
            currentQuery = null;
            binding.searchWrapper.setVisibility(View.GONE);
            binding.activeQueryWrapper.setVisibility(View.GONE);
            binding.noMatches.setVisibility(View.GONE);
            return;
        }

        logger.info(() -> "Current table: " + fullTable.getTable());

        applyQuery(fullTable, state.query());

        final int rowPosition;
        final int rowOffset;
        final int columnPosition;
        final int columnOffset;

        final var view = fullTable.getView();
        final var viewId = view == null ? null : view.getId();
        if (lastTableId != null && lastTableId == fullTable.getTable().getId() && Objects.equals(lastViewId, viewId)) {
            rowPosition = binding.tableView.getCellLayoutManager().findFirstVisibleItemPosition();
            final var firstRowView = binding.tableView.getCellLayoutManager().getChildAt(0);
            rowOffset = (firstRowView != null) ? firstRowView.getTop() : 0;

            columnPosition = binding.tableView.getColumnHeaderLayoutManager().findFirstVisibleItemPosition();
            final var firstColumnView = binding.tableView.getColumnHeaderLayoutManager().getChildAt(0);
            columnOffset = (firstColumnView != null) ? firstColumnView.getLeft() : 0;
        } else {
            rowPosition = 0;
            rowOffset = 0;
            columnPosition = 0;
            columnOffset = 0;
            lastTableId = fullTable.getTable().getId();
            lastViewId = viewId;
        }

        final var showCards = view != null && view.getLayoutOrDefault() != EViewLayout.TABLE;
        binding.tableView.setVisibility(showCards ? View.GONE : View.VISIBLE);
        binding.cards.setVisibility(showCards ? View.VISIBLE : View.GONE);
        cardsAdapter.setItems(state.account(), showCards ? cardFactory.createCards(state.account(), fullTable, view) : List.of());
        if (showCards) {
            return;
        }

        // Workaround for https://github.com/stefan-niedermann/nextcloud-tables/issues/16
        if (fullTable.getRows().isEmpty()) {
            adapter.setAllItems(state.account(), Collections.emptyList(), Collections.emptyList(), Collections.emptyList(), 0, List.of());
        } else {
            adapter.setAllItems(state.account(), fullTable.getColumns(), fullTable.getRows(), state.dataGrid(), fullTable.getRowCount(), state.query().sort());
        }

        binding.tableView.getScrollHandler().scrollToRowPosition(rowPosition, rowOffset);
        binding.tableView.getScrollHandler().scrollToColumnPosition(columnPosition, columnOffset);

        binding.tableView.setTableViewListener(new DefaultTableViewListener() {
            @Override
            public void onCellClicked(@NonNull RecyclerView.ViewHolder cellView, int columnPosition, int rowPosition) {
                if (!fullTable.getTable().hasUpdatePermission()) {
                    logger.info(() -> "Insufficient permissions: " + EPermissionV2Dto.UPDATE);
                    return;
                }

                if (rowPosition >= fullTable.getRows().size()) {
                    final var exception = new IllegalStateException("Tried to access rowPosition " + rowPosition + " but there were only " + fullTable.getRows().size() + " rows.");

                    if (FeatureToggle.STRICT_MODE.enabled) {
                        ExceptionDialogFragment.newInstance(exception, state.account()).show(getChildFragmentManager(), ExceptionDialogFragment.class.getSimpleName());
                    } else {
                        logger.log(Level.SEVERE, exception.getMessage(), exception);
                    }

                    return;
                }

                final var row = fullTable.getRows().get(rowPosition);
                if (row == null) {
                    final var exception = new IllegalStateException("No row header at position " + rowPosition);

                    if (FeatureToggle.STRICT_MODE.enabled) {
                        ExceptionDialogFragment.newInstance(exception, state.account()).show(getChildFragmentManager(), ExceptionDialogFragment.class.getSimpleName());
                    } else {
                        logger.log(Level.SEVERE, exception.getMessage(), exception);
                    }

                    return;
                }

                final var column = adapter.getColumnHeaderItem(columnPosition);
                if (column != null && EditCellBottomSheet.isPreferred(column) && EditCellBottomSheet.canEdit(fullTable, column)) {
                    editCell(state, fullTable, row, column);
                } else {
                    startActivity(EditRowActivity.createEditIntent(requireContext(), state.account(), fullTable.getTable(), view, row.getRow()));
                }
            }

            @Override
            public void onCellLongPressed(@NonNull RecyclerView.ViewHolder cellView, int columnPosition, int rowPosition) {
                final var row = adapter.getRowHeaderItem(rowPosition);
                if (row == null) {
                    ExceptionDialogFragment.newInstance(new IllegalStateException("No row header at position " + rowPosition), state.account()).show(getChildFragmentManager(), ExceptionDialogFragment.class.getSimpleName());
                    return;
                }
                showRowMenu(state, fullTable, row, cellView.itemView, adapter.getColumnHeaderItem(columnPosition));
            }

            @Override
            public void onColumnHeaderClicked(@NonNull RecyclerView.ViewHolder columnHeaderView, int columnPosition) {
                Optional.ofNullable(adapter.getColumnHeaderItem(columnPosition))
                        .map(column -> column.getColumn().getRemoteId())
                        .ifPresentOrElse(
                                columnRemoteId -> getCurrentQuery().ifPresent(query -> setQuery(query.withNextSorting(columnRemoteId))),
                                () -> Toast.makeText(requireContext(), R.string.column_not_synchronized, Toast.LENGTH_SHORT).show());
            }

            @Override
            public void onColumnHeaderLongPressed(@NonNull RecyclerView.ViewHolder columnHeaderView, int columnPosition) {
                final var column = adapter.getColumnHeaderItem(columnPosition);

                if (column == null) {
                    ExceptionDialogFragment.newInstance(new IllegalStateException("No " + Column.class.getSimpleName() + " header at position " + columnPosition), state.account())
                            .show(getChildFragmentManager(), ExceptionDialogFragment.class.getSimpleName());
                    return;
                }

                final var popup = new PopupMenu(requireContext(), columnHeaderView.itemView);
                popup.inflate(R.menu.context_menu_column);
                popup.getMenu().findItem(R.id.filter_column).setVisible(!FilterOperator.getSupportedOperators(column.getColumn().getDataType()).isEmpty());
                popup.getMenu().findItem(R.id.edit_column).setVisible(fullTable.getTable().hasManagePermission());
                popup.getMenu().findItem(R.id.delete_column).setVisible(fullTable.getTable().hasManagePermission());
                popup.setOnMenuItemClickListener(item -> {
                    if (item.getItemId() == R.id.filter_column) {
                        if (column.getColumn().getRemoteId() == null) {
                            Toast.makeText(requireContext(), R.string.column_not_synchronized, Toast.LENGTH_SHORT).show();
                        } else {
                            FilterDialogFragment.newInstance(state.account(), column).show(getChildFragmentManager(), FilterDialogFragment.class.getSimpleName());
                        }

                    } else if (item.getItemId() == R.id.edit_column) {
                        startActivity(EditColumnActivity.createIntent(requireContext(), state.account(), fullTable.getTable(), column));

                    } else if (item.getItemId() == R.id.delete_column) {
                        new MaterialAlertDialogBuilder(requireContext())
                                .setTitle(getString(R.string.delete_item, column.getColumn().getTitle()))
                                .setMessage(getString(R.string.delete_item_message, column.getColumn().getTitle()))
                                .setPositiveButton(R.string.simple_delete, (dialog, which) -> {
                                    if (FeatureToggle.DELETE_COLUMN.enabled) {
                                        viewTableViewModel.deleteColumn(fullTable.getTable(), column.getColumn()).whenCompleteAsync((result, exception) -> {
                                            if (exception != null && getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.CREATED)) {
                                                ExceptionDialogFragment.newInstance(exception, state.account()).show(getChildFragmentManager(), ExceptionDialogFragment.class.getSimpleName());
                                            }
                                        }, ContextCompat.getMainExecutor(requireContext()));
                                    } else {
                                        Toast.makeText(requireContext(), R.string.not_implemented, Toast.LENGTH_SHORT).show();
                                    }
                                })
                                .setNeutralButton(android.R.string.cancel, (dialog, which) -> dialog.dismiss())
                                .show();
                    } else {
                        ExceptionDialogFragment.newInstance(new IllegalStateException("Unexpected menu item ID in column context menu: " + item.getItemId()), state.account()).show(getChildFragmentManager(), ExceptionDialogFragment.class.getSimpleName());
                        return false;
                    }

                    return true;
                });
                popup.show();
            }
        });
    }

    private void editCell(@NonNull ViewTableViewModel.UiState state, @NonNull FullTable fullTable, @NonNull FullRow row, @NonNull FullColumn column) {
        if (!getChildFragmentManager().isStateSaved() && getChildFragmentManager().findFragmentByTag(EditCellBottomSheet.class.getSimpleName()) == null) {
            EditCellBottomSheet.newInstance(state.account(), fullTable, row.getRow(), column).show(getChildFragmentManager(), EditCellBottomSheet.class.getSimpleName());
        }
    }

    /// @param column `null` if the whole row is displayed by the `anchor`
    private void showRowMenu(@NonNull ViewTableViewModel.UiState state,
                             @NonNull FullTable fullTable,
                             @NonNull FullRow row,
                             @NonNull View anchor,
                             @Nullable FullColumn column) {
        final var hasActivity = state.account().isActivityEnabled() && row.getRow().getRemoteId() != null;
        if (!hasActivity && !fullTable.getTable().hasUpdatePermission() && !fullTable.getTable().hasDeletePermission() && !fullTable.getTable().hasCreatePermission()) {
            logger.info(() -> "Insufficient permissions: " + EPermissionV2Dto.UPDATE + ", " + EPermissionV2Dto.DELETE);
            return;
        }

        final var popup = new PopupMenu(requireContext(), anchor);
        popup.inflate(R.menu.context_menu_cell);

        final var menu = popup.getMenu();

        menu.findItem(R.id.edit_row).setVisible(fullTable.getTable().hasUpdatePermission());
        menu.findItem(R.id.duplicate_row).setVisible(fullTable.getTable().hasCreatePermission());
        menu.findItem(R.id.activity_row).setVisible(hasActivity);
        menu.findItem(R.id.delete_row).setVisible(fullTable.getTable().hasDeletePermission());

        menu.findItem(R.id.edit_cell).setVisible(column != null && EditCellBottomSheet.canEdit(fullTable, column));

        popup.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.edit_cell && column != null) {
                editCell(state, fullTable, row, column);

            } else if (item.getItemId() == R.id.edit_row) {
                startActivity(EditRowActivity.createEditIntent(requireContext(), state.account(), fullTable.getTable(), fullTable.getView(), row.getRow()));

            } else if (item.getItemId() == R.id.duplicate_row) {
                startActivity(EditRowActivity.createDuplicateIntent(requireContext(), state.account(), fullTable.getTable(), fullTable.getView(), row.getRow()));

            } else if (item.getItemId() == R.id.activity_row) {
                startActivity(HistoryActivity.createIntent(requireContext(), state.account(), ActivityTarget.of(fullTable.getTable(), row.getRow())));

            } else if (item.getItemId() == R.id.delete_row) {
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle(R.string.delete_row)
                        .setMessage(R.string.delete_row_message)
                        .setPositiveButton(R.string.simple_delete, (dialog, which) -> {
                            viewTableViewModel.deleteRow(fullTable.getTable(), row.getRow()).whenCompleteAsync((result, exception) -> {
                                if (exception != null && getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.CREATED)) {
                                    ExceptionDialogFragment.newInstance(exception, state.account()).show(getChildFragmentManager(), ExceptionDialogFragment.class.getSimpleName());
                                }
                            }, ContextCompat.getMainExecutor(requireContext()));
                        })
                        .setNeutralButton(android.R.string.cancel, (dialog, which) -> dialog.dismiss())
                        .show();

            } else {
                ExceptionDialogFragment.newInstance(new IllegalStateException("Unexpected menu item ID in row context menu: " + item.getItemId()), state.account()).show(getChildFragmentManager(), ExceptionDialogFragment.class.getSimpleName());
                return false;
            }

            return true;
        });
        popup.show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}