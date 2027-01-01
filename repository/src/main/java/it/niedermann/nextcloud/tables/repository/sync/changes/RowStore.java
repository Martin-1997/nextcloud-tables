package it.niedermann.nextcloud.tables.repository.sync.changes;

import static java.util.stream.Collectors.toMap;
import static java.util.stream.Collectors.toUnmodifiableSet;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.WorkerThread;

import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonParser;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import it.niedermann.nextcloud.tables.database.DBStatus;
import it.niedermann.nextcloud.tables.database.TablesDatabase;
import it.niedermann.nextcloud.tables.database.entity.DataSelectionOptionCrossRef;
import it.niedermann.nextcloud.tables.database.entity.DataUserGroupCrossRef;
import it.niedermann.nextcloud.tables.database.entity.LocalChange;
import it.niedermann.nextcloud.tables.database.entity.Row;
import it.niedermann.nextcloud.tables.database.model.EDataType;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.database.model.FullData;
import it.niedermann.nextcloud.tables.database.model.FullRow;
import it.niedermann.nextcloud.tables.database.model.TablesVersion;

/// Reads and writes rows including all their cells and keeps track of [LocalChange]s.
///
/// Each method is executed in one database transaction. This is essential, because the user can edit
/// a row at any time while a synchronization is running.
@WorkerThread
public class RowStore {

    private final TablesDatabase db;
    private final CellValueComparator comparator = new CellValueComparator();

    public RowStore(@NonNull TablesDatabase db) {
        this.db = db;
    }

    // region User interaction

    /// Persists a row which does not yet exist on the server including all of its cells. Both must happen at once, otherwise
    /// a synchronization running at the same time could push an incomplete row.
    public void createLocalRow(@NonNull Row row, @NonNull Collection<FullData> fullDataSet) {
        db.runInTransaction(() -> {
            row.setStatus(DBStatus.LOCAL_EDITED);
            row.setId(db.getRowDao().insert(row));

            for (final var fullData : fullDataSet) {
                fullData.getData().setRowId(row.getId());
                writeData(row.getAccountId(), fullData);
            }
        });
    }

    /// Persists only those cells of `fullDataSet` that differ from the stored ones and remembers their previous values.
    public void saveLocalEdits(@NonNull Row row,
                               @NonNull Collection<FullData> fullDataSet,
                               @Nullable TablesVersion tablesVersion) {
        final var version = versionOrDefault(tablesVersion);

        db.runInTransaction(() -> {
            if (db.getRowDao().get(row.getId()) == null) {
                throw new IllegalStateException("Row " + row.getId() + " does not exist anymore.");
            }

            final var storedData = db.getDataDao().getColumnIdAndFullData(row.getId());
            var changed = false;

            for (final var fullData : fullDataSet) {
                final var columnId = fullData.getData().getColumnId();
                final var dataType = fullData.getDataType();
                final var before = comparator.toComparable(storedData.get(columnId), dataType, version);
                final var after = comparator.toComparable(fullData, dataType, version);

                if (Objects.equals(before, after)) {
                    continue;
                }

                changed = true;
                fullData.getData().setRowId(row.getId());
                writeData(row.getAccountId(), fullData);
                trackChange(row.getId(), columnId, before);
            }

            if (changed) {
                db.getRowDao().updateStatusIfNotDeleted(row.getId(), DBStatus.LOCAL_EDITED);
                db.getDataDao().deleteRowIfEmpty(row.getId());
            }
        });
    }

    private void trackChange(long rowId, long columnId, @Nullable String before) {
        final var existing = db.getLocalChangeDao().get(rowId, columnId);

        if (existing == null) {
            db.getLocalChangeDao().insert(new LocalChange(rowId, columnId, before));

        } else {
            // Keep the original base. Even if the user reverted the change, the former value might currently get pushed.
            existing.setRevision(existing.getRevision() + 1);
            db.getLocalChangeDao().update(existing);
        }
    }

    @NonNull
    public FullData getServerValue(long accountId,
                                   @NonNull LocalChange localChange,
                                   @NonNull FullColumn fullColumn,
                                   @Nullable TablesVersion tablesVersion) {
        return comparator.toFullData(accountId, parse(localChange.getServerValue()), fullColumn, versionOrDefault(tablesVersion));
    }

    /// Resolves a conflict: The local value will overwrite the value on the server with the next synchronization.
    public void keepLocalValue(long accountId,
                               @NonNull LocalChange localChange,
                               @NonNull FullColumn fullColumn,
                               @Nullable TablesVersion tablesVersion) {
        final var version = versionOrDefault(tablesVersion);

        db.runInTransaction(() -> {
            final var current = db.getLocalChangeDao().get(localChange.getRowId(), localChange.getColumnId());

            if (!isSameConflict(localChange, current)) {
                return;
            }

            current.setBaseValue(comparator.toComparable(accountId, parse(current.getServerValue()), fullColumn, version));
            current.setBaseKnown(true);
            current.setConflict(false);
            current.setServerValue(null);
            db.getLocalChangeDao().update(current);
            db.getRowDao().updateStatusIfNotDeleted(current.getRowId(), DBStatus.LOCAL_EDITED);
        });
    }

    /// Resolves a conflict: The local value will be replaced by the value from the server.
    public void useServerValue(long accountId,
                               @NonNull LocalChange localChange,
                               @NonNull FullColumn fullColumn,
                               @Nullable TablesVersion tablesVersion) {
        final var version = versionOrDefault(tablesVersion);

        db.runInTransaction(() -> {
            final var current = db.getLocalChangeDao().get(localChange.getRowId(), localChange.getColumnId());

            if (!isSameConflict(localChange, current)) {
                return;
            }

            final var fullData = comparator.toFullData(accountId, parse(current.getServerValue()), fullColumn, version);
            fullData.getData().setRowId(current.getRowId());
            writeData(accountId, fullData);
            db.getLocalChangeDao().delete(current);
            db.getDataDao().deleteRowIfEmpty(current.getRowId());
            updateRowStatus(current.getRowId());
        });
    }

    /// The user must only decide about what has been displayed. If something changed in the meantime, we have to ask again.
    private boolean isSameConflict(@NonNull LocalChange displayed, @Nullable LocalChange current) {
        return current != null
                && current.isConflict()
                && current.getRevision() == displayed.getRevision()
                && Objects.equals(current.getServerValue(), displayed.getServerValue());
    }

    /// The row has been deleted on the server, but the user wants to keep it: It will be created again.
    public void restoreDeletedRow(long rowId) {
        db.runInTransaction(() -> {
            if (isDeletedOnServer(rowId)) {
                db.getLocalChangeDao().deleteByRow(rowId);
                db.getRowDao().updateRemoteId(rowId, null);
                db.getRowDao().updateStatusIfNotDeleted(rowId, DBStatus.LOCAL_EDITED);
            }
        });
    }

    /// The row has been deleted on the server and the user agrees.
    public void discardDeletedRow(long rowId) {
        db.runInTransaction(() -> {
            if (isDeletedOnServer(rowId)) {
                db.getRowDao().delete(rowId);
            }
        });
    }

    private boolean isDeletedOnServer(long rowId) {
        return db.getLocalChangeDao().getByRow(rowId).stream().anyMatch(LocalChange::isRowDeletedOnServer);
    }

    // endregion

    // region Push

    /// @return the current state of a row that does not yet exist on the server
    @Nullable
    public Creation prepareCreation(long rowId, @NonNull TablesVersion version) {
        return db.runInTransaction(() -> {
            final var fullRow = db.getRowDao().getFullRow(rowId);

            if (fullRow == null || fullRow.getRow().getRemoteId() != null) {
                return null;
            }

            final var localData = byColumnId(fullRow);
            final var cells = db.getLocalChangeDao().getByRow(rowId).stream()
                    .map(change -> toPushedCell(change, localData.get(change.getColumnId()), version))
                    .toList();

            return new Creation(fullRow, cells);
        });
    }

    public void creationSucceeded(long rowId, @Nullable Long remoteId, @NonNull Creation creation) {
        db.runInTransaction(() -> {
            db.getRowDao().updateRemoteId(rowId, remoteId);
            cellsPushed(rowId, creation.cells());
        });
    }

    /// Compares all [LocalChange]s of a row with the current values on the server and stores conflicts.
    ///
    /// @param serverValues remote IDs of [it.niedermann.nextcloud.tables.database.entity.Column]s and raw values
    /// @param columns      local IDs and [FullColumn]s
    /// @return cells that can be pushed without overwriting a change someone else made
    @NonNull
    public List<PushedCell> prepareUpdate(long accountId,
                                          long rowId,
                                          @NonNull Map<Long, JsonElement> serverValues,
                                          @NonNull Map<Long, FullColumn> columns,
                                          @NonNull TablesVersion version) {
        return db.runInTransaction(() -> {
            final var fullRow = db.getRowDao().getFullRow(rowId);

            if (fullRow == null) {
                return List.<PushedCell>of();
            }

            final var localData = byColumnId(fullRow);

            return db.getLocalChangeDao().getByRow(rowId).stream()
                    .map(change -> prepareCell(accountId, change, localData.get(change.getColumnId()), serverValues, columns.get(change.getColumnId()), version))
                    .flatMap(Optional::stream)
                    .toList();
        });
    }

    @NonNull
    private Optional<PushedCell> prepareCell(long accountId,
                                             @NonNull LocalChange change,
                                             @Nullable FullData local,
                                             @NonNull Map<Long, JsonElement> serverValues,
                                             @Nullable FullColumn fullColumn,
                                             @NonNull TablesVersion version) {
        if (fullColumn == null || fullColumn.getColumn().getRemoteId() == null) {
            // Column has been deleted or is not yet known to the server
            return Optional.empty();
        }

        final var dataType = fullColumn.getColumn().getDataType();

        if (dataType == EDataType.UNKNOWN) {
            // We don't know how to write those values properly, the next pull will restore the value of the server.
            db.getLocalChangeDao().delete(change);
            return Optional.empty();
        }

        final var serverValue = serverValues.get(fullColumn.getColumn().getRemoteId());
        final var localComparable = comparator.toComparable(local, dataType, version);
        final var serverComparable = comparator.toComparable(accountId, serverValue, fullColumn, version);

        // The row is obviously there. It might have been restored from the trash.
        change.setRowDeletedOnServer(false);

        return switch (CellDecision.decide(change.isBaseKnown(), change.getBaseValue(), localComparable, serverComparable)) {
            case ALREADY_ON_SERVER -> {
                db.getLocalChangeDao().delete(change);
                yield Optional.empty();
            }
            case CONFLICT -> {
                change.setConflict(true);
                change.setServerValue(serverValue == null ? null : serverValue.toString());
                db.getLocalChangeDao().update(change);
                yield Optional.empty();
            }
            case PUSH -> {
                change.setConflict(false);
                change.setServerValue(null);
                db.getLocalChangeDao().update(change);

                final var toPush = local == null ? new FullData(dataType) : local;
                yield Optional.of(new PushedCell(
                        change.getColumnId(),
                        fullColumn.getColumn().getRemoteId(),
                        change.getRevision(),
                        localComparable,
                        comparator.toRemoteValue(toPush, dataType, version)));
            }
        };
    }

    public void updateSucceeded(long rowId, @NonNull Collection<PushedCell> cells) {
        db.runInTransaction(() -> cellsPushed(rowId, cells));
    }

    private void cellsPushed(long rowId, @NonNull Collection<PushedCell> cells) {
        for (final var cell : cells) {
            final var change = db.getLocalChangeDao().get(rowId, cell.columnId());

            if (change == null) {
                continue;
            }

            if (change.getRevision() == cell.revision()) {
                db.getLocalChangeDao().delete(change);

            } else {
                // Edited again while the push was running: The new value is now based on what we just pushed.
                change.setBaseValue(cell.comparable());
                change.setBaseKnown(true);
                db.getLocalChangeDao().update(change);
            }
        }

        updateRowStatus(rowId);
    }

    public void rowDeletedOnServer(long rowId) {
        db.runInTransaction(() -> {
            if (db.getLocalChangeDao().getByRow(rowId).isEmpty()) {
                db.getRowDao().delete(rowId);
            } else {
                db.getLocalChangeDao().setRowDeletedOnServer(rowId, true);
            }
        });
    }

    // endregion

    // region Pull

    /// Persists a row as sent by the server, but leaves cells having a [LocalChange] untouched.
    ///
    /// @return local ID of the row
    public long saveServerRow(@NonNull FullRow fullRow) {
        return db.runInTransaction(() -> {
            final var row = fullRow.getRow();
            final var existingId = db.getRowDao().getRowId(row.getTableId(), Objects.requireNonNull(row.getRemoteId()));

            if (existingId == null) {
                row.setId(db.getRowDao().insert(row));

            } else {
                row.setId(existingId);

                final var existing = db.getRowDao().get(existingId);
                final var hasLocalChanges = !db.getLocalChangeDao().getByRow(existingId).isEmpty();

                if (existing.getStatus() == DBStatus.LOCAL_DELETED || hasLocalChanges) {
                    row.setStatus(existing.getStatus());
                }

                db.getRowDao().update(row);
                db.getLocalChangeDao().setRowDeletedOnServer(existingId, false);
            }

            final var locallyChangedColumnIds = db.getLocalChangeDao().getByRow(row.getId()).stream()
                    .map(LocalChange::getColumnId)
                    .collect(toUnmodifiableSet());

            final var sentColumnIds = fullRow.getFullData().stream()
                    .map(fullData -> fullData.getData().getColumnId())
                    .collect(toUnmodifiableSet());

            for (final var fullData : fullRow.getFullData()) {
                if (!locallyChangedColumnIds.contains(fullData.getData().getColumnId())) {
                    fullData.getData().setRowId(row.getId());
                    writeData(row.getAccountId(), fullData);
                }
            }

            // The server omits cells without a value
            for (final var columnId : db.getDataDao().getColumnIdAndFullData(row.getId()).keySet()) {
                if (!sentColumnIds.contains(columnId) && !locallyChangedColumnIds.contains(columnId)) {
                    db.getDataDao().delete(row.getId(), columnId);
                }
            }

            return row.getId();
        });
    }

    /// @param fetchedRowIds local IDs of all rows that still exist on the server
    public void removeRowsMissingOnServer(@NonNull Collection<Long> knownRowIds,
                                          @NonNull Collection<Long> fetchedRowIds) {
        for (final var rowId : knownRowIds) {
            if (!fetchedRowIds.contains(rowId)) {
                rowDeletedOnServer(rowId);
            }
        }
    }

    // endregion

    /// Inserts or updates a cell including everything that depends on it. [Row] and column must already be set.
    private void writeData(long accountId, @NonNull FullData fullData) {
        final var data = fullData.getData();
        final var dataType = fullData.getDataType();

        // Link values and data reference each other, the reference is set after both exist.
        data.getValue().setLinkValueRef(null);

        final var existingId = db.getDataDao().getDataId(data.getRowId(), data.getColumnId());

        if (existingId == null) {
            data.setId(0L);
            data.setId(db.getDataDao().insert(data));
        } else {
            data.setId(existingId);
            db.getDataDao().update(data);
        }

        if (dataType.hasLinkValue()) {
            writeLinkValue(accountId, fullData);
        }

        if (dataType.hasSelectionOptions()) {
            writeSelectionOptions(fullData);
        }

        if (dataType.hasUserGroups()) {
            writeUserGroups(fullData);
        }
    }

    private void writeLinkValue(long accountId, @NonNull FullData fullData) {
        final var dataId = fullData.getData().getId();
        final var linkValueWithProviderId = fullData.getLinkValueWithProviderRemoteId();

        if (linkValueWithProviderId == null) {
            db.getLinkValueDao().delete(dataId);
            return;
        }

        final var linkValue = linkValueWithProviderId.getLinkValue();
        linkValue.setDataId(dataId);
        linkValue.setProviderId(db.getSearchProviderDao().getSearchProviderId(accountId, linkValueWithProviderId.getProviderId()));
        db.getLinkValueDao().upsertLinkValueAndUpdateData(linkValue);
        fullData.getData().getValue().setLinkValueRef(dataId);
    }

    private void writeSelectionOptions(@NonNull FullData fullData) {
        final var dataId = fullData.getData().getId();
        final var dao = db.getDataSelectionOptionCrossRefDao();
        final var stored = dao.getCrossRefs(dataId);
        final var target = fullData.getSelectionOptions().stream()
                .map(option -> new DataSelectionOptionCrossRef(dataId, option.getId()))
                .collect(toUnmodifiableSet());

        target.stream().filter(crossRef -> !stored.contains(crossRef)).forEach(crossRef -> dao.insert(crossRef));
        stored.stream().filter(crossRef -> !target.contains(crossRef)).forEach(crossRef -> dao.delete(crossRef));
    }

    private void writeUserGroups(@NonNull FullData fullData) {
        final var dataId = fullData.getData().getId();
        final var dao = db.getDataUserGroupCrossRefDao();
        final var stored = dao.getCrossRefs(dataId);

        fullData.getUserGroups().forEach(userGroup -> userGroup.setId(db.getUserGroupDao().upsertAndGetId(userGroup)));

        final var target = fullData.getUserGroups().stream()
                .map(userGroup -> new DataUserGroupCrossRef(dataId, userGroup.getId()))
                .collect(toUnmodifiableSet());

        target.stream().filter(crossRef -> !stored.contains(crossRef)).forEach(crossRef -> dao.insert(crossRef));
        stored.stream().filter(crossRef -> !target.contains(crossRef)).forEach(crossRef -> dao.delete(crossRef));
    }

    private void updateRowStatus(long rowId) {
        db.getRowDao().updateStatusIfNotDeleted(rowId, db.getLocalChangeDao().getByRow(rowId).isEmpty()
                ? DBStatus.VOID
                : DBStatus.LOCAL_EDITED);
    }

    @NonNull
    private PushedCell toPushedCell(@NonNull LocalChange change,
                                    @Nullable FullData local,
                                    @NonNull TablesVersion version) {
        return new PushedCell(
                change.getColumnId(),
                local == null ? 0L : local.getData().getRemoteColumnId(),
                change.getRevision(),
                local == null ? null : comparator.toComparable(local, local.getDataType(), version),
                JsonNull.INSTANCE);
    }

    @NonNull
    private Map<Long, FullData> byColumnId(@NonNull FullRow fullRow) {
        return fullRow.getFullData().stream().collect(toMap(
                fullData -> fullData.getData().getColumnId(),
                fullData -> fullData,
                (first, second) -> first,
                HashMap::new));
    }

    @Nullable
    private JsonElement parse(@Nullable String json) {
        return json == null ? null : JsonParser.parseString(json);
    }

    /// The version is unknown until the first synchronization. It only matters for parsing values of outdated servers.
    @NonNull
    private TablesVersion versionOrDefault(@Nullable TablesVersion version) {
        return version == null ? TablesVersion.V_0_8_0 : version;
    }

    /// @param cells changes that are contained in `fullRow`
    public record Creation(@NonNull FullRow fullRow, @NonNull List<PushedCell> cells) {
    }

    /// @param comparable  see [CellValueComparator]
    /// @param remoteValue value to send to the server
    public record PushedCell(long columnId,
                             long columnRemoteId,
                             long revision,
                             @Nullable String comparable,
                             @NonNull JsonElement remoteValue) {
    }
}
