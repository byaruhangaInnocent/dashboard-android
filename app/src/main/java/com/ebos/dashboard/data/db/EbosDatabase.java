package com.ebos.dashboard.data.db;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

import com.ebos.dashboard.data.db.dao.BranchDao;
import com.ebos.dashboard.data.db.dao.DailyMetricDao;
import com.ebos.dashboard.data.db.dao.InventoryDao;
import com.ebos.dashboard.data.db.dao.OutboxDao;
import com.ebos.dashboard.data.db.dao.SessionDao;
import com.ebos.dashboard.data.db.dao.SyncConflictDao;
import com.ebos.dashboard.data.db.dao.SyncErrorDao;
import com.ebos.dashboard.data.db.dao.SyncStateDao;
import com.ebos.dashboard.data.db.dao.TenantDao;
import com.ebos.dashboard.data.db.entity.BranchEntity;
import com.ebos.dashboard.data.db.entity.DailyMetricEntity;
import com.ebos.dashboard.data.db.entity.DeadStockEntity;
import com.ebos.dashboard.data.db.entity.InventoryItemEntity;
import com.ebos.dashboard.data.db.entity.InventoryMetaEntity;
import com.ebos.dashboard.data.db.entity.OutboxEventEntity;
import com.ebos.dashboard.data.db.entity.SessionEntity;
import com.ebos.dashboard.data.db.entity.SyncConflictEntity;
import com.ebos.dashboard.data.db.entity.SyncErrorEntity;
import com.ebos.dashboard.data.db.entity.SyncStateEntity;
import com.ebos.dashboard.data.db.entity.TenantEntity;

import net.zetetic.database.sqlcipher.SupportOpenHelperFactory;

/**
 * The app's persistent store. It is the source the UI reads from, never a throw-away cache.
 *
 * Rules for changing it:
 *  - bump {@code version}, commit the new schemas/N.json, and add a Migration in {@link Migrations};
 *  - never use fallbackToDestructiveMigration(): the outbox may hold changes that exist nowhere else.
 */
@Database(
        entities = {
                SessionEntity.class,
                TenantEntity.class,
                BranchEntity.class,
                DailyMetricEntity.class,
                SyncStateEntity.class,
                OutboxEventEntity.class,
                SyncErrorEntity.class,
                SyncConflictEntity.class,
                InventoryItemEntity.class,
                DeadStockEntity.class,
                InventoryMetaEntity.class
        },
        version = 2,
        exportSchema = true)
public abstract class EbosDatabase extends RoomDatabase {

    public static final String FILE_NAME = "ebos.db";

    public abstract SessionDao sessionDao();
    public abstract TenantDao tenantDao();
    public abstract BranchDao branchDao();
    public abstract DailyMetricDao dailyMetricDao();
    public abstract InventoryDao inventoryDao();
    public abstract SyncStateDao syncStateDao();
    public abstract OutboxDao outboxDao();
    public abstract SyncErrorDao syncErrorDao();
    public abstract SyncConflictDao syncConflictDao();

    /** Opens the encrypted production database. Call System.loadLibrary("sqlcipher") first. */
    public static EbosDatabase open(Context context, byte[] passphrase) {
        return Room.databaseBuilder(context.getApplicationContext(), EbosDatabase.class, FILE_NAME)
                .openHelperFactory(new SupportOpenHelperFactory(passphrase))
                .addMigrations(Migrations.ALL)
                .build();
    }

    /** Test helper: unencrypted, in-memory. */
    public static EbosDatabase inMemory(Context context) {
        return Room.inMemoryDatabaseBuilder(context, EbosDatabase.class)
                .allowMainThreadQueries()
                .build();
    }

    /**
     * Registry of schema migrations. Each one must create exactly what Room generates for the entities
     * (names, types, NOT NULL, primary keys, index names), or the app refuses to open the database.
     */
    public static final class Migrations {
        private Migrations() { }

        /** Version 2: inventory (products, dead stock, per-branch "as of"). Adds tables only; nothing is changed or lost. */
        static final Migration MIGRATION_1_2 = new Migration(1, 2) {
            @Override
            public void migrate(@NonNull SupportSQLiteDatabase db) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `inventory_item` (`branchId` TEXT NOT NULL, `itemKey` TEXT NOT NULL, `tenantId` TEXT NOT NULL, `code` TEXT, `name` TEXT NOT NULL, `category` TEXT, `quantity` TEXT, `reorderLevel` TEXT, `cost` INTEGER, `minPrice` INTEGER, `price` INTEGER, `stockValue` INTEGER, PRIMARY KEY(`branchId`, `itemKey`))");
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_inventory_item_tenantId` ON `inventory_item` (`tenantId`)");
                db.execSQL("CREATE TABLE IF NOT EXISTS `dead_stock_item` (`branchId` TEXT NOT NULL, `itemKey` TEXT NOT NULL, `tenantId` TEXT NOT NULL, `name` TEXT NOT NULL, `daysSinceLastSale` INTEGER, `stockValue` INTEGER, `neverSold` INTEGER NOT NULL, PRIMARY KEY(`branchId`, `itemKey`))");
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_dead_stock_item_tenantId` ON `dead_stock_item` (`tenantId`)");
                db.execSQL("CREATE TABLE IF NOT EXISTS `inventory_meta` (`branchId` TEXT NOT NULL, `tenantId` TEXT NOT NULL, `asOf` TEXT, `thresholdDays` INTEGER NOT NULL, `stockValue` INTEGER, `serverRevision` INTEGER NOT NULL, PRIMARY KEY(`branchId`))");
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_inventory_meta_tenantId` ON `inventory_meta` (`tenantId`)");
            }
        };

        public static final Migration[] ALL = new Migration[] { MIGRATION_1_2 };
    }
}
