package com.tailgunner450.app

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.tailgunner450.app.ui.PhoneTypography
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Locks the phone app to one type system and one card-copy rhythm across all 16 themes. Theme
 * palettes may change colour and artwork, but not the app's font family or how its text wraps
 * (the per-theme ThemeFace stays a dash-renderer clock choice only).
 */
class PhoneTypographyTest {

    @Test
    fun everyPhoneTextStyleUsesTheOneUnifiedFontFamily() {
        val styles = listOf(
            "displaySmall" to PhoneTypography.displaySmall,
            "headlineMedium" to PhoneTypography.headlineMedium,
            "headlineSmall" to PhoneTypography.headlineSmall,
            "titleLarge" to PhoneTypography.titleLarge,
            "titleMedium" to PhoneTypography.titleMedium,
            "bodyLarge" to PhoneTypography.bodyLarge,
            "bodyMedium" to PhoneTypography.bodyMedium,
            "bodySmall" to PhoneTypography.bodySmall,
            "labelMedium" to PhoneTypography.labelMedium,
            "labelSmall" to PhoneTypography.labelSmall
        )
        for ((name, style) in styles) {
            assertEquals("$name must use the single phone sans family", FontFamily.SansSerif, style.fontFamily)
            assertTrue("$name needs a positive size", (style.fontSize.value) > 0f)
        }
        // The hierarchy is carried by weight, not by swapping families.
        assertEquals(FontWeight.Black, PhoneTypography.headlineMedium.fontWeight)
        assertEquals(FontWeight.Bold, PhoneTypography.headlineSmall.fontWeight)
        assertEquals(FontWeight.SemiBold, PhoneTypography.titleMedium.fontWeight)
        assertEquals(FontWeight.SemiBold, PhoneTypography.labelMedium.fontWeight)
        assertEquals(FontWeight.Normal, PhoneTypography.bodySmall.fontWeight)
    }

    @Test
    fun everyThemeBlurbFitsTwoCardLinesWithoutEllipsis() {
        for (theme in DashThemes.all) {
            assertTrue("${theme.id} blurb is blank", theme.blurb.isNotBlank())
            assertTrue(
                "${theme.id} blurb is ${theme.blurb.length} chars and would truncate on a theme card: '${theme.blurb}'",
                theme.blurb.length <= 46
            )
            assertTrue("${theme.id} blurb should be one clean sentence", '\n' !in theme.blurb)
            assertTrue("${theme.id} blurb lost its em dash separator", '\u2014' in theme.blurb)
            assertTrue("${theme.id} blurb contains a placeholder/question mark", '?' !in theme.blurb)
        }
    }

    @Test
    fun everyCatalogueThemeStillKeepsItsDashClockFace() {
        // Consistency is a phone-UI rule only: the dash stream keeps all five display faces.
        assertEquals(ThemeFace.entries.toSet(), DashThemes.all.map { it.face }.toSet())
    }
}
