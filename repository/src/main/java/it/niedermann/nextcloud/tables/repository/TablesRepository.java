package it.niedermann.nextcloud.tables.repository;

import static java.util.concurrent.CompletableFuture.completedFuture;
import static java.util.concurrent.CompletableFuture.runAsync;
import static java.util.concurrent.CompletableFuture.supplyAsync;
import static java.util.function.Predicate.not;
import static java.util.stream.Collectors.toUnmodifiableSet;

import java.util.function.Consumer;
import it.niedermann.nextcloud.tables.database.entity.SavedView;
import it.niedermann.nextcloud.tables.repository.query.ViewProcessor;
import android.content.Context;
import android.util.Range;

import androidx.annotation.AnyThread;
import androidx.annotation.MainThread;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.WorkerThread;
import androidx.lifecycle.LiveData;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import it.niedermann.nextcloud.tables.database.model.EDataType;
import it.niedermann.android.reactivelivedata.ReactiveLiveData;
import it.niedermann.nextcloud.tables.database.DBStatus;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.Column;
import it.niedermann.nextcloud.tables.database.entity.Data;
import it.niedermann.nextcloud.tables.database.entity.DataSelectionOptionCrossRef;
import it.niedermann.nextcloud.tables.database.entity.DefaultValueSelectionOptionCrossRef;
import it.niedermann.nextcloud.tables.database.entity.LocalChange;
import it.niedermann.nextcloud.tables.database.entity.Row;
import it.niedermann.nextcloud.tables.database.entity.SelectionOption;
import it.niedermann.nextcloud.tables.database.entity.Table;
import it.niedermann.nextcloud.tables.database.entity.TablesApplication;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.database.model.FullData;
import it.niedermann.nextcloud.tables.database.model.FullRow;
import it.niedermann.nextcloud.tables.database.model.FullTable;
import it.niedermann.nextcloud.tables.database.model.LinkValueWithProviderId;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.EPermissionV2Dto;
import it.niedermann.nextcloud.tables.repository.exception.InsufficientPermissionException;
import it.niedermann.nextcloud.tables.repository.query.ColumnOrder;
import it.niedermann.nextcloud.tables.repository.query.RowSorter;
import it.niedermann.nextcloud.tables.repository.sync.SyncScheduler;
import it.niedermann.nextcloud.tables.repository.sync.changes.DefaultUserGroups;
import it.niedermann.nextcloud.tables.repository.sync.changes.RowStore;
import it.niedermann.nextcloud.tables.repository.sync.report.SyncStatusReporter;

@WorkerThread
public class TablesRepository extends AbstractRepository {

    private final Logger logger = Logger.getLogger(TablesRepository.class.getSimpleName());
    private final RowSorter rowSorter = new RowSorter();
    private final ViewProcessor viewProcessor = new ViewProcessor();
    private final RowStore rowStore;

    @MainThread
    public TablesRepository(@NonNull Context context) {
        super(context);
        this.rowStore = new RowStore(db);
    }

    /// @noinspection UnusedReturnValue
    protected CompletableFuture<Void> schedulePush(@NonNull Account account) {
        return this.schedulePush(account, null);
    }

    /// @noinspection SameParameterValue
    protected CompletableFuture<Void> schedulePush(@NonNull Account account,
                                                   @Nullable SyncStatusReporter reporter) {
        return this.treeSyncAdapter.scheduleSynchronization(account, SyncScheduler.Scope.PUSH_ONLY, reporter);
    }

    @MainThread
    public LiveData<List<Table>> getNotDeletedTables$(@NonNull Account account, boolean favorite, boolean archived) {
        return new ReactiveLiveData<>(db.getTableDao().getNotDeletedTables$(account.getId(), favorite, archived))
                .distinctUntilChanged();
    }

    @MainThread
    public LiveData<Table> getNotDeletedTable$(long id) {
        return new ReactiveLiveData<>(db.getTableDao().getNotDeletedTable$(id))
                .distinctUntilChanged();
    }

    @MainThread
    public LiveData<List<FullRow>> getNotDeletedRows$(@NonNull Table table) {
        return new ReactiveLiveData<>(db.getRowDao().getNotDeletedRows$(table.getId()))
                .distinctUntilChanged();
    }

    @MainThread
    public LiveData<List<FullColumn>> getNotDeletedFullColumns$(@NonNull Table table) {
        return new ReactiveLiveData<>(db.getColumnDao().getNotDeletedFullColumns$(table.getId()))
                .combineWith(() -> db.getTableDao().getNotDeletedTable$(table.getId()))
                .map(args -> ColumnOrder.apply(
                        Optional.ofNullable(args.first).orElseGet(Collections::emptyList),
                        Optional.ofNullable(args.second).map(Table::getColumnOrder).orElse(null)))
                .distinctUntilChanged();
    }

    @MainThread
    public LiveData<List<Data>> getData(@NonNull Table table) {
        return new ReactiveLiveData<>(db.getDataDao().getData(table.getId()))
                .distinctUntilChanged();
    }

    /// @implNote Performs sorting of [Column]s and [Row]s, but not of the data itself on code level
    @MainThread
    public LiveData<FullTable> getFullTable$(long tableId, @NonNull Range<Long> rowPositions) {
        return new ReactiveLiveData<>(db.getTableDao().getFullTable$(tableId, rowPositions.getLower(), rowPositions.getUpper()))
                .distinctUntilChanged()
                .map(FullTable::new)
                .tap(fullTable -> {
                    logger.info(String.format(Locale.getDefault(), "PERF :: " + "getFullTable$(%d1, %d2, %d3)", tableId, rowPositions.getLower(), rowPositions.getUpper()));
                    logger.info("--------------------------------------------------------------");
                    // We must sort our data here because Rooms @Relation does not allow ordering within FullTable
                    // However, we only have to sort the columns and the rows, not the data itself because accessing the data happens via an index based access to the dataGrid
                    fullTable.setColumns(ColumnOrder.apply(fullTable.getColumns().stream()
                            .filter(column -> column.getColumn().getStatus() != DBStatus.LOCAL_DELETED)
                            .toList(), fullTable.getTable().getColumnOrder()));
                    fullTable.setRows(rowSorter.sort(fullTable.getRows().stream()
                            .filter(row -> row.getRow().getStatus() != DBStatus.LOCAL_DELETED)
                            .sorted()
                            .toList(), fullTable.getColumns(), fullTable.getTable().getSort()));
                });
    }

    /// @param viewId `null` to display the table itself
    /// @return emits `null` if the view does not exist anymore
    @MainThread
    public LiveData<FullTable> getFullTable$(long tableId, @Nullable Long viewId, @NonNull Range<Long> rowPositions) {
        final var fullTable$ = getFullTable$(tableId, rowPositions);
        return viewId == null
                ? fullTable$
                : new ReactiveLiveData<>(fullTable$)
                .combineWith(() -> getNotDeletedView$(viewId))
                .map(args -> args.first == null || args.second == null
                        ? null
                        : viewProcessor.apply(args.first, args.second), workExecutor);
    }

    @MainThread
    public LiveData<List<TablesApplication>> getApplications$(@NonNull Account account) {
        return new ReactiveLiveData<>(db.getTablesApplicationDao().getAll$(account.getId()))
                .distinctUntilChanged();
    }

    /// @return `null` if the application does not exist anymore
    @NonNull
    public LiveData<TablesApplication> getApplication$(long id) {
        return new ReactiveLiveData<>(db.getTablesApplicationDao().get$(id))
                .distinctUntilChanged();
    }

    /// @return including favorites and archived tables
    @NonNull
    public LiveData<List<Table>> getNotDeletedTables$(@NonNull Account account) {
        return new ReactiveLiveData<>(db.getTableDao().getNotDeletedTables$(account.getId()))
                .distinctUntilChanged();
    }

    @NonNull
    public LiveData<List<SavedView>> getNotDeletedViews$(@NonNull Account account) {
        return new ReactiveLiveData<>(db.getSavedViewDao().getAllNotDeleted$(account.getId()))
                .distinctUntilChanged();
    }

    @MainThread
    public LiveData<SavedView> getNotDeletedView$(long id) {
        return new ReactiveLiveData<>(db.getSavedViewDao().getNotDeleted$(id))
                .distinctUntilChanged();
    }

    @AnyThread
    @NonNull
    public CompletableFuture<Void> createView(@NonNull Account account, @NonNull Table table, @NonNull SavedView view) {
        return runAsync(() -> {
            if (!table.hasManagePermission()) {
                throw new CompletionException(new InsufficientPermissionException(EPermissionV2Dto.MANAGE));
            }

            view.setAccountId(account.getId());
            view.setTableId(table.getId());
            view.setStatus(DBStatus.LOCAL_EDITED);
            db.runInTransaction(() -> {
                view.setId(db.getSavedViewDao().insert(view));
                db.getAccountDao().updateCurrentTable(account.getId(), table.getId(), view.getId());
            });
        }, db.getUserInteractionWriteExecutor())
                .thenRunAsync(() -> this.schedulePush(account), workExecutor);
    }

    @AnyThread
    @NonNull
    public CompletableFuture<Void> updateView(@NonNull Account account, @NonNull SavedView view) {
        return runAsync(() -> {
            if (!view.hasManagePermission()) {
                throw new CompletionException(new InsufficientPermissionException(EPermissionV2Dto.MANAGE));
            }

            saveView(view.getId(), stored -> {
                stored.setTitle(view.getTitle());
                stored.setEmoji(view.getEmoji());
                stored.setColumns(view.getColumns());
                stored.setFilter(view.getFilter());
                stored.setSort(view.getSort());
                stored.setLayout(view.getLayout());
                stored.setCardBackgroundSource(view.getCardBackgroundSource());
                stored.setCardTitleSource(view.getCardTitleSource());
            });
        }, db.getUserInteractionWriteExecutor())
                .thenRunAsync(() -> this.schedulePush(account), workExecutor);
    }

    /// Everybody can have own favorites, this does not need any permission
    @AnyThread
    @NonNull
    public CompletableFuture<Void> setViewFavorite(@NonNull Account account, long viewId, boolean favorite) {
        return runAsync(() -> saveView(viewId, view -> view.setFavorite(favorite)), db.getUserInteractionWriteExecutor())
                .thenRunAsync(() -> this.schedulePush(account), workExecutor);
    }

    /// The view might have been synchronized while it was displayed, so only changed properties must be overwritten.
    private void saveView(long viewId, @NonNull Consumer<SavedView> change) {
        db.runInTransaction(() -> {
            final var stored = db.getSavedViewDao().get(viewId);
            if (stored != null && stored.getStatus() != DBStatus.LOCAL_DELETED) {
                change.accept(stored);
                stored.setStatus(DBStatus.LOCAL_EDITED);
                db.getSavedViewDao().update(stored);
            }
        });
    }

    @AnyThread
    @NonNull
    public CompletableFuture<Void> deleteView(@NonNull Account account, @NonNull SavedView view) {
        return runAsync(() -> {
            if (!view.hasManagePermission()) {
                throw new CompletionException(new InsufficientPermissionException(EPermissionV2Dto.MANAGE));
            }

            db.runInTransaction(() -> {
                final var stored = db.getSavedViewDao().get(view.getId());
                if (stored != null) {
                    stored.setStatus(DBStatus.LOCAL_DELETED);
                    db.getSavedViewDao().update(stored);
                }
                db.getAccountDao().resetMissingCurrentView(account.getId());
                db.getAccountDao().guessCurrentTable(account.getId());
            });
        }, db.getUserInteractionWriteExecutor())
                .thenRunAsync(() -> this.schedulePush(account), workExecutor);
    }

    @AnyThread
    @NonNull
    public CompletableFuture<Void> createTable(@NonNull Account account,
                                               @NonNull Table table) {
        return supplyAsync(() -> {

            table.setStatus(DBStatus.LOCAL_EDITED);
            table.setAccountId(account.getId());

            return table;

        }, workExecutor)
                .thenAcceptAsync(db.getTableDao()::insert, db.getUserInteractionWriteExecutor())
                .thenApplyAsync(v -> account, workExecutor)
                .thenAcceptAsync(this::schedulePush, workExecutor);
    }

    @AnyThread
    public CompletableFuture<Void> updateTable(@NonNull Account account,
                                               @NonNull Table table) {
        return supplyAsync(() -> {

            if (!table.hasManagePermission()) {
                throw new CompletionException(new InsufficientPermissionException(EPermissionV2Dto.MANAGE));
            }

            table.setStatus(DBStatus.LOCAL_EDITED);

            return table;

        }, workExecutor)
                .thenAcceptAsync(db.getTableDao()::update, db.getUserInteractionWriteExecutor())
                .thenApplyAsync(v -> account, workExecutor)
                .thenAcceptAsync(this::schedulePush, workExecutor);
    }

    @AnyThread
    public CompletableFuture<Void> deleteTable(@NonNull Table table) {
        return runAsync(() -> {

            if (!table.hasManagePermission()) {
                throw new CompletionException(new InsufficientPermissionException(EPermissionV2Dto.MANAGE));
            }

            table.setStatus(DBStatus.LOCAL_DELETED);

        }, workExecutor)
                .thenRunAsync(() -> db.runInTransaction(() -> {
                    db.getTableDao().update(table);
                    db.getAccountDao().guessCurrentTable(table.getAccountId());
                }), db.getUserInteractionWriteExecutor())
                .thenApplyAsync(v -> db.getAccountDao().getAccountById(table.getAccountId()), db.getUserInteractionReadExecutor())
                .thenAcceptAsync(this::schedulePush, workExecutor);
    }

    @AnyThread
    @NonNull
    public CompletableFuture<Void> createColumn(@NonNull Account account,
                                                @NonNull Table table,
                                                @NonNull FullColumn fullColumn) {
        final var column = fullColumn.getColumn();
        return supplyAsync(() -> {

            if (!table.hasManagePermission()) {
                throw new CompletionException(new InsufficientPermissionException(EPermissionV2Dto.MANAGE));
            }

            column.setStatus(DBStatus.LOCAL_EDITED);
            column.setAccountId(account.getId());

            return column;

        }, workExecutor)
                .thenComposeAsync(v -> switch (column.getDataType()) {

                    case SELECTION, SELECTION_MULTI -> runAsync(() -> db.runInTransaction(() -> {
                        final long insertedColumnId = db.getColumnDao().insert(column);
                        column.setId(insertedColumnId);

                        fullColumn.getSelectionOptions()
                                .stream()
                                .peek(item -> item.setColumnId(column.getId()))
                                .forEach(item -> item.setId(db.getSelectionOptionDao().insert(item)));

                        fullColumn.getDefaultSelectionOptions()
                                .stream()
                                .map(DefaultValueSelectionOptionCrossRef::from)
                                .forEach(db.getDefaultValueSelectionOptionCrossRefDao()::insert);
                    }), db.getUserInteractionWriteExecutor());

                    case USERGROUP -> runAsync(() -> db.runInTransaction(() -> {
                        column.setId(db.getColumnDao().insert(column));
                        DefaultUserGroups.save(db, fullColumn);
                    }), db.getUserInteractionWriteExecutor());

                    default -> completedFuture(column)
                            .thenApplyAsync(db.getColumnDao()::insert, db.getUserInteractionWriteExecutor())
                            .thenAcceptAsync(column::setId, workExecutor);

                }, workExecutor)
                .thenApplyAsync(v -> account, workExecutor)
                .thenAcceptAsync(this::schedulePush, workExecutor);
    }

    @AnyThread
    @NonNull
    public CompletableFuture<Void> updateColumn(@NonNull Account account,
                                                @NonNull Table table,
                                                @NonNull FullColumn fullColumn) {
        final var column = fullColumn.getColumn();
        return supplyAsync(() -> {

            if (!table.hasManagePermission()) {
                throw new CompletionException(new InsufficientPermissionException(EPermissionV2Dto.MANAGE));
            }

            column.setStatus(DBStatus.LOCAL_EDITED);

            return column;

        }, workExecutor)
                .thenComposeAsync(v -> switch (column.getDataType()) {

                    case SELECTION, SELECTION_MULTI -> analyzeSelectionOptions(fullColumn)
                            .thenAcceptAsync(crudItems -> db.runInTransaction(() -> {
                                db.getColumnDao().update(column);

                                crudItems.toDelete()
                                        .forEach(db.getSelectionOptionDao()::delete);

                                crudItems.toUpdate()
                                        .stream()
                                        .peek(selectionOption -> selectionOption.setColumnId(column.getId()))
                                        .forEach(db.getSelectionOptionDao()::update);

                                crudItems.toInsert()
                                        .stream()
                                        .peek(selectionOption -> selectionOption.setColumnId(column.getId()))
                                        .forEach(selectionOption -> {
                                            final long selectionOptionId = db.getSelectionOptionDao().insert(selectionOption);
                                            selectionOption.setId(selectionOptionId);
                                        });

                                final var targetDefaultSelectionOptionIds = fullColumn.getDefaultSelectionOptions()
                                        .stream()
                                        .map(SelectionOption::getId)
                                        .filter(Objects::nonNull)
                                        .collect(toUnmodifiableSet());

                                db.getDefaultValueSelectionOptionCrossRefDao().deleteExcept(column.getId(), targetDefaultSelectionOptionIds);
                                fullColumn.getDefaultSelectionOptions()
                                        .stream()
                                        .map(DefaultValueSelectionOptionCrossRef::from)
                                        .forEach(db.getDefaultValueSelectionOptionCrossRefDao()::upsert);
                            }), db.getUserInteractionWriteExecutor());

                    case USERGROUP -> runAsync(() -> db.runInTransaction(() -> {
                        db.getColumnDao().update(column);
                        DefaultUserGroups.save(db, fullColumn);
                    }), db.getUserInteractionWriteExecutor());

                    default ->
                            runAsync(() -> db.getColumnDao().update(column), db.getUserInteractionWriteExecutor());

                }, workExecutor)
                .thenApplyAsync(v -> account, workExecutor)
                .thenAcceptAsync(this::schedulePush, workExecutor);
    }

    /// Analyzes [SelectionOption]s to check whether they are intended to get deleted, inserted or updated
    ///
    /// @return CrudItems
    private CompletableFuture<CrudItems<SelectionOption>> analyzeSelectionOptions(@NonNull FullColumn fullColumn) {
        return supplyAsync(() -> db.getSelectionOptionDao().getSelectionOptionIds(fullColumn.getColumn().getId()), db.getUserInteractionReadExecutor())
                .thenApplyAsync(selectionOptionIds -> {
                    final var toUpdate = new ArrayList<SelectionOption>();
                    final var toInsert = new ArrayList<SelectionOption>();
                    final var newSelectionOptions = fullColumn.getSelectionOptions();

                    for (final var newSelectionOption : newSelectionOptions) {

                        if (newSelectionOption.getId() == 0L) {
                            newSelectionOption.setColumnId(fullColumn.getColumn().getId());
                            toInsert.add(newSelectionOption);

                        } else {
                            if (selectionOptionIds.contains(newSelectionOption.getId())) {
                                toUpdate.add(newSelectionOption);
                            }
                        }

                    }

                    final var toDelete = selectionOptionIds
                            .stream()
                            .filter(id -> newSelectionOptions
                                    .stream()
                                    .noneMatch(selectionOption -> Objects.equals(selectionOption.getId(), id)))
                            .collect(Collectors.toSet());

                    return new CrudItems<>(toDelete, toUpdate, toInsert);
                }, workExecutor);
    }

    private record CrudItems<T>(
            @NonNull Collection<Long> toDelete,
            @NonNull Collection<T> toUpdate,
            @NonNull Collection<T> toInsert
    ) {
    }

    @AnyThread
    @NonNull
    public CompletableFuture<Void> reorderColumn(@NonNull Account account,
                                                 long tableId,
                                                 @NonNull List<Long> newColumnOrder) {
        return runAsync(() -> db.runInTransaction(() -> {
            final var table = db.getTableDao().getTable(tableId);

            if (!table.hasManagePermission()) {
                throw new CompletionException(new InsufficientPermissionException(EPermissionV2Dto.MANAGE));
            }

            table.setColumnOrder(ColumnOrder.toRemoteIds(db.getColumnDao().getNotDeletedColumns(tableId), newColumnOrder));
            table.setColumnOrderChanged(true);
            table.setStatus(DBStatus.LOCAL_EDITED);
            db.getTableDao().update(table);
        }), db.getUserInteractionWriteExecutor())
                .thenRunAsync(() -> this.schedulePush(account), workExecutor);
    }

    @AnyThread
    @NonNull
    public CompletableFuture<Void> deleteColumn(@NonNull Table table, @NonNull Column column) {
        return supplyAsync(() -> {

            if (!table.hasManagePermission()) {
                throw new CompletionException(new InsufficientPermissionException(EPermissionV2Dto.MANAGE));
            }

            column.setStatus(DBStatus.LOCAL_DELETED);

            return column;

        }, workExecutor)
                .thenAcceptAsync(db.getColumnDao()::update, db.getUserInteractionWriteExecutor())
                .thenApplyAsync(v -> db.getAccountDao().getAccountById(column.getAccountId()), db.getUserInteractionReadExecutor())
                .thenAcceptAsync(this::schedulePush, workExecutor);
    }

    @AnyThread
    @NonNull
    public CompletableFuture<Void> createRow(@NonNull Account account,
                                             @NonNull Table table,
                                             @NonNull Row row,
                                             @NonNull Collection<FullData> fullDataSet) {
        return runAsync(() -> {

            if (!table.hasCreatePermission()) {
                throw new CompletionException(new InsufficientPermissionException(EPermissionV2Dto.CREATE));
            }

            row.setAccountId(account.getId());
            rowStore.createLocalRow(row, fullDataSet);

        }, db.getUserInteractionWriteExecutor())
                .thenApplyAsync(v -> account, workExecutor)
                .thenAcceptAsync(this::schedulePush, workExecutor);
    }

    @AnyThread
    @NonNull
    public CompletableFuture<Void> updateRow(@NonNull Account account,
                                             @NonNull Table table,
                                             @NonNull Row row,
                                             @NonNull Collection<FullData> fullDataSet) {
        return supplyAsync(() -> {

            if (!table.hasUpdatePermission()) {
                throw new CompletionException(new InsufficientPermissionException(EPermissionV2Dto.UPDATE));
            }

            row.setAccountId(account.getId());

            return row;

        }, workExecutor)
                .thenAcceptAsync(v -> rowStore.saveLocalEdits(row, fullDataSet, account.getTablesVersion()), db.getUserInteractionWriteExecutor())
                .thenApplyAsync(v -> account, workExecutor)
                .thenAcceptAsync(this::schedulePush, workExecutor);
    }

    /// @return all changes of the given [Table] the user has to decide about because the server has a different state
    @MainThread
    public LiveData<List<LocalChange>> getUnresolvedChanges$(@NonNull Table table) {
        return new ReactiveLiveData<>(db.getLocalChangeDao().getUnresolved$(table.getId()))
                .distinctUntilChanged();
    }

    /// @return [Optional#empty()] if row or column do not exist anymore
    @AnyThread
    @NonNull
    public CompletableFuture<Optional<ChangeDetails>> getChangeDetails(@NonNull Account account,
                                                                       @NonNull LocalChange localChange) {
        return supplyAsync(() -> {
            final var row = db.getRowDao().get(localChange.getRowId());

            if (row == null) {
                return Optional.empty();
            }

            final var columns = db.getColumnDao().getNotDeletedColumns(row.getTableId());
            final var rowData = db.getDataDao().getColumnIdAndFullData(row.getId());

            return columns.stream()
                    .filter(column -> column.getColumn().getId() == localChange.getColumnId())
                    .findAny()
                    .map(column -> new ChangeDetails(
                            columns,
                            rowData,
                            column,
                            rowStore.getServerValue(account.getId(), localChange, column, account.getTablesVersion())));
        }, db.getUserInteractionReadExecutor());
    }

    @AnyThread
    @NonNull
    public CompletableFuture<Void> keepLocalValue(@NonNull Account account,
                                                  @NonNull LocalChange localChange,
                                                  @NonNull FullColumn fullColumn) {
        return runAsync(() -> rowStore.keepLocalValue(account.getId(), localChange, fullColumn, account.getTablesVersion()), db.getUserInteractionWriteExecutor())
                .thenRunAsync(() -> this.schedulePush(account), workExecutor);
    }

    @AnyThread
    @NonNull
    public CompletableFuture<Void> useServerValue(@NonNull Account account,
                                                  @NonNull LocalChange localChange,
                                                  @NonNull FullColumn fullColumn) {
        return runAsync(() -> rowStore.useServerValue(account.getId(), localChange, fullColumn, account.getTablesVersion()), db.getUserInteractionWriteExecutor());
    }

    @AnyThread
    @NonNull
    public CompletableFuture<Void> restoreRowDeletedOnServer(@NonNull Account account, long rowId) {
        return runAsync(() -> rowStore.restoreDeletedRow(rowId), db.getUserInteractionWriteExecutor())
                .thenRunAsync(() -> this.schedulePush(account), workExecutor);
    }

    @AnyThread
    @NonNull
    public CompletableFuture<Void> discardRowDeletedOnServer(long rowId) {
        return runAsync(() -> rowStore.discardDeletedRow(rowId), db.getUserInteractionWriteExecutor());
    }

    /// @param columns     all columns of the table in their order
    /// @param rowData     IDs of columns and local values of the affected row
    /// @param column      affected column
    /// @param serverValue current value of the affected cell on the server
    public record ChangeDetails(
            @NonNull List<FullColumn> columns,
            @NonNull Map<Long, FullData> rowData,
            @NonNull FullColumn column,
            @NonNull FullData serverValue
    ) {
    }

    @AnyThread
    @NonNull
    public CompletableFuture<Void> deleteRow(@NonNull Table table, @NonNull Row row) {
        return supplyAsync(() -> {

            if (!table.hasDeletePermission()) {
                throw new CompletionException(new InsufficientPermissionException(EPermissionV2Dto.DELETE));
            }

            row.setStatus(DBStatus.LOCAL_DELETED);

            return row;

        }, workExecutor)
                .thenAcceptAsync(db.getRowDao()::update, db.getUserInteractionWriteExecutor())
                .thenApplyAsync(v -> db.getAccountDao().getAccountById(row.getAccountId()), db.getUserInteractionReadExecutor())
                .thenAcceptAsync(this::schedulePush, workExecutor);
    }

    @AnyThread
    @NonNull
    public CompletableFuture<List<FullColumn>> getNotDeletedColumns(@NonNull Table table) {
        return supplyAsync(() -> ColumnOrder.apply(
                db.getColumnDao().getNotDeletedColumns(table.getId()),
                Optional.ofNullable(db.getTableDao().getTable(table.getId())).map(Table::getColumnOrder).orElse(null)), db.getUserInteractionReadExecutor());
    }

    /// @param view `null` to get all columns of the table
    @AnyThread
    @NonNull
    public CompletableFuture<List<FullColumn>> getNotDeletedColumns(@NonNull Table table, @Nullable SavedView view) {
        return view == null
                ? getNotDeletedColumns(table)
                : getNotDeletedColumns(table).thenApplyAsync(columns -> ViewProcessor.getColumns(columns, view), workExecutor);
    }

    @AnyThread
    public CompletableFuture<Map<Long, FullData>> getRawColumnIdAndFullData(long rowId) {
        return supplyAsync(() -> db.getDataDao().getColumnIdAndFullData(rowId), db.getUserInteractionReadExecutor());
    }

    /// @noinspection UnusedReturnValue
    @AnyThread
    public CompletableFuture<Void> updateCurrentRow(long tableId, @NonNull Long currentRowId) {
        return runAsync(() -> db.getTableDao().updateCurrentRow(tableId, currentRowId), db.getUserInteractionWriteExecutor());
    }

    /// @return all tables of the given account which can be linked by a column
    @NonNull
    public CompletableFuture<List<RelationTarget>> getRelationTargets(@NonNull Account account) {
        return supplyAsync(() -> db.getTableDao().getTablesWithReadPermission(account.getId()).stream()
                .filter(table -> !table.isViewOnly() && table.getRemoteId() != null && table.getStatus() != DBStatus.LOCAL_DELETED)
                .map(table -> new RelationTarget(table, db.getColumnDao().getNotDeletedColumns(table.getId()).stream()
                        .map(FullColumn::getColumn)
                        .filter(column -> column.getRemoteId() != null && column.getDataType() != EDataType.UNKNOWN)
                        .toList()))
                .filter(target -> !target.labelColumns().isEmpty())
                .toList(), db.getUserInteractionReadExecutor());
    }

    /// @param labelColumns columns whose values can be used as label for linked rows
    public record RelationTarget(@NonNull Table table, @NonNull List<Column> labelColumns) {
    }
}
