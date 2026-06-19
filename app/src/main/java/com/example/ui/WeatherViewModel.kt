package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.api.GeocodingResult
import com.example.data.api.WeatherResponse
import com.example.data.db.AppDatabase
import com.example.data.db.CustomRangeQuery
import com.example.data.db.RecentCity
import com.example.data.repository.GeminiRepository
import com.example.data.repository.WeatherRepository
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

sealed interface WeatherUiState {
    object Loading : WeatherUiState
    data class Success(val response: WeatherResponse, val isCached: Boolean) : WeatherUiState
    data class Error(val message: String) : WeatherUiState
}

sealed interface GeminiAdviceState {
    object Idle : GeminiAdviceState
    object Loading : GeminiAdviceState
    data class Success(val advice: String) : GeminiAdviceState
    data class Error(val message: String) : GeminiAdviceState
}

data class RangeWeatherResult(
    val tempMin: Double,
    val tempMax: Double,
    val avgHumidity: Double,
    val maxWindSpeed: Double,
    val maxPrecipitationProb: Double,
    val worstWeatherCode: Int,
    val startFormatted: String,
    val endFormatted: String,
    val hourlyTemps: List<Double>,
    val hourlyTimes: List<String>
)

@OptIn(FlowPreview::class)
class WeatherViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val repository = WeatherRepository(db.recentCityDao(), db.weatherCacheDao())
    private val geminiRepository = GeminiRepository()

    // Default: New York City
    private val _currentCity = MutableStateFlow(
        RecentCity(
            id = 5128581,
            name = "New York",
            country = "United States",
            admin1 = "New York",
            latitude = 40.7128,
            longitude = -74.0060,
            timezone = "America/New York"
        )
    )
    val currentCity: StateFlow<RecentCity> = _currentCity.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow<List<GeocodingResult>>(emptyList())
    val searchResults: StateFlow<List<GeocodingResult>> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _weatherState = MutableStateFlow<WeatherUiState>(WeatherUiState.Loading)
    val weatherState: StateFlow<WeatherUiState> = _weatherState.asStateFlow()

    val recentCities: StateFlow<List<RecentCity>> = repository.recentCities
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customQueries: StateFlow<List<CustomRangeQuery>> = db.customRangeQueryDao().getAllQueries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Interval State (Default: Today, 9:00 to 17:00)
    val selectedDayOffset = MutableStateFlow(0)
    val selectedStartHour = MutableStateFlow(9)
    val selectedEndHour = MutableStateFlow(17)

    private val _rangeWeatherResult = MutableStateFlow<RangeWeatherResult?>(null)
    val rangeWeatherResult: StateFlow<RangeWeatherResult?> = _rangeWeatherResult.asStateFlow()

    private val _geminiAdviceState = MutableStateFlow<GeminiAdviceState>(GeminiAdviceState.Idle)
    val geminiAdviceState: StateFlow<GeminiAdviceState> = _geminiAdviceState.asStateFlow()

    init {
        // Automatically fetch weather on startup for default city
        fetchForecast(_currentCity.value)

        // Setup live debounced geocoding search
        viewModelScope.launch {
            _searchQuery
                .debounce(500)
                .distinctUntilChanged()
                .collect { query ->
                    if (query.trim().length >= 2) {
                        _isSearching.value = true
                        val results = repository.searchLocations(query)
                        _searchResults.value = results
                        _isSearching.value = false
                    } else {
                        _searchResults.value = emptyList()
                    }
                }
        }

        // Recompute custom time-range figures whenever inputs change
        viewModelScope.launch {
            combine(
                _weatherState,
                selectedDayOffset,
                selectedStartHour,
                selectedEndHour
            ) { state, dayOffset, start, end ->
                if (state is WeatherUiState.Success) {
                    computeRangeMetrics(state.response, dayOffset, start, end)
                } else {
                    null
                }
            }.collect { metrics ->
                _rangeWeatherResult.value = metrics
                // Reset Gemini response on criteria changes
                _geminiAdviceState.value = GeminiAdviceState.Idle
            }
        }
    }

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun selectCity(result: GeocodingResult) {
        viewModelScope.launch {
            val city = RecentCity(
                id = result.id,
                name = result.name,
                country = result.country ?: "Unknown",
                admin1 = result.admin1,
                latitude = result.latitude,
                longitude = result.longitude,
                timezone = result.timezone ?: "auto"
            )
            _currentCity.value = city
            _searchQuery.value = ""
            _searchResults.value = emptyList()
            
            // Save location to recent searches database
            repository.saveRecentCity(result)
            fetchForecast(city)
        }
    }

    fun selectRecentCity(city: RecentCity) {
        _currentCity.value = city
        fetchForecast(city)
    }

    fun deleteRecentCity(cityId: Long) {
        viewModelScope.launch {
            repository.deleteRecentCity(cityId)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.clearHistory()
        }
    }

    fun fetchForecast(city: RecentCity) {
        viewModelScope.launch {
            _weatherState.value = WeatherUiState.Loading
            try {
                val (response, isCached) = repository.getForecast(
                    cityId = city.id,
                    latitude = city.latitude,
                    longitude = city.longitude,
                    timezone = city.timezone ?: "auto"
                )
                _weatherState.value = WeatherUiState.Success(response, isCached)
            } catch (e: Exception) {
                _weatherState.value = WeatherUiState.Error(
                    e.localizedMessage ?: "Network anomaly detected. Verify internet access."
                )
            }
        }
    }

    private fun computeRangeMetrics(
        response: WeatherResponse,
        dayOffset: Int,
        startHour: Int,
        endHour: Int
    ): RangeWeatherResult? {
        val hourly = response.hourly ?: return null
        
        // Open-Meteo provides 168 hourly forecasts (7 days * 24 hours)
        val baseIndex = dayOffset * 24
        val startIndex = (baseIndex + startHour).coerceIn(0, hourly.time.size - 1)
        val endIndex = (baseIndex + endHour).coerceIn(startIndex, hourly.time.size - 1)

        val times = hourly.time.subList(startIndex, endIndex + 1)
        val temps = hourly.temperature2m.subList(startIndex, endIndex + 1)
        val humidities = hourly.relativeHumidity2m?.subList(startIndex, endIndex + 1) ?: emptyList()
        val windSpeeds = hourly.windSpeed10m?.subList(startIndex, endIndex + 1) ?: emptyList()
        val rainProbs = hourly.precipitationProbability?.subList(startIndex, endIndex + 1) ?: emptyList()
        val codes = hourly.weatherCode?.subList(startIndex, endIndex + 1) ?: emptyList()

        if (temps.isEmpty()) return null

        val tempMin = temps.minOrNull() ?: 0.0
        val tempMax = temps.maxOrNull() ?: 0.0
        val avgHumid = if (humidities.isNotEmpty()) humidities.average() else 0.0
        val maxWind = windSpeeds.maxOrNull() ?: 0.0
        val maxRainProb = rainProbs.maxOrNull() ?: 0.0
        val worstCode = codes.maxByOrNull { getCodeSeverity(it) } ?: (codes.firstOrNull() ?: 0)

        // Make nice user visible names
        val dayName = when (dayOffset) {
            0 -> "Today"
            1 -> "Tomorrow"
            2 -> "Day after"
            else -> "In ${dayOffset} days"
        }
        val startFormatted = "$dayName at ${formatTimeStr(startHour)}"
        val endFormatted = "$dayName at ${formatTimeStr(endHour)}"

        return RangeWeatherResult(
            tempMin = tempMin,
            tempMax = tempMax,
            avgHumidity = avgHumid,
            maxWindSpeed = maxWind,
            maxPrecipitationProb = maxRainProb,
            worstWeatherCode = worstCode,
            startFormatted = startFormatted,
            endFormatted = endFormatted,
            hourlyTemps = temps,
            hourlyTimes = times.map { it.substringAfter("T") }
        )
    }

    fun generateAuraAdvice() {
        val metrics = _rangeWeatherResult.value ?: return
        viewModelScope.launch {
            _geminiAdviceState.value = GeminiAdviceState.Loading
            try {
                val conditionDesc = getWeatherDescription(metrics.worstWeatherCode)
                val advice = geminiRepository.getWeatherAdvice(
                    cityName = _currentCity.value.name,
                    startTimeStr = metrics.startFormatted,
                    endTimeStr = metrics.endFormatted,
                    tempMin = metrics.tempMin,
                    tempMax = metrics.tempMax,
                    avgHumidity = metrics.avgHumidity,
                    maxWind = metrics.maxWindSpeed,
                    maxRainProb = metrics.maxPrecipitationProb,
                    conditionDesc = conditionDesc
                )
                _geminiAdviceState.value = GeminiAdviceState.Success(advice)
            } catch (e: Exception) {
                _geminiAdviceState.value = GeminiAdviceState.Error(
                    e.localizedMessage ?: "AI advice stream encountered a connection timeout."
                )
            }
        }
    }

    fun saveCustomRangeQuery(queryName: String) {
        viewModelScope.launch {
            val city = _currentCity.value
            val query = CustomRangeQuery(
                cityName = city.name,
                latitude = city.latitude,
                longitude = city.longitude,
                dayOffset = selectedDayOffset.value,
                startHour = selectedStartHour.value,
                endHour = selectedEndHour.value,
                queryName = queryName.trim().ifEmpty { "Query for " + city.name }
            )
            db.customRangeQueryDao().insertQuery(query)
        }
    }

    fun loadCustomRangeQuery(query: CustomRangeQuery) {
        viewModelScope.launch {
            // Find or create matching RecentCity structure 
            val city = RecentCity(
                id = (query.latitude + query.longitude).hashCode().toLong(),
                name = query.cityName,
                country = "Saved Query",
                admin1 = null,
                latitude = query.latitude,
                longitude = query.longitude,
                timezone = "auto"
            )
            _currentCity.value = city
            selectedDayOffset.value = query.dayOffset
            selectedStartHour.value = query.startHour
            selectedEndHour.value = query.endHour
            fetchForecast(city)
        }
    }

    fun deleteCustomRangeQuery(queryId: Int) {
        viewModelScope.launch {
            db.customRangeQueryDao().deleteQueryById(queryId)
        }
    }

    // --- Helper Decoding Methods ---

    private fun getCodeSeverity(code: Int): Int {
        // Higher values mean more severe/heavy weather event
        return when (code) {
            0 -> 0 // Clear
            1, 2, 3 -> 1 // Cloudy
            45, 48 -> 2 // Fog
            51, 53, 55 -> 3 // Drizzle
            56, 57 -> 4 // Freezing drizzle
            61, 63 -> 5 // Light Rain
            65 -> 7 // Heavy Rain
            66, 67 -> 8 // Heavy freezing rain
            71, 73, 75, 77 -> 6 // Snow
            80, 81, 82 -> 7 // Showers
            85, 86 -> 8 // Heavy snow showers
            95, 96, 99 -> 10 // Thunderstorm
            else -> 0
        }
    }

    private fun formatTimeStr(hour: Int): String {
        val amPm = if (hour >= 12) "PM" else "AM"
        val displayHour = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }
        return String.format("%d:00 %s", displayHour, amPm)
    }

    fun getWeatherDescription(code: Int): String {
        return when (code) {
            0 -> "Clear Sky"
            1 -> "Mainly Clear"
            2 -> "Partly Cloudy"
            3 -> "Overcast"
            45 -> "Foggy"
            48 -> "Depositing Rime Fog"
            51 -> "Light Drizzle"
            53 -> "Moderate Drizzle"
            55 -> "Dense Drizzle"
            56 -> "Light Freezing Drizzle"
            57 -> "Heavy Freezing Drizzle"
            61 -> "Slight Rain"
            63 -> "Moderate Rain"
            65 -> "Heavy Rain"
            66 -> "Light Freezing Rain"
            67 -> "Heavy Freezing Rain"
            71 -> "Slight Snowfall"
            73 -> "Moderate Snowfall"
            75 -> "Heavy Snowfall"
            77 -> "Snow Grains"
            80 -> "Slight Rain Showers"
            81 -> "Moderate Rain Showers"
            82 -> "Violent Rain Showers"
            85 -> "Slight Snow Showers"
            86 -> "Heavy Snow Showers"
            95 -> "Thunderstorm"
            96 -> "Thunderstorm with Hail"
            99 -> "Severe Thunderstorms"
            else -> "Unknown Microclimate"
        }
    }
}
