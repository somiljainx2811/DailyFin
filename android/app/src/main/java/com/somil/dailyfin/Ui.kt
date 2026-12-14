package com.somil.dailyfin

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Bg = Color(0xFF0F1713)
val Surface1 = Color(0xFF1A251F)
val Hero = Color(0xFF1B4632)
val Accent = Color(0xFF7FCB9B)
val Lime = Color(0xFFD6EBB1)
val Soft = Color(0xFF24392C)
val Muted = Color(0xFF93A496)
val Palette = darkColorScheme(primary = Accent, onPrimary = Bg, background = Bg, surface = Bg,
    surfaceVariant = Soft, secondaryContainer = Soft, onBackground = Color(0xFFE8F0E9), onSurface = Color(0xFFE8F0E9))

@Composable fun Txt(s: String, size: Int = 13, color: Color = Color.Unspecified, bold: Boolean = false, m: Modifier = Modifier) =
    Text(s, m, color = color, fontSize = size.sp, lineHeight = (size * 1.35f).sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)

@Composable fun Panel(color: Color = Surface1, content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(color).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp), content = content)

@Composable fun Chip(s: String, on: Boolean, click: () -> Unit) =
    Txt(s, 12, if (on) Bg else Accent, true, Modifier.clip(RoundedCornerShape(50)).background(if (on) Accent else Soft)
        .clickable(onClick = click).padding(horizontal = 12.dp, vertical = 7.dp))

@Composable fun IconBox(icon: ImageVector) =
    Box(Modifier.clip(RoundedCornerShape(12.dp)).background(Soft).padding(9.dp)) { Icon(icon, null, Modifier.size(19.dp), Accent) }

@Composable fun ItemRow(icon: ImageVector, title: String, sub: String, end: String) =
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        IconBox(icon)
        Column(Modifier.weight(1f)) { Txt(title, bold = true); Txt(sub, 11, Muted) }
        Txt(end, bold = true)
    }

@Composable fun Bar(title: String, value: Long, max: Long) {
    Row { Txt(title, bold = true, m = Modifier.weight(1f)); Txt("${rs(value)} / ${rs(max)}", 12, Accent, true) }
    LinearProgressIndicator(progress = { if (max > 0) (value.toFloat() / max).coerceIn(0f, 1f) else 0f },
        modifier = Modifier.fillMaxWidth(), color = Accent, trackColor = Soft)
}

@Composable fun Field(label: String, value: String, m: Modifier = Modifier.fillMaxWidth(), number: Boolean = false, set: (String) -> Unit) =
    OutlinedTextField(value, set, m, label = { Text(label) }, singleLine = true, shape = RoundedCornerShape(14.dp),
        keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Decimal else KeyboardType.Text))

@Composable fun Main(label: String, action: () -> Unit) =
    Button(action, Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp)) { Text(label, fontWeight = FontWeight.Bold) }

@Composable fun Delete(label: String = "Delete", action: () -> Unit) {
    var sure by remember { mutableStateOf(false) }
    TextButton({ if (sure) action() else sure = true }) { Text(if (sure) "Confirm?" else label, fontSize = 12.sp) }
}
