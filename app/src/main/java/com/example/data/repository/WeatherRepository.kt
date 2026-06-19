package com.example.data.repository

import com.example.data.api.GeocodingResult
import com.example.data.api.RetrofitClients
import com.example.data.api.WeatherResponse
import com.example.data.db.RecentCity
import com.example.data.db.RecentCityDao
import com.example.data.db.WeatherCache
import com.example.data.db.WeatherCacheDao
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class WeatherRepository(
    private val recentCityDao: RecentCityDao,
    private val cacheDao: WeatherCacheDao
) {
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val responseAdapter = moshi.adapter(WeatherResponse::class.java)

    val recentCities: Flow<List<RecentCity>> = recentCityDao.getAllRecentCities()

    suspend fun searchLocations(query: String): List<GeocodingResult> = withContext(Dispatchers.IO) {
        if (query.trim().isEmpty()) return@withContext emptyList()
        try {
            val response = RetrofitClients.geocodingService.searchLocations(name = query)
            response.results ?: emptyList()
        } catch (e: Exception) {
            // Fail gracefully as location search is live on network
            emptyList()
        }
    }

    suspend fun getForecast(
        cityId: Long,
        latitude: Double,
        longitude: Double,
        timezone: String
    ): Pair<WeatherResponse, Boolean> = withContext(Dispatchers.IO) {
        try {
            // Fetch live forecast
            val networkRes = RetrofitClients.weatherService.getForecast(latitude, longitude, timezone)
            
            // Cache locally
            val jsonString = responseAdapter.toJson(networkRes)
            cacheDao.insertCache(WeatherCache(cityId = cityId, cacheJson = jsonString))
            
            Pair(networkRes, false) // fresh live data
        } catch (e: Exception) {
            // Offline fallback
            val cached = cacheDao.getCacheForCity(cityId)
            if (cached != null) {
                val decoded = responseAdapter.fromJson(cached.cacheJson)
                if (decoded != null) {
                    return@withContext Pair(decoded, true) // cached fallback success
                }
            }
            throw e
        }
    }

    suspend fun saveRecentCity(result: GeocodingResult) = withContext(Dispatchers.IO) {
        val recentCity = RecentCity(
            id = result.id,
            name = result.name,
            country = result.country ?: "Unknown",
            admin1 = result.admin1,
            latitude = result.latitude,
            longitude = result.longitude,
            timezone = result.timezone ?: "GMT"
        )
        recentCityDao.insertRecentCity(recentCity)
    }

    suspend fun deleteRecentCity(id: Long) = withContext(Dispatchers.IO) {
        recentCityDao.deleteRecentCity(id)
    }

    suspend fun clearHistory() = withContext(Dispatchers.IO) {
        recentCityDao.clearAll()
    }
}
