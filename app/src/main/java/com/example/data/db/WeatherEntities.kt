package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recent_cities")
data class RecentCity(
    @PrimaryKey val id: Long,
    val name: String,
    val country: String,
    val admin1: String?,
    val latitude: Double,
    val longitude: Double,
    val timezone: String?,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "weather_caches")
data class WeatherCache(
    @PrimaryKey val cityId: Long,
    val cacheJson: String,
    val cachedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_range_queries")
data class CustomRangeQuery(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val cityName: String,
    val latitude: Double,
    val longitude: Double,
    val dayOffset: Int, // 0: Today, 1: Tomorrow, 2: Day After
    val startHour: Int, // 0..23
    val endHour: Int,   // 0..23
    val queryName: String?,
    val timestamp: Long = System.currentTimeMillis()
)
