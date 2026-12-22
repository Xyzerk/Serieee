package com.seriee.app.ui

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.seriee.app.data.AppThemeMode
import com.seriee.app.data.AppThemeStyle
import com.seriee.app.data.ThemePreset
import com.seriee.app.data.ThemePresetCodec
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MetroThemeTest {

    @After
    fun reset() {
        MetroState.active = false
        MetroColors.setAccent(MetroAccent.Cyan)
    }

    private fun topStartPx(shape: androidx.compose.ui.graphics.Shape): Float =
        (shape as CornerBasedShape).topStart.toPx(Size(200f, 200f), Density(1f))

    @Test
    fun `metro palettes are flat black or white tiles`() {
        val dark = resolvePalette(AppThemeMode.Dark, AppThemeStyle.Metro)
        val light = resolvePalette(AppThemeMode.Light, AppThemeStyle.Metro)

        assertTrue(dark.isMetro)
        assertEquals(Color.Black, dark.bg)
        assertEquals(Color.White, light.bg)
        assertFalse(dark.isLight)
        assertTrue(light.isLight)
        // Metro never outlines, glosses or gradients anything.
        assertEquals(Color.Transparent, dark.border)
        assertNull(dark.gradient)
        assertFalse(dark.isGlass)
        assertFalse(dark.isNeoBrutalist)
    }

    @Test
    fun `accent follows the chosen metro accent`() {
        MetroColors.setAccent(MetroAccent.Crimson)
        val p = resolvePalette(AppThemeMode.Dark, AppThemeStyle.Metro)

        assertEquals(MetroAccent.Crimson.color, p.accent)
        assertEquals(MetroAccent.Crimson.color, p.primary)
    }

    @Test
    fun `there are twenty accents and unknown names fall back to cyan`() {
        assertEquals(20, MetroAccent.entries.size)
        assertEquals(MetroAccent.Cyan, MetroAccent.fromName("nope"))
        assertEquals(MetroAccent.Cyan, MetroAccent.fromName(null))
        assertEquals(MetroAccent.Taupe, MetroAccent.fromName("Taupe"))
    }

    @Test
    fun `rounded shapes go square only while metro is active`() {
        MetroState.active = false
        assertEquals(12f, topStartPx(RoundedCornerShape(12.dp)))
        assertEquals(100f, topStartPx(RoundedCornerShape(50)))

        MetroState.active = true
        assertEquals(0f, topStartPx(RoundedCornerShape(12.dp)))
        assertEquals(0f, topStartPx(RoundedCornerShape(50)))
        assertEquals(0f, topStartPx(RoundedCornerShape(topStart = 8.dp, bottomEnd = 8.dp)))
        assertEquals(0f, topStartPx(SerieeShape.card))
    }

    @Test
    fun `circles become squares in metro but true circles stay round`() {
        MetroState.active = true
        assertEquals(androidx.compose.ui.graphics.RectangleShape, CircleShape)
        assertEquals(100f, topStartPx(TrueCircleShape))
    }

    @Test
    fun `metro accent survives a theme code round trip`() {
        val code = ThemePresetCodec.encode(
            ThemePreset(style = AppThemeStyle.Metro, metroAccent = "Magenta")
        )

        val decoded = ThemePresetCodec.decode(code)!!

        assertEquals(AppThemeStyle.Metro, decoded.style)
        assertEquals("Magenta", decoded.metroAccent)
    }

    @Test
    fun `older theme codes without a metro accent default to cyan`() {
        val legacy = "seriee-theme:1;mode=Dark;style=Classic;accent=FFFFDE59;bg1=FF101828;bg2=FF7C2A64;gradient=1;flat=0"

        assertEquals("Cyan", ThemePresetCodec.decode(legacy)!!.metroAccent)
    }
}
