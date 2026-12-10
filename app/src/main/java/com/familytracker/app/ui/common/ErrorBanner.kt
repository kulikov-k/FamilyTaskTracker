package com.familytracker.app.ui.common

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri

/**
 * Показывает ошибку Firestore понятным текстом. Если в сообщении есть ссылка
 * на создание недостающего индекса (частый случай при первых запросах к
 * новой базе), выводит отдельную кликабельную строку с ней вместо необработанного
 * текста исключения.
 */
@Composable
fun FirestoreErrorBanner(message: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val urlMatch = Regex("https://\\S+").find(message)
    val url = urlMatch?.value

    Card(modifier = modifier.fillMaxWidth().padding(12.dp)) {
        Column(modifier = Modifier.padding(12.dp)) {
            if (url != null) {
                Text(
                    text = "Firestore требует индекс для этого запроса — без него данные не загрузятся.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline, fontWeight = FontWeight.Medium)) {
                            append("Открыть страницу создания индекса")
                        }
                    },
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .clickable { context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) },
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                Text(text = "Ошибка загрузки: $message", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
