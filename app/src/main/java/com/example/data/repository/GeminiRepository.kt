package com.example.data.repository

import com.example.BuildConfig
import com.example.data.api.ContentPart
import com.example.data.api.GeminiRequest
import com.example.data.api.PartText
import com.example.data.api.RetrofitClients
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class GeminiRepository {
    suspend fun getWeatherAdvice(
        cityName: String,
        startTimeStr: String,
        endTimeStr: String,
        tempMin: Double,
        tempMax: Double,
        avgHumidity: Double,
        maxWind: Double,
        maxRainProb: Double,
        conditionDesc: String
    ): String = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext "• Outfit: Suggest layering as API key is inactive.\n• Activity: Outdoor planning verification requires AI connectivity.\n• Tip: Configure GEMINI_API_KEY in the Secrets panel to activate Aura AI Weather Advice!"
        }

        val prompt = """
            You are Aura, an elite AI meteorological advisor. 
            Provide a hyper-focused, brief, and incredibly practical suggestion for the weather in $cityName for the selected range: $startTimeStr to $endTimeStr.
            Metrics during this specific time range:
            - Temperature: ${String.format("%.1f", tempMin)}°C to ${String.format("%.1f", tempMax)}°C
            - Average Humidity: ${String.format("%.1f", avgHumidity)}%
            - Wind Speed (max): ${String.format("%.1f", maxWind)} km/h
            - Precipitation Chance (max): ${String.format("%.1f", maxRainProb)}%
            - Overall conditions: $conditionDesc

            Format instructions:
            Output exactly 2-3 short, modern, highly scanner-friendly bullet points (keep total words under 65).
            Bullet 1: Direct outfit suggestion based on temperatures and wind.
            Bullet 2: Plan verification (e.g. outdoor exercise, commute, cozy indoor) with a professional touch.
            Bullet 3: Safety recommendation (e.g. hydration, sunscreen, wind/rain hazard).
            Do not include any greeting or conversational filler.
        """.trimIndent()

        val request = GeminiRequest(
            contents = listOf(
                ContentPart(parts = listOf(PartText(text = prompt)))
            )
        )

        try {
            val response = RetrofitClients.geminiService.generateContent(apiKey = apiKey, request = request)
            response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text 
                ?: "• Aura advice is ready.\n• Please re-evaluate coordinates.\n• Check network."
        } catch (e: Exception) {
            "• Meteorological advice is currently resting.\n• Offline fallback triggered.\n• Re-run query to fetch updated micro-advisory."
        }
    }
}
