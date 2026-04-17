package com.example.cursovayamobile

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

class WeatherRepository {
    fun loadWeather(cityName: String, countryCode: String? = null): CityWeather {
        if (API_NINJAS_KEY.isBlank()) {
            throw IOException("Укажите Api-Ninjas ключ ")
        }

        val location = loadCityLocation(cityName, API_NINJAS_KEY, countryCode)
        val forecast = loadForecast(location)
        return CityWeather(location = location, forecast = forecast)
    }

    private fun loadCityLocation(
        cityName: String,
        apiKey: String,
        countryCode: String?
    ): CityLocation {
        val url = buildString {
            append(CITY_URL)
            append("?name=${cityName.urlEncode()}")
            if (!countryCode.isNullOrBlank()) {
                append("&country=${countryCode.trim().urlEncode()}")
            }
        }
        val response = request(url, apiKey = apiKey)
        val cities = JSONArray(response)

        if (cities.length() == 0) {
            throw IOException("Город \"$cityName\" не найден")
        }

        val city = cities.getJSONObject(0)
        return CityLocation(
            name = city.optString("name", cityName),
            country = city.optString("country", ""),
            latitude = city.getDouble("latitude"),
            longitude = city.getDouble("longitude")
        )
    }

    private fun loadForecast(location: CityLocation): List<DailyForecast> {
        val url = buildString {
            append(OPEN_METEO_URL)
            append("?latitude=${location.latitude}")
            append("&longitude=${location.longitude}")
            append("&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max")
            append("&timezone=auto")
            append("&forecast_days=7")
        }
        val response = request(url)
        val json = JSONObject(response)

        if (json.optBoolean("error")) {
            throw IOException(json.optString("reason", "Open-Meteo вернул ошибку"))
        }

        val daily = json.getJSONObject("daily")
        val dates = daily.getJSONArray("time")
        val codes = daily.getJSONArray("weather_code")
        val maxTemperatures = daily.getJSONArray("temperature_2m_max")
        val minTemperatures = daily.getJSONArray("temperature_2m_min")
        val precipitation = daily.optJSONArray("precipitation_probability_max")

        return List(dates.length()) { index ->
            DailyForecast(
                date = dates.getString(index),
                weatherCode = codes.getInt(index),
                maxTemperature = maxTemperatures.getDouble(index),
                minTemperature = minTemperatures.getDouble(index),
                precipitationProbability = precipitation?.nullableInt(index)
            )
        }
    }

    private fun request(url: String, apiKey: String? = null): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/json")
            if (!apiKey.isNullOrBlank()) {
                setRequestProperty("X-Api-Key", apiKey.trim())
            }
        }

        return try {
            val statusCode = connection.responseCode
            val stream = if (statusCode in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()

            if (statusCode !in 200..299) {
                throw IOException("HTTP $statusCode: ${body.errorMessageOrFallback()}")
            }

            body
        } finally {
            connection.disconnect()
        }
    }

    private fun String.urlEncode(): String =
        URLEncoder.encode(this, Charsets.UTF_8.name())

    private fun String.errorMessageOrFallback(): String {
        if (isBlank()) return "пустой ответ сервера"
        return runCatching {
            val json = JSONObject(this)
            json.optString("error")
                .ifBlank { json.optString("message") }
                .ifBlank { json.optString("reason") }
                .ifBlank { this }
        }.getOrDefault(this)
    }

    private fun JSONArray.nullableInt(index: Int): Int? =
        if (isNull(index)) null else getInt(index)

    companion object {
        private const val API_KEY_PLACEHOLDER = "Vkn91QQ5qqilIS17257jqt1gOuxP3ALCJMlGI69P"
        private const val API_NINJAS_KEY = API_KEY_PLACEHOLDER
        private const val CITY_URL = "https://api.api-ninjas.com/v1/city"
        private const val OPEN_METEO_URL = "https://api.open-meteo.com/v1/forecast"
    }
}

data class CityWeather(
    val location: CityLocation,
    val forecast: List<DailyForecast>
)

data class CityLocation(
    val name: String,
    val country: String,
    val latitude: Double,
    val longitude: Double
) {
    val subtitle: String
        get() = listOf(name, country)
            .filter { it.isNotBlank() }
            .joinToString(", ")
}

data class DailyForecast(
    val date: String,
    val weatherCode: Int,
    val maxTemperature: Double,
    val minTemperature: Double,
    val precipitationProbability: Int?
) {
    val condition: String
        get() = weatherCode.toWeatherDescription()

    val shortDate: String
        get() = if (date.length >= ISO_DATE_LENGTH) {
            "${date.substring(8, 10)}.${date.substring(5, 7)}"
        } else {
            date
        }

    val temperatureRange: String
        get() = "${maxTemperature.rounded()}° / ${minTemperature.rounded()}°"

    val precipitation: String
        get() = precipitationProbability?.let { "$it%" } ?: "нет данных"

    private fun Double.rounded(): String =
        String.format(Locale.getDefault(), "%.0f", this)

    private companion object {
        const val ISO_DATE_LENGTH = 10
    }
}

private fun Int.toWeatherDescription(): String = when (this) {
    0 -> "Ясно"
    1, 2, 3 -> "Переменная облачность"
    45, 48 -> "Туман"
    51, 53, 55 -> "Морось"
    56, 57 -> "Ледяная морось"
    61, 63, 65 -> "Дождь"
    66, 67 -> "Ледяной дождь"
    71, 73, 75 -> "Снег"
    77 -> "Снежная крупа"
    80, 81, 82 -> "Ливень"
    85, 86 -> "Снегопад"
    95 -> "Гроза"
    96, 99 -> "Гроза с градом"
    else -> "Код погоды $this"
}
