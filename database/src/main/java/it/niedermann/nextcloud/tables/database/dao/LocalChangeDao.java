package it.niedermann.nextcloud.tables.database.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Query;

import java.util.List;

import it.niedermann.nextcloud.tables.database.entity.LocalChange;

@Dao
public interface LocalChangeDao extends GenericDao<LocalChange> {

    @Query("""
            SELECT lc.*
            FROM LocalChange lc
            WHERE lc.rowId = :rowId
            """)
    List<LocalChange> getByRow(long rowId);

    @Query("""
            SELECT lc.*
            FROM LocalChange lc
            WHERE lc.rowId = :rowId
            AND lc.columnId = :columnId
            """)
    LocalChange get(long rowId, long columnId);

    /// @return everything in the given table the user has to decide about
    @Query("""
            SELECT lc.*
            FROM LocalChange lc
            INNER JOIN `Row` r
            ON r.id = lc.rowId
            WHERE r.tableId = :tableId
            AND r.status IS NOT 'LOCAL_DELETED'
            AND (lc.conflict = 1 OR lc.rowDeletedOnServer = 1)
            ORDER BY lc.rowId, lc.columnId
            """)
    LiveData<List<LocalChange>> getUnresolved$(long tableId);

    @Query("""
            UPDATE LocalChange
            SET rowDeletedOnServer = :deleted
            WHERE rowId = :rowId
            """)
    void setRowDeletedOnServer(long rowId, boolean deleted);

    @Query("""
            DELETE FROM LocalChange
            WHERE rowId = :rowId
            """)
    void deleteByRow(long rowId);
}
