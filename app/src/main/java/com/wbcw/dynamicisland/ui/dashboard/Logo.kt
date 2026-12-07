package com.wbcw.dynamicisland.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wbcw.dynamicisland.ui.theme.Wbcw

/** WBCW mark: a violet tile with a black island pill and its camera dot, followed by the wordmark. */
@Composable
fun WbcwLogo(modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(13.dp))
                .background(Brush.linearGradient(listOf(Wbcw.VioletDeep, Wbcw.Violet))),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(width = 30.dp, height = 11.dp).clip(RoundedCornerShape(6.dp)).background(Color.Black)) {
                Box(
                    Modifier.align(Alignment.CenterEnd).padding(end = 3.dp).size(4.dp).clip(CircleShape).background(Wbcw.VioletLight)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text("WBCW", fontSize = 20.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp, color = MaterialTheme.colorScheme.onBackground)
            Text("Dynamic Island", fontSize = 12.sp, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Medium)
        }
    }
}
