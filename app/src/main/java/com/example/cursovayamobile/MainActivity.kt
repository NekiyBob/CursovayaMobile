package com.example.cursovayamobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.cursovayamobile.ui.theme.CursovayaTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CursovayaTheme {
                WeatherApp()
            }
        }
    }
}

@Composable
private fun WeatherApp(repository: WeatherRepository = remember { WeatherRepository() }) {
    val scope = rememberCoroutineScope()
    var cityName by rememberSaveable { mutableStateOf("") }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var activeRequestId by remember { mutableLongStateOf(0L) }
    var currentCard by remember { mutableStateOf<CityForecastCard?>(null) }

    fun loadCity(query: String) {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isBlank()) {
            infoMessage = "Введите название города"
            return
        }

        infoMessage = null
        activeRequestId += 1
        val requestId = activeRequestId
        currentCard = CityForecastCard(
            requestId = requestId,
            title = trimmedQuery,
            query = trimmedQuery,
            state = ForecastState.Loading
        )
        cityName = ""

        scope.launch {
            val forecastState = runCatching {
                withContext(Dispatchers.IO) {
                    repository.loadWeather(trimmedQuery)
                }
            }.fold(
                onSuccess = { ForecastState.Ready(it) },
                onFailure = { ForecastState.Failed(it.readableMessage()) }
            )

            if (currentCard?.requestId == requestId) {
                currentCard = currentCard?.copy(state = forecastState)
            }
        }
    }

    WeatherScreen(
        cityName = cityName,
        infoMessage = infoMessage,
        currentCard = currentCard,
        onCityNameChange = { cityName = it },
        onShowCity = { loadCity(cityName) },
        onRetry = { card -> loadCity(card.query) }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WeatherScreen(
    cityName: String,
    infoMessage: String?,
    currentCard: CityForecastCard?,
    onCityNameChange: (String) -> Unit,
    onShowCity: () -> Unit,
    onRetry: (CityForecastCard) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Прогноз погоды") })
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Выберите город",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Введите название города, чтобы получить прогноз на 7 дней.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = cityName,
                        onValueChange = onCityNameChange,
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        label = { Text("Город") },
                        placeholder = { Text("Например, Samara") }
                    )
                    Button(onClick = onShowCity) {
                        Text("Показать")
                    }
                }
            }

            if (infoMessage != null) {
                item {
                    Text(
                        text = infoMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            item {
                if (currentCard == null) {
                    EmptyState()
                } else {
                    CityWeatherCard(
                        card = currentCard,
                        onRetry = { onRetry(currentCard) }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun EmptyState() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Город не выбран",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Введите город и нажмите \"Показать\".",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CityWeatherCard(
    card: CityForecastCard,
    onRetry: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = card.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = when (val state = card.state) {
                    is ForecastState.Ready -> state.weather.location.subtitle
                    is ForecastState.Failed -> "Не удалось загрузить прогноз"
                    ForecastState.Loading -> "Загрузка прогноза"
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            when (val state = card.state) {
                ForecastState.Loading -> {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                is ForecastState.Failed -> {
                    Text(
                        text = state.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedButton(onClick = onRetry) {
                        Text("Повторить")
                    }
                }

                is ForecastState.Ready -> {
                    ForecastTable(forecast = state.weather.forecast)
                }
            }
        }
    }
}

@Composable
private fun ForecastTable(forecast: List<DailyForecast>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            TableHeader(text = "Дата", modifier = Modifier.width(56.dp))
            TableHeader(text = "Погода", modifier = Modifier.weight(1f))
            TableHeader(text = "Темп.", modifier = Modifier.width(76.dp))
            TableHeader(text = "Осадки", modifier = Modifier.width(64.dp))
        }
        HorizontalDivider()
        forecast.forEach { day ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = day.shortDate,
                    modifier = Modifier.width(56.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = day.condition,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = day.temperatureRange,
                    modifier = Modifier.width(76.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = day.precipitation,
                    modifier = Modifier.width(64.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
private fun TableHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.SemiBold
    )
}

private fun Throwable.readableMessage(): String =
    message?.takeIf { it.isNotBlank() } ?: "Неизвестная ошибка"

private data class CityForecastCard(
    val requestId: Long,
    val title: String,
    val query: String,
    val state: ForecastState
)

private sealed interface ForecastState {
    data object Loading : ForecastState
    data class Ready(val weather: CityWeather) : ForecastState
    data class Failed(val message: String) : ForecastState
}

@Preview(showBackground = true)
@Composable
private fun WeatherScreenPreview() {
    CursovayaTheme {
        WeatherScreen(
            cityName = "Samara",
            infoMessage = null,
            currentCard = CityForecastCard(
                requestId = 1,
                title = "Самара",
                query = "Samara",
                state = ForecastState.Ready(
                    CityWeather(
                        location = CityLocation("Samara", "RU", 53.2, 50.15),
                        forecast = listOf(
                            DailyForecast("2026-04-17", 1, 18.0, 7.0, 10),
                            DailyForecast("2026-04-18", 61, 14.0, 6.0, 45)
                        )
                    )
                )
            ),
            onCityNameChange = {},
            onShowCity = {},
            onRetry = {}
        )
    }
}
