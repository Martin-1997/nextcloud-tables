package it.niedermann.nextcloud.tables.database.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.MapColumn;
import androidx.room.Query;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import it.niedermann.nextcloud.tables.database.entity.TablesApplication;

@Dao
public interface TablesApplicationDao extends GenericDao<TablesApplication> {

    @Query("""
            SELECT a.*
            FROM TablesApplication a
            WHERE a.accountId = :accountId
            ORDER BY a.name COLLATE NOCASE
            """)
    List<TablesApplication> getAll(long accountId);

    @Query("""
            SELECT a.*
            FROM TablesApplication a
            WHERE a.accountId = :accountId
            ORDER BY a.name COLLATE NOCASE
            """)
    LiveData<List<TablesApplication>> getAll$(long accountId);

    @Query("""
            SELECT a.*
            FROM TablesApplication a
            WHERE a.id = :id
            """)
    LiveData<TablesApplication> get$(long id);

    @Query("""
            SELECT a.remoteId, a.id
            FROM TablesApplication a
            WHERE a.accountId = :accountId
            AND a.remoteId IS NOT NULL
            """)
    Map<
            @MapColumn(columnName = "remoteId") Long,
            @MapColumn(columnName = "id") Long> getRemoteAndLocalIds(long accountId);

    @Query("""
            DELETE FROM TablesApplication
            WHERE accountId = :accountId
            AND remoteId NOT IN (:remoteIds)
            """)
    void deleteExcept(long accountId, Collection<Long> remoteIds);
}
