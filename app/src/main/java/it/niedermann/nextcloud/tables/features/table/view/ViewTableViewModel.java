package it.niedermann.nextcloud.tables.features.table.view;

import android.net.Uri;
import androidx.core.content.FileProvider;
import androidx.lifecycle.Observer;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.util.concurrent.CompletionException;
import it.niedermann.nextcloud.tables.util.CsvExporter;
import android.app.Application;
import android.util.Range;

import androidx.annotation.AnyThread;
import androidx.annotation.MainThread;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import it.niedermann.nextcloud.tables.repository.query.TableQueryProcessor;
import it.niedermann.nextcloud.tables.repository.query.TableQuery;
import it.niedermann.android.reactivelivedata.ReactiveLiveData;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.Column;
import it.niedermann.nextcloud.tables.database.entity.LocalChange;
import it.niedermann.nextcloud.tables.database.entity.Row;
import it.niedermann.nextcloud.tables.database.entity.Table;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.database.model.FullData;
import it.niedermann.nextcloud.tables.database.model.FullTable;
import it.niedermann.nextcloud.tables.repository.AccountRepository;
import it.niedermann.nextcloud.tables.repository.TablesRepository;

@MainThread
public class ViewTableViewModel extends AndroidViewModel {

    private final SavedStateHandle savedStateHandle;
    private final AccountRepository accountRepository;
    private final TablesRepository tablesRepository;

    private final LiveData<Boolean> userInitiatedTableChangeActive;
    private final MutableLiveData<TableFilter> tableFilter;
    private final MutableLiveData<TableQuery> tableQuery;
    private final TableQueryProcessor tableQueryProcessor = new TableQueryProcessor();
    /// One thread only to keep the order of the results
    private final ExecutorService queryExecutor = Executors.newSingleThreadExecutor();
    private final ExecutorService exportExecutor = Executors.newSingleThreadExecutor();

    public ViewTableViewModel(@NonNull Application application,
                              @NonNull SavedStateHandle savedStateHandle) {
        super(application);
        this.savedStateHandle = savedStateHandle;
        accountRepository = new AccountRepository(application);
        tablesRepository = new TablesRepository(application);

        userInitiatedTableChangeActive = savedStateHandle.getLiveData("userInitiatedTableChangeActive", false);
        tableFilter = savedStateHandle.getLiveData("tableFilter", null);
        tableQuery = savedStateHandle.getLiveData("tableQuery", null);
    }

    @NonNull
    public LiveData<Account> getCurrentAccount$() {
        return accountRepository.getCurrentAccount();
    }

    @NonNull
    public LiveData<UiState> getUiState() {
        return new ReactiveLiveData<>(getCurrentAccount$())
                .flatMap(account -> {
                    if (account == null) {
                        return new MutableLiveData<>();
                    }

                    if (account.getCurrentTable() == null) {
                        return new MutableLiveData<>(new UiState(account, null, Collections.emptyList(), new TableQuery(0)));
                    }

                    return new ReactiveLiveData<>(tablesRepository.getNotDeletedTable$(account.getCurrentTable()))
                            .flatMap(table -> getFullTable$(table, account.getCurrentView()))
                            .combineWith(() -> tableQuery)
                            .map(args -> {
                                final var query = args.second;
                                final var fullTable = args.first == null ? null : tableQueryProcessor.apply(args.first, query);
                                final var dataGrid = Optional
                                        .ofNullable(fullTable)
                                        .map(this::dataToGrid)
                                        .orElseGet(Collections::emptyList);
                                return new UiState(account, fullTable, dataGrid, getQuery(fullTable, query));
                            }, queryExecutor);
                });
    }

    /// @return empty query if the given one belongs to another table or view
    @NonNull
    private static TableQuery getQuery(@Nullable FullTable fullTable, @Nullable TableQuery query) {
        if (fullTable == null) {
            return new TableQuery(0);
        } else if (query != null && query.belongsTo(fullTable)) {
            return query;
        }
        final var view = fullTable.getView();
        return new TableQuery(fullTable.getTable().getId(), view == null ? null : view.getId());
    }

    @NonNull
    public LiveData<FullTable> getFullTable$(@Nullable Table table, @Nullable Long viewId) {
        if (table == null) {
            return new MutableLiveData<>(null);
        }

        return new ReactiveLiveData<>(tableFilter)
                .map(tableFilter -> Optional
                        .ofNullable(tableFilter)
                        .or(() -> Optional
                                .ofNullable(table.getCurrentRow())
                                .map(currentRow -> new TableFilter(currentRow, currentRow)))
                        .map(tf -> new Range<>(tf.requestedMinRowPosition(), tf.requestedMaxRowPosition()))
                        .map(range -> new Range<>(Math.max(0L, range.getLower() - 10), range.getUpper() + 10))
                        .orElse(new Range<>(0L, 0L)))
                .flatMap(range -> {
                    tablesRepository.updateCurrentRow(table.getId(), range.getLower());
                    return tablesRepository.getFullTable$(table.getId(), viewId, range);
                });
    }

    public void setQuery(@NonNull TableQuery query) {
        savedStateHandle.set("tableQuery", query);
    }

    /// Exports the current table. The app might have been restarted while the user was choosing the file,
    /// therefore the rows are loaded again instead of relying on a displayed state.
    @NonNull
    public CompletableFuture<Void> exportCsv(@NonNull Uri uri) {
        final var result = new CompletableFuture<FullTable>();
        final var uiState = getUiState();
        uiState.observeForever(new Observer<>() {
            @Override
            public void onChanged(@Nullable UiState state) {
                if (state != null && state.currentFullTable() != null) {
                    uiState.removeObserver(this);
                    result.complete(state.currentFullTable());
                }
            }
        });
        return result.thenAcceptAsync(fullTable -> {
            // "wt" truncates a file which is going to be overwritten
            try (final var outputStream = getApplication().getContentResolver().openOutputStream(uri, "wt")) {
                if (outputStream == null) {
                    throw new IOException("Could not open " + uri);
                }
                new CsvExporter(getApplication()).write(fullTable, outputStream);
            } catch (IOException e) {
                throw new CompletionException(e);
            }
        }, exportExecutor);
    }

    /// @return address of a temporary file other apps can get access to
    @NonNull
    public CompletableFuture<Uri> exportCsvForSharing(@NonNull FullTable fullTable) {
        return CompletableFuture.supplyAsync(() -> {
            final var directory = new File(getApplication().getCacheDir(), "exports");
            try {
                Files.createDirectories(directory.toPath());
                final var previousExports = directory.listFiles();
                if (previousExports != null) {
                    for (final var file : previousExports) {
                        Files.deleteIfExists(file.toPath());
                    }
                }

                final var file = new File(directory, CsvExporter.getFileName(fullTable.getTable(), LocalDateTime.now()));
                try (final var outputStream = new BufferedOutputStream(new FileOutputStream(file))) {
                    new CsvExporter(getApplication()).write(fullTable, outputStream);
                }
                return FileProvider.getUriForFile(getApplication(), getApplication().getPackageName() + ".files", file);
            } catch (IOException e) {
                throw new CompletionException(e);
            }
        }, exportExecutor);
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        queryExecutor.shutdown();
        exportExecutor.shutdown();
    }

    public void requestRowPositionRange(@NonNull Range<Long> tableFilter) {
        savedStateHandle.set("tableFilter", new TableFilter(tableFilter.getLower(), tableFilter.getUpper()));
    }

    @AnyThread
    @NonNull
    public CompletableFuture<Void> deleteRow(@NonNull Table table, @NonNull Row row) {
        return tablesRepository.deleteRow(table, row);
    }

    @AnyThread
    @NonNull
    public CompletableFuture<Void> deleteColumn(@NonNull Table table, @NonNull Column column) {
        return tablesRepository.deleteColumn(table, column);
    }

    /// @return changes in the current table the user has to decide about
    @NonNull
    public LiveData<List<LocalChange>> getUnresolvedChanges() {
        return new ReactiveLiveData<>(getCurrentAccount$())
                .flatMap(account -> account == null || account.getCurrentTable() == null
                        ? new MutableLiveData<>(null)
                        : tablesRepository.getNotDeletedTable$(account.getCurrentTable()))
                .flatMap(table -> table == null
                        ? new MutableLiveData<>(Collections.emptyList())
                        : tablesRepository.getUnresolvedChanges$(table));
    }

    @NonNull
    public CompletableFuture<Optional<TablesRepository.ChangeDetails>> getChangeDetails(@NonNull Account account, @NonNull LocalChange change) {
        return tablesRepository.getChangeDetails(account, change);
    }

    @NonNull
    public CompletableFuture<Void> keepLocalValue(@NonNull Account account, @NonNull LocalChange change, @NonNull FullColumn column) {
        return tablesRepository.keepLocalValue(account, change, column);
    }

    @NonNull
    public CompletableFuture<Void> useServerValue(@NonNull Account account, @NonNull LocalChange change, @NonNull FullColumn column) {
        return tablesRepository.useServerValue(account, change, column);
    }

    @NonNull
    public CompletableFuture<Void> restoreRowDeletedOnServer(@NonNull Account account, long rowId) {
        return tablesRepository.restoreRowDeletedOnServer(account, rowId);
    }

    @NonNull
    public CompletableFuture<Void> discardRowDeletedOnServer(long rowId) {
        return tablesRepository.discardRowDeletedOnServer(rowId);
    }

    /// @return a two dimensional grid of `FullData`, the outer `List` are the `FullRows`,
    /// the inner `List` are the `Columns`. `FullData` is copied into the grid by reference.
    /// TODO Idea to speed up: Query Map<Long, Column> / Map<Long, Row>
    /// TODO Migrate FullData to a database View
    private List<List<FullData>> dataToGrid(@NonNull FullTable fullTable) {
        final var fullRows = fullTable.getRows();
        final var fullColumns = fullTable.getColumns();

        if (fullRows.isEmpty() || fullColumns.isEmpty()) {
            return Collections.emptyList();
        }

        final var dataGrid = new ArrayList<List<FullData>>(Collections.nCopies(fullRows.size(), null));

        for (int rowPosition = 0; rowPosition < fullRows.size(); rowPosition++) {
            final var columnsForCurrentRow = new ArrayList<FullData>(Collections.nCopies(fullColumns.size(), null));
            dataGrid.set(rowPosition, columnsForCurrentRow);

            for (int columnPosition = 0; columnPosition < fullColumns.size(); columnPosition++) {

                final var targetColumnId = fullColumns.get(columnPosition).getColumn().getId();
                final var finalColumnPosition = columnPosition;

                fullRows.get(rowPosition).getFullData()
                        .stream()
                        .filter(data -> data.getData().getColumnId() == targetColumnId)
                        .findAny()
                        .ifPresentOrElse(
                                data -> columnsForCurrentRow.set(finalColumnPosition, data),
                                () -> columnsForCurrentRow.set(finalColumnPosition, new FullData()));

            }
            dataGrid.set(rowPosition, columnsForCurrentRow);
        }

        return dataGrid;
    }

    public record UiState(
            @NonNull Account account,
            @Nullable FullTable currentFullTable,
            @NonNull List<List<FullData>> dataGrid,
            @NonNull TableQuery query
    ) {
    }

    public record TableFilter(
            long requestedMinRowPosition,
            long requestedMaxRowPosition
    ) implements Serializable {
    }
}
