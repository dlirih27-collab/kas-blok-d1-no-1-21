package com.example.ui.theme

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class ThemeMode(val label: String) {
  SYSTEM("Sistem"),
  LIGHT("Terang"),
  DARK("Gelap");

  companion object {
    fun fromRaw(raw: String?): ThemeMode =
      entries.firstOrNull { it.name == raw } ?: SYSTEM
  }
}

object ThemePreferences {
  private const val PREFS_NAME = "kas_blok_d1_theme_prefs"
  private const val KEY_THEME_MODE = "theme_mode"

  fun load(context: Context): ThemeMode {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    return ThemeMode.fromRaw(prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name))
  }

  fun save(context: Context, mode: ThemeMode) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .putString(KEY_THEME_MODE, mode.name)
      .apply()
  }
}

private val DarkColorScheme =
  darkColorScheme(
    primary = Emerald400,
    onPrimary = Emerald900,
    primaryContainer = Emerald800,
    onPrimaryContainer = Emerald100,
    secondary = Teal600,
    onSecondary = PureWhite,
    secondaryContainer = Slate800,
    onSecondaryContainer = Teal100,
    tertiary = Amber600,
    onTertiary = PureWhite,
    error = Coral400,
    onError = Slate950,
    background = Slate950,
    onBackground = Color(0xFFECF2EF),
    surface = Slate900,
    onSurface = Color(0xFFECF2EF),
    surfaceVariant = Slate800,
    onSurfaceVariant = Slate400,
    outline = Color(0xFF283C33),
    outlineVariant = Color(0xFF1F3029),
  )

private val LightColorScheme =
  lightColorScheme(
    primary = Emerald800,
    onPrimary = PureWhite,
    primaryContainer = Emerald100,
    onPrimaryContainer = Emerald900,
    secondary = Teal600,
    onSecondary = PureWhite,
    secondaryContainer = Teal100,
    onSecondaryContainer = Emerald900,
    tertiary = Amber600,
    onTertiary = PureWhite,
    error = Coral600,
    onError = PureWhite,
    background = AlabasterBg,
    onBackground = Color(0xFF0F1F1A),
    surface = PureWhite,
    onSurface = Color(0xFF0F1F1A),
    surfaceVariant = Color(0xFFEAF1EE),
    onSurfaceVariant = Slate600,
    outline = Slate200,
    outlineVariant = Color(0xFFE7EFEC),
  )

private val BankingShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )

@Composable
fun KasBlokD1Theme(
  themeMode: ThemeMode = ThemeMode.SYSTEM,
  darkTheme: Boolean =
    when (themeMode) {
      ThemeMode.SYSTEM -> isSystemInDarkTheme()
      ThemeMode.LIGHT -> false
      ThemeMode.DARK -> true
    },
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

  MaterialTheme(
    colorScheme = colorScheme,
    typography = Typography,
    shapes = BankingShapes,
    content = content,
  )
}
