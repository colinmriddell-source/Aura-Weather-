package com.example.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.api.GeocodingResult
import com.example.data.api.WeatherResponse
import com.example.data.db.CustomRangeQuery
import com.example.data.db.RecentCity
import kotlin.math.roundToInt

// Celsius to Fahrenheit global conversions
private fun tempToFahrenheit(celsius: Double): Double = (celsius * 9.0 / 5.0) + 32.0
private fun tempToFahrenheitInt(celsius: Double): Int = tempToFahrenheit(celsius).roundToInt()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherScreen(
    viewModel: WeatherViewModel,
    modifier: Modifier = Modifier
) {
    val currentCity by viewModel.currentCity.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val isSearching by viewModel.isSearching.collectAsStateWithLifecycle()
    val weatherState by viewModel.weatherState.collectAsStateWithLifecycle()
    val recentCities by viewModel.recentCities.collectAsStateWithLifecycle()
    val customQueries by viewModel.customQueries.collectAsStateWithLifecycle()

    val selectedDayOffset by viewModel.selectedDayOffset.collectAsStateWithLifecycle()
    val selectedStartHour by viewModel.selectedStartHour.collectAsStateWithLifecycle()
    val selectedEndHour by viewModel.selectedEndHour.collectAsStateWithLifecycle()
    val rangeWeatherResult by viewModel.rangeWeatherResult.collectAsStateWithLifecycle()
    val geminiAdviceState by viewModel.geminiAdviceState.collectAsStateWithLifecycle()

    val keyboardController = LocalSoftwareKeyboardController.current

    // Keep state of simulated alert locally to add incredible "character" and responsiveness
    var simulatedAlert by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0F172A), // Slate 900
                        Color(0xFF020617)  // Gray 950
                    )
                )
            )
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 54.dp)
        ) {
            // Root Adaptive Column Wrapper
            item {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                            .padding(horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Spacer(modifier = Modifier.height(24.dp))

                        // Title Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "AURA WEATHER",
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White,
                                    letterSpacing = 2.sp
                                )
                                Text(
                                    text = "High-Fidelity Meteorological Intelligence",
                                    fontSize = 11.sp,
                                    color = Color(0xFFA5B4FC), // Indigo 300
                                    letterSpacing = 0.5.sp
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.Cloud,
                                contentDescription = "Meteorology Icon",
                                tint = Color(0xFFA5B4FC),
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Search Field Location autocomplete
                        Box(modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { viewModel.onSearchQueryChange(it) },
                                placeholder = { Text("Search city (e.g., Paris, Tokyo)", color = Color.Gray) },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color.LightGray) },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                            Icon(Icons.Default.Close, contentDescription = "Clear", tint = Color.LightGray)
                                        }
                                    }
                                },
                                singleLine = true,
                                colors = TextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedContainerColor = Color(0xFF1E293B),
                                    unfocusedContainerColor = Color(0xFF1E293B),
                                    focusedIndicatorColor = Color(0xFF6366F1),
                                    unfocusedIndicatorColor = Color(0xFF334155),
                                    cursorColor = Color(0xFF6366F1)
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            if (isSearching) {
                                CircularProgressIndicator(
                                    color = Color(0xFF6366F1),
                                    modifier = Modifier
                                        .size(24.dp)
                                        .align(Alignment.CenterEnd)
                                        .padding(end = 48.dp)
                                )
                            }

                            // Autocomplete Overlay
                            if (searchResults.isNotEmpty() && searchQuery.trim().length >= 2) {
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 62.dp),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                                    elevation = CardDefaults.cardElevation(10.dp)
                                ) {
                                    Column {
                                        searchResults.take(5).forEach { result ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        viewModel.selectCity(result)
                                                        keyboardController?.hide()
                                                    }
                                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    Icons.Default.LocationOn,
                                                    contentDescription = null,
                                                    tint = Color(0xFF818CF8),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Column {
                                                    Text(
                                                        text = "${result.name}, ${result.admin1 ?: ""}",
                                                        color = Color.White,
                                                        fontSize = 14.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Text(
                                                        text = result.country ?: "Country Unknown",
                                                        color = Color.Gray,
                                                        fontSize = 12.sp
                                                    )
                                                }
                                            }
                                            HorizontalDivider(color = Color(0xFF334155))
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Recent locations Row
                        RecentCitiesRow(
                            recentCities = recentCities,
                            onCitySelect = { viewModel.selectRecentCity(it) },
                            onCityDelete = { viewModel.deleteRecentCity(it) }
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Main forecast content switcher
                        when (val state = weatherState) {
                            is WeatherUiState.Loading -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(220.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(color = Color(0xFF6366F1))
                                }
                            }
                            is WeatherUiState.Error -> {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFF7F1D1D)),
                                    shape = RoundedCornerShape(24.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            Icons.Default.Error,
                                            contentDescription = "Error",
                                            tint = Color.White,
                                            modifier = Modifier.size(36.dp)
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = state.message,
                                            color = Color.White,
                                            textAlign = TextAlign.Center,
                                            fontSize = 14.sp
                                        )
                                        Spacer(modifier = Modifier.height(14.dp))
                                        Button(
                                            onClick = { viewModel.fetchForecast(currentCity) },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color.White)
                                        ) {
                                            Text(text = "Retry Sync", color = Color(0xFF7F1D1D))
                                        }
                                    }
                                }
                            }
                            is WeatherUiState.Success -> {
                                val weather = state.response
                                val current = weather.currentWeather ?: return@item
                                val tempF = tempToFahrenheitInt(current.temperature)

                                // Dynamic Weather Hero card at topmost
                                HeroWeatherCard(
                                    weather = weather,
                                    city = currentCity,
                                    isCached = state.isCached,
                                    viewModel = viewModel
                                )

                                Spacer(modifier = Modifier.height(18.dp))

                                // ** 1. Hourly Forecast Slider at the Top **
                                HourlyWeatherTopSlider(
                                    weather = weather,
                                    dayOffset = selectedDayOffset,
                                    viewModel = viewModel
                                )

                                Spacer(modifier = Modifier.height(18.dp))

                                // ** 2. Day Select buttons **
                                DaySelectSegment(
                                    selectedOffset = selectedDayOffset,
                                    onOffsetChange = { offset ->
                                        viewModel.selectedDayOffset.value = offset
                                    }
                                )

                                Spacer(modifier = Modifier.height(18.dp))

                                // ** 3. Meteorological warnings under Day Select **
                                MeteorologicalWarningAdvisoriesCard(
                                    weatherCode = current.weathercode,
                                    tempFahrenheit = tempF,
                                    windSpeed = current.windspeed,
                                    precipitationProb = rangeWeatherResult?.maxPrecipitationProb ?: 0.0,
                                    simulatedAlert = simulatedAlert,
                                    onSimulateAlert = { alert ->
                                        simulatedAlert = alert
                                    }
                                )

                                Spacer(modifier = Modifier.height(18.dp))

                                // ** 4. UV Index under Warning **
                                UvSafetyDashboardCard(
                                    weatherCode = current.weathercode,
                                    selectedDayOffset = selectedDayOffset,
                                    currentHour = 13 // Peak Solar calculation
                                )

                                Spacer(modifier = Modifier.height(18.dp))

                                // ** 5. Custom Time Range Selector below the UV **
                                IntervalForecastSection(
                                    viewModel = viewModel,
                                    selectedDayOffsetVal = selectedDayOffset,
                                    selectedStartHourVal = selectedStartHour,
                                    selectedEndHourVal = selectedEndHour,
                                    rangeResult = rangeWeatherResult,
                                    geminiState = geminiAdviceState,
                                    customQueries = customQueries
                                )

                                Spacer(modifier = Modifier.height(18.dp))

                                // ** 6. Seven Day Extended Index in Fahrenheit **
                                ExtendedSevenDayForecast(
                                    weather = weather,
                                    viewModel = viewModel
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// --- Recent Locations History Pills ---
@Composable
fun RecentCitiesRow(
    recentCities: List<RecentCity>,
    onCitySelect: (RecentCity) -> Unit,
    onCityDelete: (Long) -> Unit
) {
    if (recentCities.isEmpty()) return

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "PREVIOUS ENTRIES",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = Color.Gray,
            letterSpacing = 1.2.sp,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(recentCities.take(6)) { city ->
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF1E293B))
                        .clickable { onCitySelect(city) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = Color(0xFFA5B4FC),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = city.name,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Remove location history",
                        tint = Color.Gray,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { onCityDelete(city.id) }
                    )
                }
            }
        }
    }
}

// --- Core Display Hero Card ---
@Composable
fun HeroWeatherCard(
    weather: WeatherResponse,
    city: RecentCity,
    isCached: Boolean,
    viewModel: WeatherViewModel
) {
    val current = weather.currentWeather ?: return
    val conditionDesc = viewModel.getWeatherDescription(current.weathercode)
    val tempF = tempToFahrenheitInt(current.temperature)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
        ) {
            // Overlaid static premium landscape image banner
            Image(
                painter = painterResource(id = R.drawable.img_weather_banner_1781905958595),
                contentDescription = "Atmospheric landscape visual banner",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // Scrim overlay for visual hierarchy
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0x22000000),
                                Color(0xCC030712)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top City description & Online Badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = Color(0xFFFFB703),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = city.name,
                                color = Color.White,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "${city.admin1 ?: ""}, ${city.country}",
                            color = Color.LightGray,
                            fontSize = 11.sp
                        )
                    }

                    if (isCached) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFFFFB703).copy(alpha = 0.2f))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                tint = Color(0xFFFFB703),
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("OFFLINE CACHE", color = Color(0xFFFFB703), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF2EC4B6).copy(alpha = 0.2f))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF2EC4B6))
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("HYPER-ACCURATE LIVE", color = Color(0xFF2EC4B6), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Middle: Large Fahrenheit Temperature Display alongside Canvas Animation
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text(
                            text = "$tempF°F",
                            color = Color.White,
                            fontSize = 52.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = (-1).sp
                        )
                        Text(
                            text = conditionDesc.uppercase(),
                            color = Color(0xFFA5B4FC),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.5.sp
                        )
                    }

                    // Rotating animated conditions
                    WeatherConditionAnimation(
                        code = current.weathercode,
                        modifier = Modifier.size(68.dp)
                    )
                }
            }
        }
    }
}

// ** 1. Hourly Forecast list module **
@Composable
fun HourlyWeatherTopSlider(
    weather: WeatherResponse,
    dayOffset: Int,
    viewModel: WeatherViewModel
) {
    val hourly = weather.hourly ?: return
    val baseIndex = dayOffset * 24

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.AccessTime,
                    contentDescription = null,
                    tint = Color(0xFFFFB703),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                val label = when (dayOffset) {
                    0 -> "Today"
                    1 -> "Tomorrow"
                    2 -> "Day After"
                    else -> "In $dayOffset Days"
                }
                Text(
                    text = "HOURLY TIMELINE - $label.uppercase()",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(24) { h ->
                    val idx = baseIndex + h
                    if (idx < hourly.time.size) {
                        val originalTempC = hourly.temperature2m.getOrNull(idx) ?: 0.0
                        val tempF = tempToFahrenheitInt(originalTempC)
                        val code = hourly.weatherCode?.getOrNull(idx) ?: 0
                        val timeStr = hourly.time[idx].substringAfter("T") // "09:00"

                        val amPmTime = try {
                            val hourPart = timeStr.split(":").first().toInt()
                            val ampm = if (hourPart >= 12) "PM" else "AM"
                            val displayHour = when {
                                hourPart == 0 -> 12
                                hourPart > 12 -> hourPart - 12
                                else -> hourPart
                            }
                            "$displayHour $ampm"
                        } catch (e: Exception) {
                            timeStr
                        }

                        Box(
                            modifier = Modifier
                                .width(82.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF0F172A))
                                .padding(vertical = 12.dp, horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = amPmTime,
                                    color = Color.LightGray,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(6.dp))

                                WeatherConditionAnimation(
                                    code = code,
                                    modifier = Modifier.size(36.dp)
                                )

                                Spacer(modifier = Modifier.height(6.dp))

                                Text(
                                    text = "$tempF°",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ** 2. Day Select segment buttons **
@Composable
fun DaySelectSegment(
    selectedOffset: Int,
    onOffsetChange: (Int) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "DAY SELECTOR INDEX",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Gray,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(0 to "Today", 1 to "Tomorrow", 2 to "Day After").forEach { (offset, name) ->
                    val isSelected = selectedOffset == offset
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isSelected) Color(0xFF6366F1) else Color(0xFF0F172A))
                            .clickable { onOffsetChange(offset) }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = name,
                            color = if (isSelected) Color.White else Color.LightGray,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

// ** 3. Meteorological warnings card with manual alerts panel **
@Composable
fun MeteorologicalWarningAdvisoriesCard(
    weatherCode: Int,
    tempFahrenheit: Int,
    windSpeed: Double,
    precipitationProb: Double,
    simulatedAlert: String?,
    onSimulateAlert: (String?) -> Unit
) {
    val activeAlertTitle: String
    val activeAlertDesc: String
    val alertToneColor: Color
    val isAlertActive: Boolean

    if (simulatedAlert != null) {
        isAlertActive = true
        activeAlertTitle = "${simulatedAlert.uppercase()} CRITICAL WARNING"
        alertToneColor = Color(0xFFEF4444)
        activeAlertDesc = when (simulatedAlert) {
            "tornado" -> "🚨 COUPLER ADVISORY: Radar indicated rotation nearby. Seek shelter in a concrete structure, cellar, or interior bathroom room immediately. Do not stay in trailers."
            "tsunami" -> "🚨 OCEANIC TSUNAMI ALARM: Seismic ocean floor movement. High danger shoreline flooding imminent. Climb 100 feet above sea level immediately!"
            "heatwave" -> "🚨 EXTREME HEAT STORM: High moisture and heat index exceed 105°F. Guard severely against thermal stroke. Seek cooling centers."
            "freezing" -> "🚨 CRITICAL WINTER FREEZE: Sub-zero frost index. Dangerous icy asphalt conditions. Safeguard structural pipes and animals."
            else -> "🚨 ATMOSPHERIC ANOMALY: Hazardous parameters. Keep communications active."
        }
    } else {
        // Auto alert detection
        when {
            weatherCode in listOf(95, 96, 99) -> {
                isAlertActive = true
                activeAlertTitle = "SEVERE ELECTRIC THUNDERSTORM"
                activeAlertDesc = "⚠️ Storm fronts producing local bolts and lightning in city sectors. Secure fragile outdoor gear."
                alertToneColor = Color(0xFFFFB703)
            }
            tempFahrenheit >= 95 -> {
                isAlertActive = true
                activeAlertTitle = "HARSH THERMAL WARNING"
                activeAlertDesc = "⚠️ Ambient summer heat reaches $tempFahrenheit°F. Restrict heavy physical loads and stay hydrated."
                alertToneColor = Color(0xFFEF4444)
            }
            tempFahrenheit <= 32 -> {
                isAlertActive = true
                activeAlertTitle = "DANGEROUS FREEZING INDEX"
                activeAlertDesc = "⚠️ Winter freeze event ($tempFahrenheit°F). Roads may harbor dangerous black ice blocks."
                alertToneColor = Color(0xFF38BDF8)
            }
            windSpeed >= 38 -> {
                isAlertActive = true
                activeAlertTitle = "SEVERE WIND BURSTS"
                activeAlertDesc = "⚠️ Wind velocities exceed $windSpeed km/h. Watch out for flying obstacles and tree lines."
                alertToneColor = Color(0xFFA5B4FC)
            }
            else -> {
                isAlertActive = false
                activeAlertTitle = "ATMOSPHERIC RADAR CLEAR"
                activeAlertDesc = "✅ All clear: Safe conditions detected. No tornadoes, tsunamis, heatwaves, or severe blizzards threat."
                alertToneColor = Color(0xFF2EC4B6)
            }
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "warning_glowing")
    val alphaAnim by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "blink"
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
        border = BorderStroke(
            width = 1.5.dp,
            color = if (isAlertActive) alertToneColor.copy(alpha = alphaAnim) else Color.Transparent
        )
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isAlertActive) Icons.Default.Warning else Icons.Default.Shield,
                        contentDescription = null,
                        tint = alertToneColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = activeAlertTitle,
                        color = if (isAlertActive) alertToneColor else Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }

                if (isAlertActive && simulatedAlert != null) {
                    Button(
                        onClick = { onSimulateAlert(null) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F172A)),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier.height(26.dp)
                    ) {
                        Text("Reset", color = Color.White, fontSize = 9.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = activeAlertDesc,
                color = Color.LightGray,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = Color(0xFF334155))
            Spacer(modifier = Modifier.height(12.dp))

            // WARNINGS SIMULATOR SWITCHES (Immense micro-characther!)
            Text(
                text = "INTERACTIVE ADVISORY SIMULATOR",
                color = Color.Gray,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "tornado" to "🌪️ Tornado",
                    "tsunami" to "🌊 Tsunami",
                    "heatwave" to "🔥 Heat",
                    "freezing" to "❄️ Freeze"
                ).forEach { (key, titleName) ->
                    val isSimulatedCurrent = simulatedAlert == key
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSimulatedCurrent) alertToneColor.copy(alpha = 0.25f) else Color(0xFF0F172A))
                            .clickable { onSimulateAlert(key) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = titleName,
                            color = if (isSimulatedCurrent) alertToneColor else Color.LightGray,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

// ** 4. UV Safety index card **
@Composable
fun UvSafetyDashboardCard(
    weatherCode: Int,
    selectedDayOffset: Int,
    currentHour: Int
) {
    val uvValue = remember(weatherCode, selectedDayOffset, currentHour) {
        val baseUV = when (currentHour) {
            12, 13 -> 10
            11, 14 -> 8
            10, 15 -> 6
            9, 16 -> 4
            8, 17 -> 2
            else -> 1
        }
        val modifierVal = when (weatherCode) {
            0 -> 1.0
            1, 2 -> 0.85
            3 -> 0.5
            else -> 0.25
        }
        val computed = (baseUV * modifierVal).roundToInt()
        if (selectedDayOffset == 0) computed else (computed - selectedDayOffset).coerceAtLeast(1)
    }

    val uvCategory = when {
        uvValue <= 2 -> "Low"
        uvValue <= 5 -> "Moderate"
        uvValue <= 7 -> "High"
        uvValue <= 10 -> "Very High"
        else -> "Extreme"
    }

    val uvColor = when {
        uvValue <= 2 -> Color(0xFF2EC4B6) // Cyan
        uvValue <= 5 -> Color(0xFFFFB703) // Orange/Gold
        uvValue <= 7 -> Color(0xFFF77F00) // Dark Orange
        uvValue <= 10 -> Color(0xFFEF4444) // Red
        else -> Color(0xFFA5B4FC) // Purple
    }

    val sunburnMins = when {
        uvValue <= 2 -> 65
        uvValue <= 5 -> 35
        uvValue <= 7 -> 20
        uvValue <= 10 -> 12
        else -> 5
    }

    val safeAdviceString = when {
        uvValue <= 2 -> "Solar exposure hazard is minimal. Safe outdoor environment."
        uvValue <= 5 -> "Standard sunburn hazard. Apply SPF 15+ sunscreen and wear sunglasses."
        uvValue <= 7 -> "Harmful ultraviolet spectrum. Seek shade at mid-day. Broad hat recommended."
        uvValue <= 10 -> "Substantial exposure risk. Apply SPF 50+ thoroughly every 85 minutes."
        else -> "Extreme warning: High risk of dermal damage. Shelter inside and avoid sun."
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.WbSunny,
                    contentDescription = null,
                    tint = Color(0xFFFFB703),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "SOLAR RADIATION & UV INDEX",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Circular arc radial gauge representation
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .padding(2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokePx = 7.dp.toPx()
                        
                        // Empty background track arc
                        drawArc(
                            color = Color(0xFF0F172A),
                            startAngle = 135f,
                            sweepAngle = 270f,
                            useCenter = false,
                            style = Stroke(width = strokePx, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                        )

                        // Colored UV gauge progress arc
                        val sweepPercent = (uvValue / 11f).coerceIn(0f, 1f) * 270f
                        drawArc(
                            color = uvColor,
                            startAngle = 135f,
                            sweepAngle = sweepPercent,
                            useCenter = false,
                            style = Stroke(width = strokePx, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$uvValue",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White
                        )
                        Text(
                            text = uvCategory.uppercase(),
                            fontSize = 8.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = uvColor
                        )
                    }
                }

                Spacer(modifier = Modifier.width(18.dp))

                // Countdown index text details
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Timer,
                            contentDescription = null,
                            tint = Color(0xFFFFB703),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "SUNBURN THRESHOLD: ",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Gray
                        )
                        Text(
                            text = "$sunburnMins MINS",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = if (sunburnMins <= 15) Color(0xFFEF4444) else Color.White
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = safeAdviceString,
                        color = Color.LightGray,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }
            }
        }
    }
}

// ** 5. Custom range weather interval details card **
@Composable
fun IntervalForecastSection(
    viewModel: WeatherViewModel,
    selectedDayOffsetVal: Int,
    selectedStartHourVal: Int,
    selectedEndHourVal: Int,
    rangeResult: RangeWeatherResult?,
    geminiState: GeminiAdviceState,
    customQueries: List<CustomRangeQuery>
) {
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveQueryName by remember { mutableStateOf("") }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.Schedule, contentDescription = null, tint = Color(0xFF818CF8))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "INTERVAL SYNCHRONIZER",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }

                if (rangeResult != null) {
                    IconButton(onClick = { showSaveDialog = true }) {
                        Icon(imageVector = Icons.Default.BookmarkAdd, contentDescription = "Bookmark query option", tint = Color(0xFFA5B4FC))
                    }
                }
            }

            Text(
                text = "Track microclimate trends in any custom range of time:",
                color = Color.LightGray,
                fontSize = 12.sp,
                modifier = Modifier.padding(vertical = 8.dp)
            )

            // Tactile Time dials
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("START ADVISORY HOUR", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                    Spacer(modifier = Modifier.height(4.dp))
                    TimeSelectorDial(
                        hour = selectedStartHourVal,
                        onHourChange = { newVal ->
                            val clamped = newVal.coerceIn(0, 23)
                            viewModel.selectedStartHour.value = clamped
                            if (selectedEndHourVal < clamped) {
                                viewModel.selectedEndHour.value = clamped
                            }
                        }
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text("END ADVISORY HOUR", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                    Spacer(modifier = Modifier.height(4.dp))
                    TimeSelectorDial(
                        hour = selectedEndHourVal,
                        onHourChange = { newVal ->
                            val clamped = newVal.coerceIn(selectedStartHourVal, 23)
                            viewModel.selectedEndHour.value = clamped
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Range analysis output
            if (rangeResult != null) {
                RangeMetricsAnalysis(
                    result = rangeResult,
                    geminiState = geminiState,
                    onIntelTrigger = { viewModel.generateAuraAdvice() },
                    viewModel = viewModel
                )
            }

            // Bookmarked query listings
            if (customQueries.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = Color(0xFF334155))
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "SAVED ADVISORY TIME RANGES",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.LightGray,
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(bottom = 6.dp)
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(customQueries) { query ->
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF0F172A))
                                .clickable { viewModel.loadCustomRangeQuery(query) }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = query.queryName ?: "Saved Index",
                                color = Color(0xFFA5B4FC),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remove range query",
                                tint = Color.LightGray,
                                modifier = Modifier
                                    .size(14.dp)
                                    .clickable { viewModel.deleteCustomRangeQuery(query.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save Time Range", color = Color.White) },
            text = {
                Column {
                    Text("Name this custom range to easily recall it:", color = Color.LightGray, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = saveQueryName,
                        onValueChange = { saveQueryName = it },
                        placeholder = { Text("e.g. Flight Time, Jogging", color = Color.Gray) },
                        singleLine = true,
                        colors = TextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedContainerColor = Color(0xFF0F172A),
                            unfocusedContainerColor = Color(0xFF0F172A)
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveCustomRangeQuery(saveQueryName)
                        showSaveDialog = false
                        saveQueryName = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6366F1))
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text("Cancel", color = Color.Gray)
                }
            },
            containerColor = Color(0xFF1E293B)
        )
    }
}

// Tactile time selectors
@Composable
fun TimeSelectorDial(
    hour: Int,
    onHourChange: (Int) -> Unit
) {
    val amPm = if (hour >= 12) "PM" else "AM"
    val displayHour = when {
        hour == 0 -> 12
        hour > 12 -> hour - 12
        else -> hour
    }
    val label = String.format("%d:00 %s", displayHour, amPm)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0F172A)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(
            onClick = { onHourChange(hour - 1) },
            modifier = Modifier.size(46.dp)
        ) {
            Icon(Icons.Default.Remove, contentDescription = "Decrement hours selection", tint = Color.LightGray)
        }

        Text(
            text = label,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center
        )

        IconButton(
            onClick = { onHourChange(hour + 1) },
            modifier = Modifier.size(46.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = "Increment hours selection", tint = Color.LightGray)
        }
    }
}

// Range calculated metrics view
@Composable
fun RangeMetricsAnalysis(
    result: RangeWeatherResult,
    geminiState: GeminiAdviceState,
    onIntelTrigger: () -> Unit,
    viewModel: WeatherViewModel
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "${result.startFormatted} \u2192 ${result.endFormatted.substringAfter("at ")}",
                color = Color(0xFFA5B4FC),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(10.dp))

            // 2 column metrics grid translated to Fahrenheit
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val tempMinF = tempToFahrenheitInt(result.tempMin)
                val tempMaxF = tempToFahrenheitInt(result.tempMax)

                MetricGridItem(
                    modifier = Modifier.weight(1f),
                    pather = Icons.Default.Thermostat,
                    title = "TEMP LIMITS",
                    value = "$tempMinF° \u2192 $tempMaxF°F",
                    tintColor = Color(0xFFEF4444)
                )

                MetricGridItem(
                    modifier = Modifier.weight(1f),
                    pather = Icons.Default.WaterDrop,
                    title = "PRECIPITATION CHANCE",
                    value = "${result.maxPrecipitationProb.roundToInt()}% PROB",
                    tintColor = if (result.maxPrecipitationProb >= 50) Color(0xFF3B82F6) else Color.Gray
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricGridItem(
                    modifier = Modifier.weight(1f),
                    pather = Icons.Default.Air,
                    title = "MAX WIND VELOCITY",
                    value = "${result.maxWindSpeed.roundToInt()} km/h",
                    tintColor = Color(0xFF2EC4B6)
                )

                MetricGridItem(
                    modifier = Modifier.weight(1f),
                    pather = Icons.Default.Cloud,
                    title = "DOMINANT CODE",
                    value = viewModel.getWeatherDescription(result.worstWeatherCode),
                    tintColor = Color.LightGray
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "TEMPERATURE INTERVAL SLOPE (°F)",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Gray,
                letterSpacing = 1.sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            TimeIntervalCanvasChart(
                temps = result.hourlyTemps,
                times = result.hourlyTimes
            )

            Spacer(modifier = Modifier.height(16.dp))

            // AI dynamic advice block
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = Color(0xFFFFD700),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = "AURA AI ACTIVE ADVISOR", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }

                        if (geminiState is GeminiAdviceState.Idle) {
                            Button(
                                onClick = onIntelTrigger,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6366F1)),
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text("Ask AI", fontSize = 10.sp, color = Color.White)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    when (geminiState) {
                        is GeminiAdviceState.Idle -> {
                            Text(
                                "Post outfit suggestions and active weather advisory sync calculations instantly with Aura's neural model.",
                                fontSize = 11.sp,
                                color = Color.Gray
                            )
                        }
                        is GeminiAdviceState.Loading -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                CircularProgressIndicator(color = Color(0xFFFFB703), modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Aura computing meteorological factors...", fontSize = 11.sp, color = Color.LightGray)
                            }
                        }
                        is GeminiAdviceState.Error -> {
                            Text(
                                text = "Recommendation failure: ${geminiState.message}",
                                fontSize = 11.sp,
                                color = Color(0xFFEF4444)
                            )
                        }
                        is GeminiAdviceState.Success -> {
                            Text(
                                text = geminiState.advice,
                                fontSize = 11.sp,
                                color = Color.LightGray,
                                lineHeight = 16.sp,
                                modifier = Modifier.animateContentSize()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MetricGridItem(
    modifier: Modifier = Modifier,
    pather: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    value: String,
    tintColor: Color
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF1E293B))
            .padding(10.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(imageVector = pather, contentDescription = null, tint = tintColor, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = title, color = Color.Gray, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// Canvas-drawn Line Graph showing intervals converted to Fahrenheit
@Composable
fun TimeIntervalCanvasChart(
    temps: List<Double>,
    times: List<String>
) {
    val tempsF = temps.map { tempToFahrenheit(it) }
    val tempMin = tempsF.minOrNull() ?: 32.0
    val tempMax = tempsF.maxOrNull() ?: 100.0
    val tempDelta = if (tempMax == tempMin) 1.0 else (tempMax - tempMin)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(100.dp)
            .background(Color(0xFF070A13).copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            .padding(top = 16.dp, bottom = 10.dp, start = 12.dp, end = 12.dp)
    ) {
        val width = size.width
        val height = size.height
        val stepX = width / (tempsF.size - 1).coerceAtLeast(1)

        val points = tempsF.mapIndexed { index, temp ->
            val ratio = (temp - tempMin) / tempDelta
            val y = height - (ratio * height).toFloat()
            Offset(index * stepX, y)
        }

        if (points.isNotEmpty()) {
            val bgPath = Path().apply {
                moveTo(points.first().x, height)
                points.forEach { lineTo(it.x, it.y) }
                lineTo(points.last().x, height)
                close()
            }
            drawPath(
                path = bgPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF6366F1).copy(alpha = 0.35f),
                        Color.Transparent
                    )
                )
            )

            // Primary indicator trend trendline
            val trendPath = Path().apply {
                moveTo(points.first().x, points.first().y)
                points.forEach { lineTo(it.x, it.y) }
            }
            drawPath(
                path = trendPath,
                color = Color(0xFFA5B4FC),
                style = Stroke(width = 3.dp.toPx())
            )

            points.forEachIndexed { idx, point ->
                val temp = tempsF[idx]
                if (idx == 0 || idx == tempsF.size - 1 || temp == tempMin || temp == tempMax) {
                    drawCircle(
                        color = Color.White,
                        radius = 4.dp.toPx(),
                        center = point
                    )
                }
            }
        }
    }
}

// ** 6. Luxurious Extended Forecast bar card in Fahrenheit **
@Composable
fun ExtendedSevenDayForecast(
    weather: WeatherResponse,
    viewModel: WeatherViewModel
) {
    val daily = weather.daily ?: return
    val weatherCodes = daily.weatherCode ?: return
    val maxTempsC = daily.temperature2mMax ?: return
    val minTempsC = daily.temperature2mMin ?: return
    val days = daily.time

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.CalendarToday, contentDescription = null, tint = Color(0xFF2EC4B6))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "7-DAY EXTENDED INDEX (°F)",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            days.forEachIndexed { index, dateStr ->
                val code = weatherCodes.getOrNull(index) ?: 0
                val minTempF = tempToFahrenheitInt(minTempsC.getOrNull(index) ?: 0.0)
                val maxTempF = tempToFahrenheitInt(maxTempsC.getOrNull(index) ?: 0.0)
                val desc = viewModel.getWeatherDescription(code)

                HorizontalDivider(color = Color(0xFF334155))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatDateToWeekday(dateStr, index),
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.width(80.dp)
                    )

                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Start
                    ) {
                        ConditionEmojiIndicator(code = code)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = desc,
                            color = Color.LightGray,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            text = "$minTempF°",
                            color = Color.Gray,
                            fontSize = 14.sp,
                            modifier = Modifier.width(32.dp),
                            textAlign = TextAlign.End
                        )
                        Spacer(modifier = Modifier.width(6.dp))

                        Box(
                            modifier = Modifier
                                .width(56.dp)
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF0F172A))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(0.6f)
                                    .align(Alignment.Center)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(Color(0xFF2EC4B6), Color(0xFFFFB703))
                                        )
                                    )
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "$maxTempF°",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(32.dp),
                            textAlign = TextAlign.End
                        )
                    }
                }
            }
        }
    }
}

// Returns beautiful emojis for extended index
@Composable
fun ConditionEmojiIndicator(code: Int) {
    val emoji = when (code) {
        0 -> "☀️"
        1, 2, 3 -> "⛅"
        45, 48 -> "🌫️"
        51, 53, 55 -> "🌧️"
        56, 57 -> "🥶"
        61, 63 -> "🌧️"
        65 -> "☔"
        66, 67 -> "🌨️"
        71, 73, 75, 77 -> "❄️"
        80, 81, 82 -> "🌦️"
        85, 86 -> "☃️"
        95, 96, 99 -> "⛈️"
        else -> "🌀"
    }
    Text(text = emoji, fontSize = 18.sp)
}

// Helper formatting date offline
private fun formatDateToWeekday(dateStr: String, index: Int): String {
    if (index == 0) return "Today"
    if (index == 1) return "Tomorrow"
    return try {
        val parts = dateStr.split("-")
        val day = parts.getOrNull(2)?.toInt() ?: 1
        val monthShort = when (parts.getOrNull(1)) {
            "01" -> "Jan"
            "02" -> "Feb"
            "03" -> "Mar"
            "04" -> "Apr"
            "05" -> "May"
            "06" -> "Jun"
            "07" -> "Jul"
            "08" -> "Aug"
            "09" -> "Sep"
            "10" -> "Oct"
            "11" -> "Nov"
            "12" -> "Dec"
            else -> "Day"
        }
        "$monthShort $day"
    } catch (e: Exception) {
        "Day $index"
    }
}

// Custom animations built entirely with Jetpack Compose Canvas
@Composable
fun WeatherConditionAnimation(
    code: Int,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "weather_anim_transition")

    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    val cloudTranslation by infiniteTransition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cloud_drifting"
    )

    val rainOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 50f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rain_offset"
    )

    val lightningAlpha by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 2000
                0.0f at 0
                0.0f at 1500
                1.0f at 1550
                0.0f at 1600
                1.0f at 1700
                0.0f at 1750
            },
            repeatMode = RepeatMode.Restart
        ),
        label = "lightning_alpha"
    )

    val snowSwing by infiniteTransition.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "snow_swing"
    )

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val centerX = width / 2
        val centerY = height / 2

        when (code) {
            0 -> { // Clear Sky: Spinning yellow sun
                drawCircle(
                    color = Color(0xFFFFD700).copy(alpha = 0.2f),
                    radius = centerX * pulseScale * 1.05f,
                    center = Offset(centerX, centerY)
                )
                // Center
                drawCircle(
                    color = Color(0xFFFFA500),
                    radius = centerX * 0.45f,
                    center = Offset(centerX, centerY)
                )
                // Sun rays spinning
                val rayL = centerX * 0.35f
                val count = 8
                for (i in 0 until count) {
                    val deg = (i * (360f / count) + rotation)
                    val rad = Math.toRadians(deg.toDouble())
                    val cos = Math.cos(rad).toFloat()
                    val sin = Math.sin(rad).toFloat()

                    val sX = centerX + (centerX * 0.55f) * cos
                    val sY = centerY + (centerX * 0.55f) * sin
                    val eX = centerX + (centerX * 0.55f + rayL) * cos
                    val eY = centerY + (centerX * 0.55f + rayL) * sin

                    drawLine(
                        color = Color(0xFFFFD700),
                        start = Offset(sX, sY),
                        end = Offset(eX, eY),
                        strokeWidth = 4f,
                        cap = androidx.compose.ui.graphics.StrokeCap.Round
                    )
                }
            }
            1, 2, 3 -> { // Partly Cloudy: Cloud with peeking sun
                // Peeking Sun
                drawCircle(
                    color = Color(0xFFFFA500),
                    radius = centerX * 0.4f,
                    center = Offset(centerX - centerX * 0.15f, centerY - centerY * 0.15f)
                )

                // Floating cloud
                val cX = centerX + cloudTranslation
                val cY = centerY + (height * 0.12f).toFloat()

                drawCircle(
                    color = Color(0xFF94A3B8),
                    radius = centerX * 0.35f,
                    center = Offset(cX - centerX * 0.22f, cY)
                )
                drawCircle(
                    color = Color(0xFFF1F5F9),
                    radius = centerX * 0.45f,
                    center = Offset(cX, cY - centerY * 0.12f)
                )
                drawCircle(
                    color = Color(0xFFCBD5E1),
                    radius = centerX * 0.35f,
                    center = Offset(cX + centerX * 0.22f, cY)
                )
            }
            45, 48 -> { // Fog: Sliding fog lines
                val cY = centerY - (height * 0.1f).toFloat()
                drawCircle(
                    color = Color(0xFF64748B),
                    radius = centerX * 0.38f,
                    center = Offset(centerX - centerX * 0.18f, cY)
                )
                drawCircle(
                    color = Color(0xFF475569),
                    radius = centerX * 0.4f,
                    center = Offset(centerX + centerX * 0.18f, cY)
                )

                // Horizontal drifting mists
                val mOffset = (cloudTranslation * 0.7f)
                drawLine(
                    color = Color(0xFF94A3B8).copy(alpha = 0.8f),
                    start = Offset(centerX - centerX * 0.65f + mOffset, centerY + centerY * 0.3f),
                    end = Offset(centerX + centerX * 0.55f + mOffset, centerY + centerY * 0.3f),
                    strokeWidth = 5f,
                    cap = androidx.compose.ui.graphics.StrokeCap.Round
                )
                drawLine(
                    color = Color(0xFFE2E8F0).copy(alpha = 0.5f),
                    start = Offset(centerX - centerX * 0.55f - mOffset, centerY + centerY * 0.5f),
                    end = Offset(centerX + centerX * 0.65f - mOffset, centerY + centerY * 0.5f),
                    strokeWidth = 4f,
                    cap = androidx.compose.ui.graphics.StrokeCap.Round
                )
            }
            51, 53, 55, 61, 63, 65, 80, 81, 82 -> { // Rain / Showers: Dark cloud with raindrops
                val cX = centerX
                val cY = centerY - centerY * 0.18f

                drawCircle(
                    color = Color(0xFF334155),
                    radius = centerX * 0.35f,
                    center = Offset(cX - centerX * 0.22f, cY)
                )
                drawCircle(
                    color = Color(0xFF475569),
                    radius = centerX * 0.42f,
                    center = Offset(cX + centerX * 0.1f, cY - centerY * 0.04f)
                )

                // Falling drops
                val sp = rainOffset
                val lines = listOf(
                    Offset(centerX - centerX * 0.3f, centerY + centerY * 0.15f),
                    Offset(centerX, centerY + centerY * 0.22f),
                    Offset(centerX + centerX * 0.3f, centerY + centerY * 0.18f)
                )

                lines.forEachIndexed { i, offset ->
                    val mY = offset.y + (sp * (1f + i * 0.2f))
                    val fY = mY % (height - 4f)

                    if (fY > cY + 8f) {
                        drawLine(
                            color = Color(0xFF3B82F6),
                            start = Offset(offset.x, fY - 10f),
                            end = Offset(offset.x, fY),
                            strokeWidth = 3f,
                            cap = androidx.compose.ui.graphics.StrokeCap.Round
                        )
                    }
                }
            }
            56, 57, 71, 73, 75, 77, 85, 86 -> { // Snow / Frost: White specs swinging
                val cX = centerX
                val cY = centerY - centerY * 0.18f

                drawCircle(
                    color = Color(0xFF475569),
                    radius = centerX * 0.4f,
                    center = Offset(cX, cY)
                )

                val sOffset = rainOffset * 0.55f
                val specs = listOf(
                    Offset(centerX - centerX * 0.32f, centerY + centerY * 0.12f),
                    Offset(centerX - centerX * 0.05f, centerY + centerY * 0.25f),
                    Offset(centerX + centerX * 0.28f, centerY + centerY * 0.15f)
                )

                specs.forEachIndexed { i, pt ->
                    val fY = (pt.y + (sOffset * (0.8f + i * 0.25f))) % (height - 3f)
                    val wX = pt.x + snowSwing * (i - 1f)

                    if (fY > cY + 8f) {
                        drawCircle(
                            color = Color.White,
                            radius = 4f,
                            center = Offset(wX, fY)
                        )
                    }
                }
            }
            95, 96, 99 -> { // Thunderstorm: Flickering lightning bolts
                val cX = centerX
                val cY = centerY - centerY * 0.2f

                drawCircle(
                    color = Color(0xFF1E293B),
                    radius = centerX * 0.35f,
                    center = Offset(cX - centerX * 0.22f, cY)
                )
                drawCircle(
                    color = Color(0xFF0F172A),
                    radius = centerX * 0.42f,
                    center = Offset(cX + centerX * 0.15f, cY)
                )

                // Lightning flash
                if (lightningAlpha > 0.12f) {
                    val bolt = Path().apply {
                        moveTo(centerX, cY + centerY * 0.1f)
                        lineTo(centerX - centerX * 0.12f, centerY + centerY * 0.28f)
                        lineTo(centerX + centerX * 0.08f, centerY + centerY * 0.22f)
                        lineTo(centerX - centerX * 0.04f, centerY + centerY * 0.62f)
                    }
                    drawPath(
                        path = bolt,
                        color = Color(0xFFFFB703).copy(alpha = lightningAlpha),
                        style = Stroke(width = 5f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    )
                }
            }
            else -> { // Default windy breeze
                val drift = cloudTranslation * 1.6f
                drawLine(
                    color = Color(0xFF60A5FA).copy(alpha = 0.6f),
                    start = Offset(centerX - centerX * 0.5f + drift, centerY - centerY * 0.2f),
                    end = Offset(centerX + centerX * 0.5f + drift, centerY - centerY * 0.2f),
                    strokeWidth = 4f,
                    cap = androidx.compose.ui.graphics.StrokeCap.Round
                )
                drawLine(
                    color = Color(0xFFE2E8F0).copy(alpha = 0.4f),
                    start = Offset(centerX - centerX * 0.3f - drift, centerY + centerY * 0.15f),
                    end = Offset(centerX + centerX * 0.4f - drift, centerY + centerY * 0.15f),
                    strokeWidth = 3f,
                    cap = androidx.compose.ui.graphics.StrokeCap.Round
                )
            }
        }
    }
}
