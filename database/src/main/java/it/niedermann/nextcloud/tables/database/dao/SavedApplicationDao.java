package it.niedermann.nextcloud.tables.database.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.MapColumn;
import androidx.room.Query;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import it.niedermann.nextcloud.tables.database.entity.SavedApplication;

@Dao
public interface SavedApplicationDao extends GenericDao<SavedApplication> {

    @Query("""
            SELECT a.*
            FROM SavedApplication a
            WHERE a.accountId = :accountId
            ORDER BY a.name COLLATE NOCASE
            """)
    List<SavedApplication> getAll(long accountId);

    @Query("""
            SELECT a.*
            FROM SavedApplication a
            WHERE a.accountId = :accountId
            ORDER BY a.name COLLATE NOCASE
            """)
    LiveData<List<SavedApplication>> getAll$(long accountId);

    @Query("""
            SELECT a.*
            FROM SavedApplication a
            WHERE a.id = :id
            """)
    LiveData<SavedApplication> get$(long id);

    @Query("""
            SELECT a.remoteId, a.id
            FROM SavedApplication a
            WHERE a.accountId = :accountId
            AND a.remoteId IS NOT NULL
            """)
    Map<
            @MapColumn(columnName = "remoteId") Long,
            @MapColumn(columnName = "id") Long> getRemoteAndLocalIds(long accountId);

    @Query("""
            DELETE FROM SavedApplication
            WHERE accountId = :accountId
            AND remoteId NOT IN (:remoteIds)
            """)
    void deleteExcept(long accountId, Collection<Long> remoteIds);
}
