package com.ebos.dashboard.data.db.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.ebos.dashboard.data.db.entity.DailyMetricEntity;

import java.util.List;

@Dao
public interface DailyMetricDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(DailyMetricEntity metric);

    @Query("DELETE FROM daily_metric WHERE tenantId = :tenantId AND branchId = :branchId AND date = :date")
    void delete(String tenantId, String branchId, String date);

    @Query("DELETE FROM daily_metric WHERE tenantId = :tenantId AND branchId = :branchId")
    void deleteForBranch(String tenantId, String branchId);

    @Query("DELETE FROM daily_metric WHERE tenantId = :tenantId")
    void deleteForTenant(String tenantId);

    @Query("SELECT * FROM daily_metric WHERE tenantId = :tenantId AND branchId = :branchId "
            + "AND date BETWEEN :from AND :to ORDER BY date")
    List<DailyMetricEntity> range(String tenantId, String branchId, String from, String to);

    /** Live view for the dashboard: re-emits whenever a sync changes the table. */
    @Query("SELECT * FROM daily_metric WHERE tenantId = :tenantId")
    LiveData<List<DailyMetricEntity>> observeForTenant(String tenantId);

    @Query("SELECT COUNT(*) FROM daily_metric WHERE tenantId = :tenantId")
    int count(String tenantId);
}
