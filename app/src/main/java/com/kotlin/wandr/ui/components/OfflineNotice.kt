package com.kotlin.wandr.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kotlin.wandr.ui.theme.WandrTheme

/* The same amber in light and dark mode, so the warning always stands out. */
private val NoticeBackground = Color(0xFFFFEDB3)
private val NoticeBorder = Color(0xFFE0A100)
private val NoticeContent = Color(0xFF4A3500)

/** Warns that the screen is showing saved data because there is no connection. */
@Composable
fun OfflineNotice(message: String, modifier: Modifier = Modifier) {
    Surface(
        color = NoticeBackground,
        contentColor = NoticeContent,
        border = BorderStroke(1.dp, NoticeBorder),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(WandrTheme.spacing.md),
            modifier = Modifier.padding(WandrTheme.spacing.lg),
        ) {
            Icon(Icons.Rounded.CloudOff, contentDescription = null, modifier = Modifier.size(28.dp))
            Text(message, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}
