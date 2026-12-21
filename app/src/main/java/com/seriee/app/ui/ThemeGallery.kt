package com.seriee.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.seriee.app.R
import com.seriee.app.data.GalleryTheme
import com.seriee.app.data.ThemeGallery
import com.seriee.app.data.ThemePreset

/**
 * Built-in curated gallery: live preview per entry. Apply goes through the
 * same strict codec + apply path as a pasted code; Copy puts the entry's
 * code on the clipboard.
 */
@Composable
internal fun ThemeGalleryDialog(
    onApplyCode: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val p = LocalPalette.current
    val clipboard = LocalClipboardManager.current
    var copiedId by remember { mutableStateOf<String?>(null) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(Modifier.fillMaxSize()) {
            SerieeBackground(p)
            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(R.string.theme_gallery_title),
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 4.dp),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = p.text
                    )
                    Box(
                        Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(role = Role.Button, onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = stringResource(R.string.cancel),
                            tint = p.text,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        stringResource(R.string.theme_gallery_hint),
                        fontSize = 12.sp,
                        color = p.muted
                    )
                    ThemeGallery.themes.forEach { entry ->
                        GalleryCard(
                            entry = entry,
                            copied = copiedId == entry.id,
                            onApply = { onApplyCode(entry.code) },
                            onCopy = {
                                clipboard.setText(AnnotatedString(entry.code))
                                copiedId = entry.id
                            }
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun GalleryCard(
    entry: GalleryTheme,
    copied: Boolean,
    onApply: () -> Unit,
    onCopy: () -> Unit
) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(if (p.isNeoBrutalist) 8.dp else 20.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(p.card)
            .border(if (p.isNeoBrutalist) 2.dp else 1.dp, p.border, shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            galleryThemeName(entry.id),
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = p.text
        )
        ThemePreview(presetPreviewPalette(entry.preset))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GalleryAction(
                label = stringResource(R.string.theme_gallery_apply),
                primary = true,
                onClick = onApply
            )
            GalleryAction(
                label = stringResource(
                    if (copied) R.string.theme_code_copied else R.string.theme_gallery_copy
                ),
                primary = false,
                onClick = onCopy
            )
        }
    }
}

@Composable
private fun GalleryAction(label: String, primary: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(if (p.isNeoBrutalist) 6.dp else 10.dp)
    Box(
        Modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(if (primary) p.primary else p.chip)
            .then(if (p.isNeoBrutalist) Modifier.border(2.dp, p.border, shape) else Modifier)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (primary) p.onAccent else p.text
        )
    }
}

/** Localized gallery entry name; ids are pinned by ThemeGalleryTest. */
@Composable
internal fun galleryThemeName(id: String): String = stringResource(
    when (id) {
        "midnight_sakura" -> R.string.theme_gallery_midnight_sakura
        "ocean_depth" -> R.string.theme_gallery_ocean_depth
        "forest_mist" -> R.string.theme_gallery_forest_mist
        "sunset_ember" -> R.string.theme_gallery_sunset_ember
        "lavender_haze" -> R.string.theme_gallery_lavender_haze
        "mono_ink" -> R.string.theme_gallery_mono_ink
        "citrus_pop" -> R.string.theme_gallery_citrus_pop
        "rose_quartz" -> R.string.theme_gallery_rose_quartz
        "deep_space" -> R.string.theme_gallery_deep_space
        "matcha_cream" -> R.string.theme_gallery_matcha_cream
        else -> R.string.theme_gallery_title
    }
)

/** Palette a preset would produce, for previews (no global state touched). */
@Composable
internal fun presetPreviewPalette(preset: ThemePreset): SeriePalette =
    resolvePalette(
        mode = preset.mode,
        style = preset.style,
        systemDark = isSystemInDarkTheme(),
        custom = CustomThemeColors(
            accent = Color(preset.accent.toInt()),
            backgroundStart = Color(preset.backgroundStart.toInt()),
            backgroundEnd = Color(preset.backgroundEnd.toInt()),
            gradient = preset.gradient,
            glass = preset.glass,
            highContrast = preset.highContrast,
            extras = preset.extras
        ),
        reduceTransparency = preset.reduceTransparency
    )
