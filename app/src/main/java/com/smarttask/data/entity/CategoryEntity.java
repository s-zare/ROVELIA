package com.smarttask.data.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Room entity representing a task category.
 * Uses a stable systemKey for built-in categories so display names can be dynamically localized
 * in English and Persian without mutating database identity.
 */
@Entity(
        tableName = "categories",
        indices = {
                @Index(value = {"name"}, unique = true),
                @Index(value = {"system_key"})
        }
)
public class CategoryEntity {

    public static final String KEY_PERSONAL = "PERSONAL";
    public static final String KEY_EDUCATION = "EDUCATION";
    public static final String KEY_WORK = "WORK";
    public static final String KEY_HEALTH = "HEALTH";
    public static final String KEY_SHOPPING = "SHOPPING";
    public static final String KEY_OTHER = "OTHER";
    public static final String KEY_CUSTOM = "CUSTOM";

    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    private long id;

    @NonNull
    @ColumnInfo(name = "system_key")
    private String systemKey;

    @NonNull
    @ColumnInfo(name = "name")
    private String name;

    @NonNull
    @ColumnInfo(name = "color")
    private String color;

    @NonNull
    @ColumnInfo(name = "icon")
    private String icon;

    @ColumnInfo(name = "is_default")
    private boolean isDefault;

    public CategoryEntity(long id,
                          @NonNull String systemKey,
                          @NonNull String name,
                          @NonNull String color,
                          @NonNull String icon,
                          boolean isDefault) {
        this.id = id;
        this.systemKey = systemKey;
        this.name = name;
        this.color = color;
        this.icon = icon;
        this.isDefault = isDefault;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    @NonNull
    public String getSystemKey() {
        return systemKey;
    }

    public void setSystemKey(@NonNull String systemKey) {
        this.systemKey = systemKey;
    }

    @NonNull
    public String getName() {
        return name;
    }

    public void setName(@NonNull String name) {
        this.name = name;
    }

    @NonNull
    public String getColor() {
        return color;
    }

    public void setColor(@NonNull String color) {
        this.color = color;
    }

    @NonNull
    public String getIcon() {
        return icon;
    }

    public void setIcon(@NonNull String icon) {
        this.icon = icon;
    }

    public boolean isDefault() {
        return isDefault;
    }

    public void setDefault(boolean aDefault) {
        isDefault = aDefault;
    }
}
