package com.ebos.dashboard.data.db.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.ebos.dashboard.data.db.entity.BranchEntity;

import java.util.List;

@Dao
public interface BranchDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertAll(List<BranchEntity> branches);

    @Query("SELECT * FROM branch WHERE tenantId = :tenantId ORDER BY name COLLATE NOCASE")
    LiveData<List<BranchEntity>> observeForTenant(String tenantId);

    @Query("SELECT id FROM branch WHERE tenantId = :tenantId")
    List<String> idsForTenant(String tenantId);

    @Query("DELETE FROM branch WHERE tenantId = :tenantId AND id = :branchId")
    void delete(String tenantId, String branchId);

    @Query("DELETE FROM branch WHERE tenantId = :tenantId")
    void deleteForTenant(String tenantId);
}
