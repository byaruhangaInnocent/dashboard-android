package com.ebos.dashboard.data.db.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "tenant")
public class TenantEntity {
    @PrimaryKey
    @NonNull
    public String id = "";
    @Nullable public String name;
}
