package com.ebos.dashboard.data.db.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.ebos.dashboard.data.db.entity.DeadStockEntity;
import com.ebos.dashboard.data.db.entity.InventoryItemEntity;
import com.ebos.dashboard.data.db.entity.InventoryMetaEntity;

import java.util.List;

@Dao
public interface InventoryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertItems(List<InventoryItemEntity> items);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertDead(List<DeadStockEntity> items);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertMeta(InventoryMetaEntity meta);

    @Query("DELETE FROM inventory_item WHERE tenantId = :tenantId AND branchId = :branchId")
    void deleteItemsForBranch(String tenantId, String branchId);

    @Query("DELETE FROM dead_stock_item WHERE tenantId = :tenantId AND branchId = :branchId")
    void deleteDeadForBranch(String tenantId, String branchId);

    @Query("DELETE FROM inventory_meta WHERE tenantId = :tenantId AND branchId = :branchId")
    void deleteMetaForBranch(String tenantId, String branchId);

    @Query("DELETE FROM inventory_item WHERE tenantId = :tenantId")
    void deleteItemsForTenant(String tenantId);

    @Query("DELETE FROM dead_stock_item WHERE tenantId = :tenantId")
    void deleteDeadForTenant(String tenantId);

    @Query("DELETE FROM inventory_meta WHERE tenantId = :tenantId")
    void deleteMetaForTenant(String tenantId);

    @Query("SELECT * FROM inventory_item WHERE tenantId = :tenantId")
    LiveData<List<InventoryItemEntity>> observeItems(String tenantId);

    @Query("SELECT * FROM dead_stock_item WHERE tenantId = :tenantId")
    LiveData<List<DeadStockEntity>> observeDead(String tenantId);

    @Query("SELECT * FROM inventory_meta WHERE tenantId = :tenantId")
    LiveData<List<InventoryMetaEntity>> observeMeta(String tenantId);
}
