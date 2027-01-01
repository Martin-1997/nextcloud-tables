package it.niedermann.nextcloud.tables.database.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.MapColumn;
import androidx.room.Query;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import it.niedermann.nextcloud.tables.database.DBStatus;
import it.niedermann.nextcloud.tables.database.entity.SavedView;

@Dao
public interface SavedViewDao extends GenericDao<SavedView> {

    @Query("""
            SELECT v.*
            FROM SavedView v
            WHERE v.id = :id
            """)
    SavedView get(long id);

    @Query("""
            SELECT v.*
            FROM SavedView v
            WHERE v.id = :id
            AND v.status IS NOT 'LOCAL_DELETED'
            """)
    LiveData<SavedView> getNotDeleted$(long id);

    @Query("""
            SELECT v.*
            FROM SavedView v
            WHERE v.accountId = :accountId
            AND v.status IS NOT 'LOCAL_DELETED'
            ORDER BY v.title COLLATE NOCASE
            """)
    LiveData<List<SavedView>> getAllNotDeleted$(long accountId);

    @Query("""
            SELECT v.*
            FROM SavedView v
            WHERE v.tableId = :tableId
            """)
    List<SavedView> getByTable(long tableId);

    @Query("""
            SELECT v.*
            FROM SavedView v
            WHERE v.accountId = :accountId
            AND v.status IS :status
            """)
    List<SavedView> getByStatus(long accountId, DBStatus status);

    @Query("""
            SELECT v.remoteId, v.id
            FROM SavedView v
            WHERE v.accountId = :accountId
            AND v.remoteId IS NOT NULL
            """)
    Map<
            @MapColumn(columnName = "remoteId") Long,
            @MapColumn(columnName = "id") Long> getRemoteAndLocalIds(long accountId);

    @Query("""
            UPDATE SavedView
            SET rowRemoteIds = :rowRemoteIds
            WHERE id = :id
            """)
    void updateRowRemoteIds(long id, List<Long> rowRemoteIds);

    /// Keeps everything that has not been pushed yet. `NULL NOT IN ()` is true if the server does not have any entries.
    @Query("""
            DELETE FROM SavedView
            WHERE accountId = :accountId
            AND remoteId IS NOT NULL
            AND remoteId NOT IN (:remoteIds)
            """)
    void deleteExcept(long accountId, Collection<Long> remoteIds);
}
