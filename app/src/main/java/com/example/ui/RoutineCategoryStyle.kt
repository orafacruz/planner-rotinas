package com.example.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

data class CategoryVisualStyle(
    val key: String,
    val label: String,
    val container: Color,
    val content: Color,
    val accent: Color,
    val chipContainer: Color,
    val chipContent: Color
)

object RoutineCategoryStyle {
    val colorKeys = listOf("mint", "amber", "indigo", "sky", "lavender", "rose")

    val iconOptions: List<Pair<String, String>> = listOf(
        "favorite" to "Saúde",
        "home" to "Casa",
        "work" to "Trabalho",
        "fitness" to "Treino",
        "run" to "Movimento",
        "spa" to "Mente",
        "book" to "Leitura",
        "school" to "Estudo",
        "money" to "Finanças",
        "cafe" to "Pausa",
        "games" to "Lazer",
        "dice" to "Jogos",
        "shopping" to "Rotina",
        "star" to "Geral"
    )

    @Composable
    fun colorsFor(colorKey: String, isDark: Boolean): CategoryVisualStyle {
        val scheme = MaterialTheme.colorScheme
        return when (colorKey) {
            "mint" -> if (isDark) CategoryVisualStyle(
                key = "mint",
                label = "Menta",
                container = Color(0xFF163026),
                content = Color(0xFFC8EFE0),
                accent = Color(0xFF56C596),
                chipContainer = Color(0xFF1E4234),
                chipContent = Color(0xFFA7E8CB)
            ) else CategoryVisualStyle(
                key = "mint",
                label = "Menta",
                container = Color(0xFFE6F4EA),
                content = Color(0xFF0E3D28),
                accent = Color(0xFF148A5E),
                chipContainer = Color(0xFFCDEBD8),
                chipContent = Color(0xFF0F5132)
            )

            "amber" -> if (isDark) CategoryVisualStyle(
                key = "amber",
                label = "Âmbar",
                container = Color(0xFF362812),
                content = Color(0xFFFBE1B5),
                accent = Color(0xFFE8B051),
                chipContainer = Color(0xFF4B3719),
                chipContent = Color(0xFFF6D28B)
            ) else CategoryVisualStyle(
                key = "amber",
                label = "Âmbar",
                container = Color(0xFFFEF3E0),
                content = Color(0xFF4A2E00),
                accent = Color(0xFFC07F1B),
                chipContainer = Color(0xFFF9E0B7),
                chipContent = Color(0xFF6B4200)
            )

            "indigo" -> if (isDark) CategoryVisualStyle(
                key = "indigo",
                label = "Índigo",
                container = Color(0xFF21243D),
                content = Color(0xFFD6DCFF),
                accent = Color(0xFF8C9EFF),
                chipContainer = Color(0xFF2E3357),
                chipContent = Color(0xFFC1CAFF)
            ) else CategoryVisualStyle(
                key = "indigo",
                label = "Índigo",
                container = Color(0xFFE8EAF6),
                content = Color(0xFF1E2252),
                accent = Color(0xFF535AB8),
                chipContainer = Color(0xFFD4D8F0),
                chipContent = Color(0xFF2C3174)
            )

            "sky" -> if (isDark) CategoryVisualStyle(
                key = "sky",
                label = "Azul",
                container = Color(0xFF142B3A),
                content = Color(0xFFC2E7FF),
                accent = Color(0xFF64B5F6),
                chipContainer = Color(0xFF1D3E54),
                chipContent = Color(0xFFA8D8FF)
            ) else CategoryVisualStyle(
                key = "sky",
                label = "Azul",
                container = Color(0xFFE3F2FD),
                content = Color(0xFF0B3554),
                accent = Color(0xFF1E78C2),
                chipContainer = Color(0xFFCBE6FC),
                chipContent = Color(0xFF0D4778)
            )

            "rose" -> if (isDark) CategoryVisualStyle(
                key = "rose",
                label = "Rosa",
                container = Color(0xFF3A1F28),
                content = Color(0xFFFFD8E2),
                accent = Color(0xFFF09AB2),
                chipContainer = Color(0xFF4F2B36),
                chipContent = Color(0xFFFFC1D1)
            ) else CategoryVisualStyle(
                key = "rose",
                label = "Rosa",
                container = Color(0xFFFCE8EE),
                content = Color(0xFF54182B),
                accent = Color(0xFFC04E72),
                chipContainer = Color(0xFFF6D0DC),
                chipContent = Color(0xFF7A223E)
            )

            else -> CategoryVisualStyle(
                key = "lavender",
                label = "Lavanda",
                container = scheme.primaryContainer,
                content = scheme.onPrimaryContainer,
                accent = scheme.primary,
                chipContainer = scheme.secondaryContainer,
                chipContent = scheme.onSecondaryContainer
            )
        }
    }

    fun iconFor(iconKey: String): ImageVector = when (iconKey) {
        "favorite" -> Icons.Default.Favorite
        "home" -> Icons.Default.Home
        "work" -> Icons.Default.Work
        "fitness" -> Icons.Default.FitnessCenter
        "run" -> Icons.Default.DirectionsRun
        "spa" -> Icons.Default.SelfImprovement
        "book" -> Icons.Default.Book
        "school" -> Icons.Default.School
        "money" -> Icons.Default.AttachMoney
        "cafe" -> Icons.Default.LocalCafe
        "games" -> Icons.Default.SportsEsports
        "dice" -> Icons.Default.Casino
        "shopping" -> Icons.Default.ShoppingBag
        else -> Icons.Default.Star
    }

    @Composable
    fun avoidanceColors(isDark: Boolean): Triple<Color, Color, Color> {
        return if (isDark) {
            Triple(
                Color(0xFF382228), // soft dark rose card background
                Color(0xFF7A4452), // subtle border
                Color(0xFFF2B8C6)  // badge/label text
            )
        } else {
            Triple(
                Color(0xFFFDF2F4), // soft light rose card background
                Color(0xFFE8B4BC), // subtle border
                Color(0xFF9E2B3E)  // badge/label text
            )
        }
    }

    @Composable
    fun avoidanceBadgeContainer(isDark: Boolean): Color {
        return if (isDark) Color(0xFF5A2B36) else Color(0xFFF8D7DC)
    }
}
