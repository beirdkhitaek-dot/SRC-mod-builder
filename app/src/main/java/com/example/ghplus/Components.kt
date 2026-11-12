package com.example.ghplus

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val GlassShape = RoundedCornerShape(16.dp)
val CardShape  = RoundedCornerShape(12.dp)
val PillShape  = RoundedCornerShape(50)

val NeonGradient   = Brush.horizontalGradient(listOf(Purple, Blue, Cyan))
val PurpleGradient = Brush.horizontalGradient(listOf(Purple, Blue))
val GreenGradient  = Brush.horizontalGradient(listOf(NeonGreen, Cyan))

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val base = Modifier
        .background(Surface1.copy(alpha = 0.6f), GlassShape)
        .border(1.dp, GlassStroke, GlassShape)
        .then(modifier)
    Column(
        modifier = if (onClick != null) base.clip(GlassShape).clickable(onClick = onClick) else base,
        content = content
    )
}

@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(PillShape)
            .background(if (enabled) NeonGradient else Brush.horizontalGradient(listOf(TextMuted, TextMuted)))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 24.dp)
        ) {
            icon?.let { Icon(it, null, tint = TextPrimary, modifier = Modifier.size(18.dp)) }
            Text(text, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        }
    }
}

@Composable
fun GlowDot(color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
fun StatusBadge(text: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .background(color.copy(alpha = 0.12f), PillShape)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        GlowDot(color)
        Text(text, color = color, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun SectionHeader(title: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        if (action != null && onAction != null) {
            Text(
                action,
                color = Cyan,
                fontSize = 13.sp,
                modifier = Modifier.clickable(onClick = onAction)
            )
        }
    }
}

data class NavItem(val route: String, val icon: ImageVector, val label: String)

val navItems = listOf(
    NavItem("repos",    Icons.Default.FolderOpen,       "Repos"),
    NavItem("actions",  Icons.Default.PlayCircle,        "Actions"),
    NavItem("prs",      Icons.Default.MergeType,         "PRs"),
    NavItem("search",   Icons.Default.Search,            "Search"),
    NavItem("profile",  Icons.Default.Person,            "Profile"),
)

@Composable
fun BottomNav(current: String, onSelect: (String) -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .background(Surface0.copy(alpha = 0.95f))
            .border(width = 1.dp, color = GlassStroke, shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            navItems.forEach { item ->
                val active = current == item.route
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelect(item.route) }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Box(
                        Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(if (active) Purple.copy(alpha = 0.2f) else Color.Transparent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            item.icon, null,
                            tint = if (active) Cyan else TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        item.label,
                        color = if (active) Cyan else TextMuted,
                        fontSize = 10.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

@Composable
fun TopBar(title: String, subtitle: String? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 22.sp)
            if (subtitle != null)
                Text(subtitle, color = TextSecondary, fontSize = 13.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), content = actions)
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, subtitle: String) {
    Column(
        Modifier.fillMaxWidth().padding(40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, null, tint = TextMuted, modifier = Modifier.size(48.dp))
        Text(title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        Text(subtitle, color = TextSecondary, fontSize = 13.sp)
    }
}

@Composable
fun ErrorBanner(message: String, onDismiss: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(NeonRed.copy(alpha = 0.12f), CardShape)
            .border(1.dp, NeonRed.copy(alpha = 0.3f), CardShape)
            .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.ErrorOutline, null, tint = NeonRed, modifier = Modifier.size(16.dp))
            Text(message, color = NeonRed, fontSize = 13.sp, modifier = Modifier.weight(1f))
        }
        Icon(Icons.Default.Close, null, tint = NeonRed,
            modifier = Modifier.size(16.dp).clickable(onClick = onDismiss))
    }
}
