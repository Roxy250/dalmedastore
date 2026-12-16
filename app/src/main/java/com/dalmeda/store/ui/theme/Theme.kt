package com.dalmeda.store.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = Green40, onPrimary = Color.White,
    primaryContainer = Green90, onPrimaryContainer = Green10,
    secondary = Amber40, onSecondary = Color.White,
    secondaryContainer = Amber90, onSecondaryContainer = Amber30,
    background = Neutral98, onBackground = Neutral10,
    surface = Neutral98, onSurface = Neutral10,
    surfaceVariant = NeutralVariant90, onSurfaceVariant = NeutralVariant30,
    surfaceContainer = Neutral95, surfaceContainerHigh = Neutral90,
    outline = NeutralVariant50, outlineVariant = NeutralVariant80,
    error = Red40, errorContainer = Red90,
)

private val DarkColors = darkColorScheme(
    primary = Green80, onPrimary = Green10,
    primaryContainer = Green30, onPrimaryContainer = Green90,
    secondary = Amber80, onSecondary = Amber30,
    secondaryContainer = Amber40, onSecondaryContainer = Amber90,
    background = Neutral10, onBackground = Neutral90,
    surface = Neutral10, onSurface = Neutral90,
    surfaceVariant = NeutralVariant30, onSurfaceVariant = NeutralVariant80,
    surfaceContainer = Neutral20,
    outline = NeutralVariant50, outlineVariant = NeutralVariant30,
    error = Red80,
)

/** Pure black background; cards are a hair lighter and get an outline (see [AppTheme.outlinedCards]). */
private val AmoledColors = DarkColors.copy(
    background = Color.Black, surface = Color.Black,
    surfaceContainer = Color(0xFF0E0E0E), surfaceContainerHigh = Color(0xFF181818),
    outlineVariant = Color(0xFF3A3F3E),
)

/** Colours with ledger meaning, used consistently on every screen. */
@Immutable
data class LedgerColors(
    val credit: Color,
    val creditContainer: Color,
    val payment: Color,
    val paymentContainer: Color,
)

private val LightLedger = LedgerColors(CreditLight, CreditContainerLight, PaymentLight, PaymentContainerLight)
private val DarkLedger = LedgerColors(CreditDark, CreditContainerDark, PaymentDark, PaymentContainerDark)

val LocalAmoled = staticCompositionLocalOf { false }
val LocalLedgerColors = staticCompositionLocalOf { LightLedger }

/**
 * App theme. Dynamic (wallpaper) colour is deliberately off: every phone in
 * the shop shows the same colours, so staff learn "red = owed, green = paid" once.
 */
@Composable
fun DAlmedaTheme(
    mode: com.dalmeda.store.core.settings.ThemeMode = com.dalmeda.store.core.settings.ThemeMode.LIGHT,
    content: @Composable () -> Unit,
) {
    val darkTheme = mode != com.dalmeda.store.core.settings.ThemeMode.LIGHT
    val amoled = mode == com.dalmeda.store.core.settings.ThemeMode.AMOLED
    CompositionLocalProvider(
        LocalLedgerColors provides if (darkTheme) DarkLedger else LightLedger,
        LocalAmoled provides amoled,
    ) {
        MaterialTheme(
            colorScheme = if (amoled) AmoledColors else if (darkTheme) DarkColors else LightColors,
            typography = AppTypography,
            content = content,
        )
    }
}

/** Shorthand: `AppTheme.ledger.credit` */
object AppTheme {
    val ledger: LedgerColors
        @Composable get() = LocalLedgerColors.current

    /** A thin outline for cards in AMOLED mode (black cards on a black screen would vanish), else none. */
    val cardBorder: androidx.compose.foundation.BorderStroke?
        @Composable get() = if (LocalAmoled.current) {
            androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        } else null
}
