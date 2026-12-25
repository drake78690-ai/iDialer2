package com.example.idialer.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.People
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class DialerTab(val label: String, val icon: ImageVector) {
    KEYPAD("Keypad", Icons.Rounded.Dialpad),
    RECENTS("Recents", Icons.Rounded.History),
    CONTACTS("Contacts", Icons.Rounded.People)
}

@Composable
fun LiquidGlassTabBar(
    selectedTab: DialerTab,
    onTabSelected: (DialerTab) -> Unit,
    isCompacted: Boolean,
    glassAlpha: Float = 0.72f,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(50)
    val glassBorder = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.28f),
            Color.White.copy(alpha = 0.06f)
        )
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = if (isCompacted) 64.dp else 28.dp, vertical = 14.dp)
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .clip(shape)
                .background(Color(0xFF1C1C1E).copy(alpha = glassAlpha))
                .border(1.dp, glassBorder, shape)
                .padding(horizontal = if (isCompacted) 10.dp else 12.dp, vertical = if (isCompacted) 8.dp else 10.dp),
            horizontalArrangement = Arrangement.spacedBy(if (isCompacted) 8.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DialerTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                val contentColor = if (isSelected) Color(0xFF34C759) else Color.White.copy(alpha = 0.65f)

                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (isSelected) Color.White.copy(alpha = 0.12f) else Color.Transparent)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onTabSelected(tab) }
                        .padding(
                            horizontal = if (isCompacted) 14.dp else 18.dp,
                            vertical = if (isCompacted) 6.dp else 8.dp
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = contentColor,
                        modifier = Modifier.size(if (isCompacted) 22.dp else 24.dp)
                    )
                    if (!isCompacted) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            color = contentColor,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}
