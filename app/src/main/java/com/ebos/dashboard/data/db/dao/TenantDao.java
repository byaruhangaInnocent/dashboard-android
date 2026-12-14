package com.ebos.dashboard.data.db.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.ebos.dashboard.data.db.entity.TenantEntity;

@Dao
public interface TenantDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void save(TenantEntity tenant);

    @Query("SELECT * FROM tenant WHERE id = :id")
    TenantEntity get(String id);

    @Query("DELETE FROM tenant WHERE id != :keepId")
    void deleteOthers(String keepId);
}
