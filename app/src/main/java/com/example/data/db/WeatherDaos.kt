package com.example.data.db

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface RecentCityDao {
    @Query("SELECT * FROM recent_cities ORDER BY timestamp DESC")
    fun getAllRecentCities(): Flow<List<RecentCity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecentCity(city: RecentCity)

    @Query("DELETE FROM recent_cities WHERE id = :id")
    suspend fun deleteRecentCity(id: Long)

    @Query("DELETE FROM recent_cities")
    suspend fun clearAll()
}

@Dao
interface WeatherCacheDao {
    @Query("SELECT * FROM weather_caches WHERE cityId = :cityId")
    suspend fun getCacheForCity(cityId: Long): WeatherCache?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCache(cache: WeatherCache)

    @Query("DELETE FROM weather_caches WHERE cityId = :cityId")
    suspend fun deleteCache(cityId: Long)
}

@Dao
interface CustomRangeQueryDao {
    @Query("SELECT * FROM custom_range_queries ORDER BY timestamp DESC")
    fun getAllQueries(): Flow<List<CustomRangeQuery>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuery(query: CustomRangeQuery)

    @Query("DELETE FROM custom_range_queries WHERE id = :id")
    suspend fun deleteQueryById(id: Int)
}
