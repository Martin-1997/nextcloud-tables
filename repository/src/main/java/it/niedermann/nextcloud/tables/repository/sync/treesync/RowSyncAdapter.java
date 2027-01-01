package it.niedermann.nextcloud.tables.repository.sync.treesync;

import static java.util.Objects.requireNonNull;
import static java.util.concurrent.CompletableFuture.allOf;
import static java.util.concurrent.CompletableFuture.completedFuture;
import static java.util.concurrent.CompletableFuture.runAsync;
import static java.util.concurrent.CompletableFuture.supplyAsync;
import static java.util.function.Predicate.not;
import static java.util.stream.Collectors.toMap;

import com.google.gson.JsonElement;

import android.content.Context;
import android.util.Pair;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

import it.niedermann.nextcloud.tables.database.TablesDatabase;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.Row;
import it.niedermann.nextcloud.tables.database.entity.SelectionOption;
import it.niedermann.nextcloud.tables.database.entity.Table;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.database.model.TablesVersion;
import it.niedermann.nextcloud.tables.remote.RequestHelper;
import it.niedermann.nextcloud.tables.remote.tablesV1.TablesV1API;
import it.niedermann.nextcloud.tables.remote.tablesV1.model.FetchRowResponseV1Dto;
import it.niedermann.nextcloud.tables.remote.tablesV1.model.UpdateRowRequestV1Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.ENodeCollectionV2Dto;
import it.niedermann.nextcloud.tables.repository.sync.changes.RowStore;
import it.niedermann.nextcloud.tables.repository.sync.mapper.tablesV1.FetchAndPutRowV1Mapper;
import it.niedermann.nextcloud.tables.repository.sync.mapper.tablesV2.CreateRowResponseV2Mapper;
import it.niedermann.nextcloud.tables.repository.sync.report.SyncStatusReporter;

class RowSyncAdapter extends AbstractSyncAdapter<Table> {

    private static final int HTTP_NOT_FOUND = 404;
    private static final Logger logger = Logger.getLogger(RowSyncAdapter.class.getSimpleName());

    private final FetchAndPutRowV1Mapper fetchRowV1Mapper;
    private final CreateRowResponseV2Mapper createRowV2Mapper;
    private final RowStore rowStore;

    protected RowSyncAdapter(@NonNull Context context,
                             @Nullable SyncStatusReporter reporter) {
        this(context, reporter,
                new FetchAndPutRowV1Mapper(),
                new CreateRowResponseV2Mapper());
    }

    private RowSyncAdapter(@NonNull Context context,
                           @Nullable SyncStatusReporter reporter,
                           @NonNull FetchAndPutRowV1Mapper fetchRowV1Mapper,
                           @NonNull CreateRowResponseV2Mapper createRowV2Mapper) {
        super(context, reporter);
        this.fetchRowV1Mapper = fetchRowV1Mapper;
        this.createRowV2Mapper = createRowV2Mapper;
        this.rowStore = new RowStore(db);
    }

    @VisibleForTesting
    RowSyncAdapter(@NonNull Context context,
                   @NonNull TablesDatabase db,
                   @NonNull RequestHelper requestHelper) {
        super(context, null, db, requestHelper);
        this.fetchRowV1Mapper = new FetchAndPutRowV1Mapper();
        this.createRowV2Mapper = new CreateRowResponseV2Mapper();
        this.rowStore = new RowStore(db);
    }

    @NonNull
    @Override
    public CompletableFuture<Void> pushLocalCreations(@NonNull Account account, @NonNull Table table) {
        return supplyAsync(() -> db.getRowDao().getLocallyCreatedRows(account.getId(), table.getId()), db.getSyncReadExecutor())
                .thenComposeAsync(fullRowsToUpdate -> {
                    logger.log(Level.FINE, () -> "------ Pushing " + fullRowsToUpdate.size() + " local row creations for " + account.getAccountName());

                    final var version = account.getTablesVersion();

                    if (version == null) {
                        throw new IllegalStateException(TablesVersion.class.getSimpleName() + " is null. Capabilities need to be synchronized before pushing local changes.");
                    }

                    return allOf(fullRowsToUpdate.stream()
                            .peek(fullRow -> logger.info("------ → PUT/POST: " + fullRow.getRow().getId()))
                            .map(fullRow -> {
                                final var rowId = fullRow.getRow().getId();
                                return supplyAsync(() -> Optional.ofNullable(rowStore.prepareCreation(rowId, version)), db.getSyncReadExecutor())
                                        .thenComposeAsync(creation -> creation.isPresent()
                                                ? pushCreation(account, version, rowId, creation.get())
                                                : CompletableFuture.<Void>completedFuture(null), workExecutor)
                                        .handleAsync(provideDebugContext(fullRow), workExecutor);
                            }).toArray(CompletableFuture[]::new));
                }, workExecutor);
    }

    @NonNull
    private CompletableFuture<Void> pushCreation(@NonNull Account account,
                                                 @NonNull TablesVersion version,
                                                 long rowId,
                                                 @NonNull RowStore.Creation creation) {
        final var createRowDto = createRowV2Mapper.toCreateRowV2Dto(version, creation.fullRow().getFullData());
        // TODO maybe preload map of table local / remote IDs?
        return supplyAsync(() -> db.getTableDao().getRemoteId(creation.fullRow().getRow().getTableId()), db.getSyncReadExecutor())
                .thenComposeAsync(tableRemoteId -> requestHelper.executeTablesV2Request(account, api -> api.createRow(ENodeCollectionV2Dto.TABLES, tableRemoteId, createRowDto)), workExecutor)
                .thenComposeAsync(response -> {
                    if (!response.isSuccessful()) {
                        serverErrorHandler.responseToException(response, "Could not push local row creations for " + rowId, false).ifPresent(this::throwError);
                        return completedFuture(null);
                    }

                    final var body = response.body();

                    if (body == null || body.ocs() == null || body.ocs().data() == null) {
                        throw new NullPointerException("Pushing changes for row with local ID " + rowId + " was successfully, but response body was empty");
                    }

                    return runAsync(() -> rowStore.creationSucceeded(rowId, body.ocs().data().remoteId(), creation), db.getSyncWriteExecutor());
                }, workExecutor);
    }

    /// Pushes only cells that have been changed locally and whose value has not been changed on the server in the meantime.
    @NonNull
    @Override
    public CompletableFuture<Void> pushLocalUpdates(@NonNull Account account, @NonNull Table table) {
        return supplyAsync(() -> new Pair<>(
                db.getRowDao().getLocallyEditedRows(account.getId(), table.getId()),
                db.getColumnDao().getNotDeletedColumns(table.getId())
        ), db.getSyncReadExecutor())
                .thenComposeAsync(rowsAndColumns -> {
                    final var fullRowsToUpdate = rowsAndColumns.first;
                    final var columns = rowsAndColumns.second.stream().collect(toMap(fullColumn -> fullColumn.getColumn().getId(), fullColumn -> fullColumn));
                    logger.log(Level.FINE, () -> "------ Pushing " + fullRowsToUpdate.size() + " local row updates for " + account.getAccountName());

                    final var version = account.getTablesVersion();

                    if (version == null) {
                        throw new IllegalStateException(TablesVersion.class.getSimpleName() + " is null. Capabilities need to be synchronized before pushing local changes.");
                    }

                    return allOf(fullRowsToUpdate.stream()
                            .map(fullRow -> pushUpdate(account, version, fullRow.getRow(), columns)
                                    .handleAsync(provideDebugContext(fullRow), workExecutor))
                            .toArray(CompletableFuture[]::new));
                }, workExecutor);
    }

    @NonNull
    private CompletableFuture<Void> pushUpdate(@NonNull Account account,
                                               @NonNull TablesVersion version,
                                               @NonNull Row row,
                                               @NonNull Map<Long, FullColumn> columns) {
        final var rowId = row.getId();
        final long rowRemoteId = requireNonNull(row.getRemoteId());

        return requestHelper.executeTablesV1Request(account, api -> api.getRow(rowRemoteId))
                .thenComposeAsync(response -> {
                    if (response.code() == HTTP_NOT_FOUND) {
                        logger.info(() -> "------ → Row " + rowRemoteId + " has been deleted on the server");
                        return runAsync(() -> rowStore.rowDeletedOnServer(rowId), db.getSyncWriteExecutor());
                    }

                    if (!response.isSuccessful()) {
                        serverErrorHandler.responseToException(response, "Could not check row " + rowRemoteId + " for changes", false).ifPresent(this::throwError);
                        return completedFuture(null);
                    }

                    final var rowDto = response.body();

                    if (rowDto == null) {
                        throw new NullPointerException("Response body for row " + rowRemoteId + " was empty");
                    }

                    return supplyAsync(() -> rowStore.prepareUpdate(account.getId(), rowId, toServerValues(rowDto), columns, version), db.getSyncWriteExecutor())
                            .thenComposeAsync(cells -> pushCells(account, rowId, rowRemoteId, cells), workExecutor);
                }, workExecutor);
    }

    @NonNull
    private CompletableFuture<Void> pushCells(@NonNull Account account,
                                              long rowId,
                                              long rowRemoteId,
                                              @NonNull Collection<RowStore.PushedCell> cells) {
        if (cells.isEmpty()) {
            return runAsync(() -> rowStore.updateSucceeded(rowId, cells), db.getSyncWriteExecutor());
        }

        logger.info(() -> "------ → PUT: " + cells.size() + " cells of row " + rowRemoteId);

        final var updateRowDto = new UpdateRowRequestV1Dto(cells.stream().collect(toMap(
                RowStore.PushedCell::columnRemoteId,
                RowStore.PushedCell::remoteValue)));

        return requestHelper.executeTablesV1Request(account, api -> api.updateRow(rowRemoteId, updateRowDto))
                .thenComposeAsync(response -> {
                    logger.info(() -> "------ → HTTP " + response.code());

                    if (!response.isSuccessful()) {
                        serverErrorHandler.responseToException(response, "Could not push local changes for row " + rowRemoteId, false).ifPresent(this::throwError);
                        return completedFuture(null);
                    }

                    return runAsync(() -> rowStore.updateSucceeded(rowId, cells), db.getSyncWriteExecutor());
                }, workExecutor);
    }

    @NonNull
    private Map<Long, JsonElement> toServerValues(@NonNull FetchRowResponseV1Dto rowDto) {
        final var values = new HashMap<Long, JsonElement>();

        Optional.ofNullable(rowDto.data())
                .orElseGet(Collections::emptyList)
                .stream()
                .filter(dataDto -> dataDto.remoteColumnId() != null)
                .forEach(dataDto -> values.put(dataDto.remoteColumnId(), dataDto.value()));

        return values;
    }

    @NonNull
    @Override
    public CompletableFuture<Void> pushLocalDeletions(@NonNull Account account, @NonNull Table table) {
        return supplyAsync(() -> db.getRowDao().getLocallyDeletedRows(account.getId(), table.getId()), db.getSyncReadExecutor())
                .thenApplyAsync(rows -> {
                    logger.log(Level.FINE, () -> "------ Pushing " + rows.size() + " local row deletions for " + account.getAccountName());

                    return rows.stream()
                            .peek(row -> logger.info(() -> "------ → DELETE: " + row.getRemoteId()))
                            .map(row -> {
                                if (row.getRemoteId() == null) {
                                    return runAsync(() -> db.getRowDao().delete(row), db.getSyncWriteExecutor());

                                } else {
                                    return requestHelper.executeTablesV1Request(account, api -> api.deleteRow(row.getRemoteId()))
                                            .thenComposeAsync(response -> {
                                                logger.info(() -> "------ → HTTP " + response.code());
                                                if (response.isSuccessful()) {
                                                    return runAsync(() -> db.getRowDao().delete(row), db.getSyncWriteExecutor());
                                                } else {
                                                    serverErrorHandler.responseToException(response, "Could not delete row " + row.getRemoteId(), false).ifPresent(this::throwError);
                                                    return completedFuture(null);
                                                }
                                            });
                                }
                            });
                }, workExecutor)
                .thenApplyAsync(completableFutures -> completableFutures.toArray(CompletableFuture[]::new), workExecutor)
                .thenComposeAsync(CompletableFuture::allOf, workExecutor);
    }

    @NonNull
    @Override
    public CompletableFuture<Void> pullRemoteChanges(@NonNull Account account,
                                                     @NonNull Table table) {
        // Rows that are created while we are fetching must not be considered as missing on the server
        return supplyAsync(() -> new KnownState(
                db.getColumnDao().getNotDeletedColumnRemoteIdsAndFullColumns(table.getId()),
                db.getColumnDao().getNotDeletedSelectionOptions(table.getId()),
                db.getRowDao().getIdsOfPushedRows(table.getId())
        ), db.getSyncReadExecutor())
                .thenComposeAsync(knownState -> fetchAndPersistRows(
                        account, table, 0,
                        ConcurrentHashMap.newKeySet(knownState.rowIds().size()),
                        knownState.columns(),
                        knownState.selectionOptions())
                        .thenAcceptAsync(fetchedRowIds -> rowStore.removeRowsMissingOnServer(knownState.rowIds(), fetchedRowIds), db.getSyncWriteExecutor()), workExecutor);
    }

    private record KnownState(
            @NonNull Map<Long, FullColumn> columns,
            @NonNull Map<Long, List<SelectionOption>> selectionOptions,
            @NonNull List<Long> rowIds
    ) {
    }

    /// @return Collection of [Row#id]s that have been fetched and persisted
    @NonNull
    private CompletableFuture<Collection<Long>> fetchAndPersistRows(@NonNull final Account account,
                                                                    @NonNull final Table table,
                                                                    final int offset,
                                                                    @NonNull final Collection<Long> target,
                                                                    @NonNull final Map<Long, FullColumn> columnRemoteIdsToFullColumns,
                                                                    @NonNull final Map<Long, List<SelectionOption>> columnRemoteIdToSelectionOptions) {

        return checkRemoteIdNotNull(table.getRemoteId())
                .thenComposeAsync(tableRemoteId -> requestHelper.executeTablesV1Request(account, api -> api.getRows(tableRemoteId, TablesV1API.DEFAULT_API_LIMIT_ROWS, offset)), workExecutor)
                .thenComposeAsync(response -> switch (response.code()) {
                    case 200: {
                        final var rowDtos = response.body();

                        if (rowDtos == null) {
                            throw new RuntimeException("Response body is null");
                        }

                        yield allOf(rowDtos.stream().map(rowDto -> supplyAsync(() -> {
                            final var fullRow = fetchRowV1Mapper.toEntity(account.getId(), rowDto, columnRemoteIdsToFullColumns, columnRemoteIdToSelectionOptions, requireNonNull(account.getTablesVersion()));

                            final var row = fullRow.getRow();
                            row.setAccountId(table.getAccountId());
                            row.setTableId(table.getId());
                            row.setETag(response.headers().get(HEADER_ETAG));

                            return fullRow;
                        }, workExecutor)
                                .thenComposeAsync(fullRow -> supplyAsync(() -> rowStore.saveServerRow(fullRow), db.getSyncWriteExecutor())
                                        .thenAcceptAsync(target::add, workExecutor)
                                        .handleAsync(provideDebugContext(table, fullRow.getRow()), workExecutor), workExecutor)).toArray(CompletableFuture[]::new))
                                .thenComposeAsync(v -> {
                                    if (rowDtos.size() < TablesV1API.DEFAULT_API_LIMIT_ROWS) {
                                        return completedFuture(target);
                                    }

                                    final var newOffset = offset + rowDtos.size();
                                    return fetchAndPersistRows(account, table, newOffset, target, columnRemoteIdsToFullColumns, columnRemoteIdToSelectionOptions);
                                }, workExecutor)
                                .handleAsync(provideDebugContext(table), workExecutor);
                    }

                    default: {
                        final var future = new CompletableFuture<Collection<Long>>();
                        serverErrorHandler
                                .responseToException(response, "Could not fetch rows for table with remote ID " + table.getRemoteId(), true)
                                .ifPresentOrElse(
                                        future::completeExceptionally,
                                        () -> future.complete(target));
                        yield future;
                    }
                }, workExecutor);
    }
}
