package it.niedermann.nextcloud.tables.database.dao;

import androidx.room.Dao;
import androidx.room.Query;
import androidx.room.Upsert;

import java.util.Collection;

import it.niedermann.nextcloud.tables.database.entity.DefaultValueUserGroupCrossRef;

@Dao
public interface DefaultValueUserGroupCrossRefDao {

    @Upsert
    void upsert(DefaultValueUserGroupCrossRef entity);

    @Query("""
            DELETE FROM DefaultValueUserGroupCrossRef
            WHERE columnId = :columnId
            AND userGroupId NOT IN (:userGroupIds)
            """)
    void deleteExcept(long columnId, Collection<Long> userGroupIds);
}
