package com.glassos.launcher

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun GlassCard(title: String, value: String) {
    Column(
        modifier = Modifier
            .width(145.dp)
            .background(
                Color.White.copy(alpha = 0.17f),
                RoundedCornerShape(25.dp)
            )
            .padding(18.dp)
    ) {
        Text(
            title,
            color = Color.White.copy(alpha = 0.75f),
            fontSize = 11.sp
        )

        Spacer(Modifier.height(12.dp))

        Text(
            value,
            color = Color.White,
            fontSize = 23.sp
        )
    }
}
