package com.buddyapps.ehreader.ui.common

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.buddyapps.ehreader.domain.model.EhCategory

data class CategoryColors(val container: Color, val content: Color)

fun categoryColors(category: EhCategory, dark: Boolean): CategoryColors = if (dark) {
    when (category) {
        EhCategory.DOUJINSHI -> CategoryColors(Color(0xFF5B3A86), Color(0xFFF3E8FF))
        EhCategory.MANGA -> CategoryColors(Color(0xFF1E4E8C), Color(0xFFE3F0FF))
        EhCategory.ARTIST_CG -> CategoryColors(Color(0xFF0F5C57), Color(0xFFD7F7F3))
        EhCategory.GAME_CG -> CategoryColors(Color(0xFF7A3E12), Color(0xFFFFE6D2))
        EhCategory.WESTERN -> CategoryColors(Color(0xFF7A2448), Color(0xFFFFE0EC))
        EhCategory.NON_H -> CategoryColors(Color(0xFF2F5D32), Color(0xFFE3F6E4))
        EhCategory.IMAGE_SET -> CategoryColors(Color(0xFF3E4C6B), Color(0xFFE6ECF8))
        EhCategory.COSPLAY -> CategoryColors(Color(0xFF6B3A62), Color(0xFFFFE4F6))
        EhCategory.ASIAN_PORN -> CategoryColors(Color(0xFF6E2C2C), Color(0xFFFFE2E0))
        EhCategory.MISC -> CategoryColors(Color(0xFF4A463F), Color(0xFFF4EFE6))
    }
} else {
    when (category) {
        EhCategory.DOUJINSHI -> CategoryColors(Color(0xFFE9D7FF), Color(0xFF3D1D66))
        EhCategory.MANGA -> CategoryColors(Color(0xFFD6E6FF), Color(0xFF123A6B))
        EhCategory.ARTIST_CG -> CategoryColors(Color(0xFFCFF3EF), Color(0xFF0C4541))
        EhCategory.GAME_CG -> CategoryColors(Color(0xFFFFE0C7), Color(0xFF6A320C))
        EhCategory.WESTERN -> CategoryColors(Color(0xFFFFD6E6), Color(0xFF6B1C3C))
        EhCategory.NON_H -> CategoryColors(Color(0xFFD7F0D8), Color(0xFF1E4A22))
        EhCategory.IMAGE_SET -> CategoryColors(Color(0xFFDCE3F4), Color(0xFF243352))
        EhCategory.COSPLAY -> CategoryColors(Color(0xFFF8D7EF), Color(0xFF5A2A52))
        EhCategory.ASIAN_PORN -> CategoryColors(Color(0xFFFFD9D6), Color(0xFF6A2424))
        EhCategory.MISC -> CategoryColors(Color(0xFFE8E2D8), Color(0xFF3E3A34))
    }
}

@Composable
fun CategoryBadge(category: EhCategory, modifier: Modifier = Modifier) {
    val colors = categoryColors(category, isSystemInDarkTheme() || MaterialTheme.colorScheme.background.luminance() < 0.5f)
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = colors.container,
        contentColor = colors.content
    ) {
        Text(
            text = category.displayLabel(),
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

private fun Color.luminance(): Float = (0.2126f * red + 0.7152f * green + 0.0722f * blue)
