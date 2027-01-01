package it.niedermann.nextcloud.tables.database.dao;

import androidx.annotation.NonNull;
import androidx.room.Dao;
import androidx.room.Query;
import androidx.room.Transaction;

import it.niedermann.nextcloud.tables.database.entity.UserGroup;
import it.niedermann.nextcloud.tables.database.model.EUserGroupType;

@Dao
public interface UserGroupDao extends GenericDao<UserGroup> {

    @Transaction
    @Query("""
            SELECT EXISTS(
                SELECT u.id
                FROM UserGroup u
                WHERE u.accountId = :accountId 
                AND u.remoteId = :remoteId 
                LIMIT 1
            )
            """)
    boolean exists(long accountId, String remoteId);

    @Query("""
            SELECT u.id
            FROM UserGroup u
            WHERE u.accountId = :accountId
            AND u.remoteId = :remoteId
            AND u.type = :type
            """)
    Long getId(long accountId, String remoteId, EUserGroupType type);

    @Query("""
            UPDATE UserGroup
            SET displayName = :displayName
            WHERE id = :id
            """)
    void updateDisplayName(long id, String displayName);

    @Transaction
    default Long upsertAndGetId(@NonNull UserGroup userGroup) {
        final var id = getId(userGroup.getAccountId(), userGroup.getRemoteId(), userGroup.getType());

        if (id == null) {
            userGroup.setId(0L);
            return insert(userGroup);
        }

        // Not all sources know the display name
        if (userGroup.getDisplayName() != null) {
            updateDisplayName(id, userGroup.getDisplayName());
        }

        return id;
    }
}
