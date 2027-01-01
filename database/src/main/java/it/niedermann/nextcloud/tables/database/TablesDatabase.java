package it.niedermann.nextcloud.tables.database;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.VisibleForTesting;
import androidx.room.AutoMigration;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.TypeConverters;

import java.util.concurrent.ExecutorService;

import it.niedermann.nextcloud.tables.database.converter.ApplicationNodesConverter;
import it.niedermann.nextcloud.tables.database.converter.DBStatusConverter;
import it.niedermann.nextcloud.tables.database.converter.EDataTypeConverter;
import it.niedermann.nextcloud.tables.database.converter.InstantConverter;
import it.niedermann.nextcloud.tables.database.converter.JsonElementConverter;
import it.niedermann.nextcloud.tables.database.converter.LocalDateConverter;
import it.niedermann.nextcloud.tables.database.converter.LocalTimeConverter;
import it.niedermann.nextcloud.tables.database.converter.LongListConverter;
import it.niedermann.nextcloud.tables.database.converter.SortRulesConverter;
import it.niedermann.nextcloud.tables.database.converter.UriConverter;
import it.niedermann.nextcloud.tables.database.converter.UserGroupTypeConverter;
import it.niedermann.nextcloud.tables.database.converter.VersionConverter;
import it.niedermann.nextcloud.tables.database.converter.ViewColumnsConverter;
import it.niedermann.nextcloud.tables.database.dao.AccountDao;
import it.niedermann.nextcloud.tables.database.dao.ColumnDao;
import it.niedermann.nextcloud.tables.database.dao.DataDao;
import it.niedermann.nextcloud.tables.database.dao.DataSelectionOptionCrossRefDao;
import it.niedermann.nextcloud.tables.database.dao.DataUserGroupCrossRefDao;
import it.niedermann.nextcloud.tables.database.dao.DefaultValueSelectionOptionCrossRefDao;
import it.niedermann.nextcloud.tables.database.dao.DefaultValueUserGroupCrossRefDao;
import it.niedermann.nextcloud.tables.database.dao.LinkValueDao;
import it.niedermann.nextcloud.tables.database.dao.LocalChangeDao;
import it.niedermann.nextcloud.tables.database.dao.RelationOptionDao;
import it.niedermann.nextcloud.tables.database.dao.RowDao;
import it.niedermann.nextcloud.tables.database.dao.SavedViewDao;
import it.niedermann.nextcloud.tables.database.dao.TablesApplicationDao;
import it.niedermann.nextcloud.tables.database.dao.SearchProviderDao;
import it.niedermann.nextcloud.tables.database.dao.SelectionOptionDao;
import it.niedermann.nextcloud.tables.database.dao.TableDao;
import it.niedermann.nextcloud.tables.database.dao.UserGroupDao;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.Column;
import it.niedermann.nextcloud.tables.database.entity.Data;
import it.niedermann.nextcloud.tables.database.entity.DataSelectionOptionCrossRef;
import it.niedermann.nextcloud.tables.database.entity.DataUserGroupCrossRef;
import it.niedermann.nextcloud.tables.database.entity.DefaultValueSelectionOptionCrossRef;
import it.niedermann.nextcloud.tables.database.entity.DefaultValueUserGroupCrossRef;
import it.niedermann.nextcloud.tables.database.entity.LinkValue;
import it.niedermann.nextcloud.tables.database.entity.LocalChange;
import it.niedermann.nextcloud.tables.database.entity.RelationOption;
import it.niedermann.nextcloud.tables.database.entity.Row;
import it.niedermann.nextcloud.tables.database.entity.SavedView;
import it.niedermann.nextcloud.tables.database.entity.TablesApplication;
import it.niedermann.nextcloud.tables.database.entity.SearchProvider;
import it.niedermann.nextcloud.tables.database.entity.SelectionOption;
import it.niedermann.nextcloud.tables.database.entity.Table;
import it.niedermann.nextcloud.tables.database.entity.TextAllowedPattern;
import it.niedermann.nextcloud.tables.database.entity.UserGroup;
import it.niedermann.nextcloud.tables.database.migration.Migration_12_13;
import it.niedermann.nextcloud.tables.database.migration.Migration_1_2;
import it.niedermann.nextcloud.tables.database.migration.Migration_2_3;
import it.niedermann.nextcloud.tables.database.migration.Migration_3_4;
import it.niedermann.nextcloud.tables.database.migration.Migration_4_5;
import it.niedermann.nextcloud.tables.database.migration.Migration_5_6;
import it.niedermann.nextcloud.tables.database.migration.Migration_6_7;
import it.niedermann.nextcloud.tables.shared.SharedExecutors;

@Database(
        entities = {
                Account.class,
                Table.class,
                Column.class,
                Row.class,
                Data.class,
                SelectionOption.class,
                UserGroup.class,
                DataSelectionOptionCrossRef.class,
                DataUserGroupCrossRef.class,
                DefaultValueSelectionOptionCrossRef.class,
                DefaultValueUserGroupCrossRef.class,
                SearchProvider.class,
                TextAllowedPattern.class,
                LinkValue.class,
                LocalChange.class,
                RelationOption.class,
                SavedView.class,
                TablesApplication.class,
        },
        autoMigrations = {
                @AutoMigration(from = 3, to = 4, spec = Migration_3_4.class),
                @AutoMigration(from = 4, to = 5, spec = Migration_4_5.class),
                @AutoMigration(from = 6, to = 7, spec = Migration_6_7.class),
                @AutoMigration(from = 7, to = 8),
                @AutoMigration(from = 8, to = 9),
                @AutoMigration(from = 9, to = 10),
                @AutoMigration(from = 10, to = 11),
                @AutoMigration(from = 11, to = 12),
                @AutoMigration(from = 12, to = 13, spec = Migration_12_13.class),
                @AutoMigration(from = 13, to = 14),
        },
        version = 14
)
@TypeConverters({
        DBStatusConverter.class,
        InstantConverter.class,
        LocalDateConverter.class,
        LocalTimeConverter.class,
        JsonElementConverter.class,
        LongListConverter.class,
        ApplicationNodesConverter.class,
        SortRulesConverter.class,
        ViewColumnsConverter.class,
        VersionConverter.class,
        UserGroupTypeConverter.class,
        EDataTypeConverter.class,
        UriConverter.class,
})
public abstract class TablesDatabase extends RoomDatabase {

    private static final String DB_NAME = "nextcloud-tables.sqlite";

    private final ExecutorService readHighPriorityExecutor;
    private final ExecutorService writeHighPriorityExecutor;
    private final ExecutorService readLowPriorityExecutor;
    private final ExecutorService writeLowPriorityExecutor;

    private static volatile TablesDatabase instance;

    public TablesDatabase() {
        this(
                SharedExecutors.getIoDbReadHighPriority(),
                SharedExecutors.getIoDbWriteHighPriority(),
                SharedExecutors.getIoDbReadLowPriority(),
                SharedExecutors.getIoDbWriteLowPriority()
        );
    }

    private TablesDatabase(
            @NonNull ExecutorService readHighPriorityExecutor,
            @NonNull ExecutorService writeHighPriorityExecutor,
            @NonNull ExecutorService readLowPriorityExecutor,
            @NonNull ExecutorService writeLowPriorityExecutor
    ) {
        this.readHighPriorityExecutor = readHighPriorityExecutor;
        this.writeHighPriorityExecutor = writeHighPriorityExecutor;
        this.readLowPriorityExecutor = readLowPriorityExecutor;
        this.writeLowPriorityExecutor = writeLowPriorityExecutor;
    }

    public static TablesDatabase getInstance(@NonNull Context context) {
        if (instance == null) {
            synchronized (TablesDatabase.class) {
                if (instance == null) {
                    instance = create(context.getApplicationContext(), DB_NAME);
                }
            }
        }
        return instance;
    }

    @VisibleForTesting
    static TablesDatabase create(@NonNull final Context context, @NonNull final String name) {
        return Room.databaseBuilder(context, TablesDatabase.class, name)
                .addMigrations(
                        new Migration_1_2(),
                        new Migration_2_3(),
                        new Migration_5_6()
                )
                // Deliberately no fallback for upgrades: Changes which are not synchronized yet must never be deleted
                .fallbackToDestructiveMigrationOnDowngrade(true)
                .build();
    }

    public ExecutorService getSyncReadExecutor() {
        return readLowPriorityExecutor;
    }

    public ExecutorService getSyncWriteExecutor() {
        return writeLowPriorityExecutor;
    }

    public ExecutorService getUserInteractionReadExecutor() {
        return readHighPriorityExecutor;
    }

    public ExecutorService getUserInteractionWriteExecutor() {
        return writeHighPriorityExecutor;
    }

    public abstract AccountDao getAccountDao();

    public abstract TableDao getTableDao();

    public abstract ColumnDao getColumnDao();

    public abstract SelectionOptionDao getSelectionOptionDao();

    public abstract RowDao getRowDao();

    public abstract DataDao getDataDao();

    public abstract DefaultValueSelectionOptionCrossRefDao getDefaultValueSelectionOptionCrossRefDao();

    public abstract DefaultValueUserGroupCrossRefDao getDefaultValueUserGroupCrossRefDao();

    public abstract DataSelectionOptionCrossRefDao getDataSelectionOptionCrossRefDao();

    public abstract DataUserGroupCrossRefDao getDataUserGroupCrossRefDao();

    public abstract SearchProviderDao getSearchProviderDao();

    public abstract UserGroupDao getUserGroupDao();

    public abstract LinkValueDao getLinkValueDao();

    public abstract LocalChangeDao getLocalChangeDao();

    public abstract RelationOptionDao getRelationOptionDao();

    public abstract SavedViewDao getSavedViewDao();

    public abstract TablesApplicationDao getTablesApplicationDao();
}
