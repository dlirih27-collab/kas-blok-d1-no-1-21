package com.example.ui.theme

import android.app.Activity
import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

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
    primary = JagoGoldBright,
    onPrimary = JagoInk,
    primaryContainer = Color(0xFF3D2D0A),
    onPrimaryContainer = Color(0xFFFDE68A),
    secondary = Emerald400,
    onSecondary = JagoInk,
    secondaryContainer = Color(0xFF0F352A),
    onSecondaryContainer = Emerald100,
    tertiary = Color(0xFFA78BFA),
    onTertiary = JagoInk,
    tertiaryContainer = Color(0xFF2D1E4F),
    onTertiaryContainer = JagoPurpleSoft,
    error = Coral400,
    onError = Slate950,
    background = Slate950,
    onBackground = Color(0xFFF1F5F9),
    surface = Slate900,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Slate800,
    onSurfaceVariant = Slate400,
    outline = Color(0xFF2C3447),
    outlineVariant = Color(0xFF22293A),
  )

private val LightColorScheme =
  lightColorScheme(
    primary = JagoInk,
    onPrimary = PureWhite,
    primaryContainer = JagoGoldSoft,
    onPrimaryContainer = Color(0xFF78350F),
    secondary = Emerald600,
    onSecondary = PureWhite,
    secondaryContainer = Emerald100,
    onSecondaryContainer = Emerald900,
    tertiary = JagoPurple,
    onTertiary = PureWhite,
    tertiaryContainer = JagoPurpleSoft,
    onTertiaryContainer = Color(0xFF4C1D95),
    error = Coral600,
    onError = PureWhite,
    background = AlabasterBg,
    onBackground = JagoInk,
    surface = PureWhite,
    onSurface = JagoInk,
    surfaceVariant = Color(0xFFECEFF4),
    onSurfaceVariant = Slate600,
    outline = Slate200,
    outlineVariant = Color(0xFFE6EAF0),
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
  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window
      if (window != null) {
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = !darkTheme
        controller.isAppearanceLightNavigationBars = !darkTheme
      }
    }
  }

  MaterialTheme(
    colorScheme = colorScheme,
    typography = Typography,
    shapes = BankingShapes,
    content = content,
  )
}
