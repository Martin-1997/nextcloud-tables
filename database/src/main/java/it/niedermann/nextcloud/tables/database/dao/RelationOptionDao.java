package it.niedermann.nextcloud.tables.database.dao;

import androidx.annotation.NonNull;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Transaction;

import java.util.List;

import it.niedermann.nextcloud.tables.database.entity.RelationOption;

@Dao
public interface RelationOptionDao {

    @Query("SELECT * FROM RelationOption WHERE columnId = :columnId ORDER BY rowRemoteId")
    List<RelationOption> getByColumn(long columnId);

    @Insert
    void insert(@NonNull List<RelationOption> options);

    @Query("DELETE FROM RelationOption WHERE columnId = :columnId")
    void deleteByColumn(long columnId);

    /// Does not write anything if nothing changed to avoid needless updates of the UI
    @Transaction
    default void replace(long columnId, @NonNull List<RelationOption> options) {
        if (!getByColumn(columnId).equals(options)) {
            deleteByColumn(columnId);
            insert(options);
        }
    }
}
