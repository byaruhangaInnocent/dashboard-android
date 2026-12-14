package com.ebos.dashboard.data.db.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.ebos.dashboard.data.db.entity.SyncStateEntity;

@Dao
public interface SyncStateDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void save(SyncStateEntity state);

    @Query("SELECT * FROM sync_state WHERE tenantId = :tenantId")
    SyncStateEntity get(String tenantId);

    @Query("SELECT * FROM sync_state WHERE tenantId = :tenantId")
    LiveData<SyncStateEntity> observe(String tenantId);

    @Query("DELETE FROM sync_state WHERE tenantId = :tenantId")
    void delete(String tenantId);
}
