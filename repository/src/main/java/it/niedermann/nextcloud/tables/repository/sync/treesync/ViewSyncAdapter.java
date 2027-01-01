package it.niedermann.nextcloud.tables.repository.sync.treesync;

import static java.util.Objects.requireNonNull;
import static java.util.concurrent.CompletableFuture.allOf;
import static java.util.concurrent.CompletableFuture.completedFuture;
import static java.util.concurrent.CompletableFuture.runAsync;
import static java.util.concurrent.CompletableFuture.supplyAsync;

import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;
import java.util.function.Function;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Logger;
import java.util.stream.Stream;


import it.niedermann.nextcloud.tables.database.DBStatus;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.SavedView;
import it.niedermann.nextcloud.tables.database.entity.Table;
import com.nextcloud.android.sso.model.ocs.OcsResponse;
import it.niedermann.nextcloud.tables.remote.tablesV1.model.CreateViewRequestV1Dto;
import it.niedermann.nextcloud.tables.remote.tablesV1.model.FetchRowResponseV1Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.TablesV2API;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.ENodeTypeV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.InitV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.ViewV2Dto;
import it.niedermann.nextcloud.tables.repository.sync.mapper.tablesV2.ViewV2Mapper;
import it.niedermann.nextcloud.tables.repository.sync.report.SyncStatusReporter;
import retrofit2.Response;

/// Synchronizes [SavedView]s. [Table]s must be synchronized before.
///
/// If the user has no access to the table of a view, columns and rows of all available views of this table are stored in a
/// table which is not displayed, see [Table#isViewOnly()].
class ViewSyncAdapter extends AbstractSyncAdapter<Account> {

    private static final Logger logger = Logger.getLogger(ViewSyncAdapter.class.getSimpleName());

    private final ViewV2Mapper viewMapper = new ViewV2Mapper();
    private final ViewRowsClient viewRowsClient;
    private final SyncAdapter<Table> columnSyncAdapter;
    private final SyncAdapter<Table> rowSyncAdapter;

    ViewSyncAdapter(@NonNull SyncEnvironment environment, @Nullable SyncStatusReporter reporter) {
        super(environment, reporter);
        this.viewRowsClient = new ViewRowsClient(requestHelper, serverErrorHandler, workExecutor);
        this.columnSyncAdapter = new ColumnSyncAdapter(environment, reporter);
        this.rowSyncAdapter = new RowSyncAdapter(environment, reporter);
    }

    @NonNull
    @Override
    public CompletableFuture<Void> pushLocalCreations(@NonNull Account account, @NonNull Account parentEntity) {
        return pushEach(account, DBStatus.LOCAL_EDITED, view -> view.getRemoteId() == null, view ->
                supplyAsync(() -> Optional.ofNullable(db.getTableDao().getRemoteId(view.getTableId())), db.getSyncReadExecutor())
                        .thenComposeAsync(tableRemoteId -> tableRemoteId.isEmpty()
                                // The table could not be created yet
                                ? CompletableFuture.<Void>completedFuture(null)
                                : create(account, view, tableRemoteId.get()), workExecutor));
    }

    @NonNull
    private CompletableFuture<Void> create(@NonNull Account account, @NonNull SavedView view, long tableRemoteId) {
        return requestHelper.executeTablesV1Request(account, api -> api.createView(tableRemoteId, new CreateViewRequestV1Dto(view.getTitle(), view.getEmoji())))
                .thenComposeAsync(response -> {
                    throwIfFailed(response, "Could not create view " + view.getId());
                    view.setRemoteId(requireNonNull(requireNonNull(response.body()).remoteId()));
                    // All other properties are pushed as update. If this fails, the view must not be created again.
                    return runAsync(() -> db.getSavedViewDao().update(view), db.getSyncWriteExecutor());
                }, workExecutor);
    }

    @NonNull
    @Override
    public CompletableFuture<Void> pushLocalUpdates(@NonNull Account account, @NonNull Account parentEntity) {
        return pushEach(account, DBStatus.LOCAL_EDITED, view -> view.getRemoteId() != null, view -> {
            final long remoteId = requireNonNull(view.getRemoteId());
            return requestHelper.executeTablesV2Request(account, api -> view.isFavorite()
                            ? api.setFavorite(ENodeTypeV2Dto.VIEW.id, remoteId)
                            : api.unsetFavorite(ENodeTypeV2Dto.VIEW.id, remoteId))
                    .thenComposeAsync(v -> view.hasManagePermission()
                            ? requestHelper.executeTablesV1Request(account, api -> api.updateView(remoteId, viewMapper.toUpdateRequest(view)))
                            .thenAcceptAsync(response -> throwIfFailed(response, "Could not update view " + remoteId), workExecutor)
                            : completedFuture(null), workExecutor)
                    .thenRunAsync(() -> {
                        // Might have been edited again in the meantime
                        final var current = db.getSavedViewDao().get(view.getId());
                        if (view.equals(current)) {
                            current.setStatus(DBStatus.VOID);
                            db.getSavedViewDao().update(current);
                        }
                    }, db.getSyncWriteExecutor());
        });
    }

    @NonNull
    @Override
    public CompletableFuture<Void> pushLocalDeletions(@NonNull Account account, @NonNull Account parentEntity) {
        return pushEach(account, DBStatus.LOCAL_DELETED, view -> true, view -> (view.getRemoteId() == null
                ? completedFuture(null)
                : requestHelper.executeTablesV1Request(account, api -> api.deleteView(view.getRemoteId()))
                .thenAcceptAsync(response -> {
                    if (response.code() != 404) {
                        throwIfFailed(response, "Could not delete view " + view.getRemoteId());
                    }
                }, workExecutor))
                .thenRunAsync(() -> db.getSavedViewDao().delete(view), db.getSyncWriteExecutor()));
    }

    @NonNull
    private CompletableFuture<Void> pushEach(@NonNull Account account,
                                             @NonNull DBStatus status,
                                             @NonNull Predicate<SavedView> filter,
                                             @NonNull Function<SavedView, CompletableFuture<Void>> push) {
        return supplyAsync(() -> db.getSavedViewDao().getByStatus(account.getId(), status), db.getSyncReadExecutor())
                .thenComposeAsync(views -> allOf(views.stream()
                        .filter(filter)
                        .map(view -> push.apply(view).handleAsync(provideDebugContext(view), workExecutor))
                        .toArray(CompletableFuture[]::new)), workExecutor);
    }

    @NonNull
    @Override
    public CompletableFuture<Void> pullRemoteChanges(@NonNull Account account, @NonNull Account parentEntity) {
        return requestHelper.executeTablesV2Request(account, TablesV2API::init)
                .thenComposeAsync(response -> {
                    if (response.code() == 404) {
                        logger.info("← Server does not support listing views");
                        return completedFuture(null);
                    }

                    final var views = getViews(response);
                    return supplyAsync(() -> save(account, views), db.getSyncWriteExecutor())
                            .thenComposeAsync(savedViews -> pullContent(account, savedViews), workExecutor)
                            .thenRunAsync(() -> {
                                db.getAccountDao().resetMissingCurrentView(account.getId());
                                db.getAccountDao().guessCurrentTable(account.getId());
                            }, db.getSyncWriteExecutor());
                }, workExecutor);
    }

    @NonNull
    private Collection<ViewV2Dto> getViews(@NonNull Response<OcsResponse<InitV2Dto>> response) {
        throwIfFailed(response, "Could not fetch views");

        final var body = response.body();
        if (body == null || body.ocs() == null || body.ocs().data() == null) {
            throw new IllegalStateException("Response body is null");
        }

        final var init = body.ocs().data();
        final var result = new LinkedHashMap<Long, ViewV2Dto>();
        Stream.concat(
                        Optional.ofNullable(init.tables()).orElseGet(Collections::emptyList).stream()
                                .flatMap(table -> Optional.ofNullable(table.views()).orElseGet(Collections::emptyList).stream()),
                        Optional.ofNullable(init.views()).orElseGet(Collections::emptyList).stream())
                .filter(view -> view.remoteId() != null && view.tableId() != null)
                .forEach(view -> result.putIfAbsent(view.remoteId(), view));
        return result.values();
    }

    @NonNull
    private List<SavedView> save(@NonNull Account account, @NonNull Collection<ViewV2Dto> dtos) {
        return db.runInTransaction(() -> {
            final var existingIds = db.getSavedViewDao().getRemoteAndLocalIds(account.getId());
            final Map<Long, Long> tableIds = new HashMap<>(db.getTableDao().getTableRemoteAndLocalIds(account.getId(), dtos.stream().map(ViewV2Dto::tableId).toList()));
            final var result = new ArrayList<SavedView>();

            for (final var dto : dtos) {
                final var view = viewMapper.toEntity(dto);
                view.setAccountId(account.getId());
                view.setTableId(tableIds.computeIfAbsent(requireNonNull(dto.tableId()), tableRemoteId -> createViewOnlyTable(account, tableRemoteId, view)));

                final var existingId = existingIds.get(view.getRemoteId());
                if (existingId == null) {
                    view.setId(db.getSavedViewDao().insert(view));
                } else {
                    final var existing = db.getSavedViewDao().get(existingId);
                    view.setId(existingId);

                    if (existing.getStatus() != DBStatus.VOID) {
                        // Has been changed after the local changes have been pushed
                        result.add(existing);
                        continue;
                    }

                    // Will be replaced as soon as the rows are fetched
                    view.setRowRemoteIds(view.isShared() ? existing.getRowRemoteIds() : null);
                    db.getSavedViewDao().update(view);
                }
                result.add(view);
            }

            db.getSavedViewDao().deleteExcept(account.getId(), dtos.stream().map(ViewV2Dto::remoteId).toList());
            db.getTableDao().deleteViewOnlyTablesWithoutViews(account.getId());
            return result;
        });
    }

    private long createViewOnlyTable(@NonNull Account account, long tableRemoteId, @NonNull SavedView view) {
        final var table = new Table();
        table.setAccountId(account.getId());
        table.setRemoteId(tableRemoteId);
        table.setTitle(view.getTitle());
        table.setEmoji(view.getEmoji());
        // No permissions at all, because only those of the views are relevant
        table.setShared(true);
        table.setViewOnly(true);
        return db.getTableDao().insert(table);
    }

    @NonNull
    private CompletableFuture<Void> pullContent(@NonNull Account account, @NonNull List<SavedView> views) {
        return supplyAsync(() -> db.getTableDao().getViewOnlyTables(account.getId()), db.getSyncReadExecutor())
                .thenComposeAsync(viewOnlyTables -> allOf(Stream.concat(
                        viewOnlyTables.stream().map(table -> columnSyncAdapter.pullRemoteChanges(account, table)
                                .thenComposeAsync(v -> rowSyncAdapter.pullRemoteChanges(account, table), workExecutor)
                                .handleAsync(provideDebugContext(table), workExecutor)),
                        views.stream()
                                .filter(SavedView::isShared)
                                .filter(view -> viewOnlyTables.stream().noneMatch(table -> table.getId() == view.getTableId()))
                                .map(view -> viewRowsClient.getRows(account, requireNonNull(view.getRemoteId()))
                                        .thenAcceptAsync(rows -> db.getSavedViewDao().updateRowRemoteIds(view.getId(), rows.stream()
                                                .map(FetchRowResponseV1Dto::remoteId)
                                                .toList()), db.getSyncWriteExecutor())
                                        .handleAsync(provideDebugContext(view), workExecutor))
                ).toArray(CompletableFuture[]::new)), workExecutor);
    }

    private void throwIfFailed(@NonNull Response<?> response, @NonNull String message) {
        if (!response.isSuccessful()) {
            serverErrorHandler.responseToException(response, message, false).ifPresent(this::throwError);
        }
    }
}
