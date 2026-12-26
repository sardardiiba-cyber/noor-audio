package ir.noor.audio.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import ir.noor.audio.ui.theme.Noor

val CardShape = RoundedCornerShape(20.dp)

@Composable
fun NoorCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    highlighted: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = Noor.colors
    Surface(
        modifier = modifier.clip(CardShape).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        color = if (highlighted) c.surfaceHigh else c.surface,
        shape = CardShape,
        border = BorderStroke(1.dp, if (highlighted) c.gold.copy(alpha = .55f) else c.outline)
    ) {
        Column(content = content)
    }
}

@Composable
fun TopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {}
) {
    val c = Noor.colors
    Row(
        modifier.fillMaxWidth().padding(start = if (onBack == null) 20.dp else 8.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "بازگشت", tint = c.gold) }
            Spacer(Modifier.width(4.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        actions()
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        StarMark(Modifier.size(12.dp), filled = true)
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.titleMedium, color = Noor.colors.text, modifier = Modifier.weight(1f))
        trailing()
    }
}

@Composable
fun GoldButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true) {
    val c = Noor.colors
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = c.gold, contentColor = c.onGold)
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, maxLines = 1)
    }
}

@Composable
fun LineButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val c = Noor.colors
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, c.gold.copy(alpha = .5f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = c.gold)
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, maxLines = 1)
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: () -> Unit = {}
) {
    val c = Noor.colors
    Column(
        modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(width = 112.dp, height = 132.dp)
                .background(Brush.verticalGradient(listOf(c.surfaceHigh, c.surface)), ArchShape(18.dp))
                .border(1.dp, c.gold.copy(alpha = .45f), ArchShape(18.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = c.gold, modifier = Modifier.padding(top = 20.dp).size(44.dp))
        }
        Text(title, style = MaterialTheme.typography.titleMedium, color = c.text, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 20.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = c.textMuted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
        if (actionLabel != null) GoldButton(actionLabel, onAction, Modifier.padding(top = 18.dp))
    }
}

@Composable
fun Banner(icon: ImageVector, text: String, modifier: Modifier = Modifier, isError: Boolean = false, action: String? = null, onAction: () -> Unit = {}) {
    val c = Noor.colors
    val tone = if (isError) c.danger else c.gold
    Row(
        modifier.fillMaxWidth()
            .background(tone.copy(alpha = .12f), RoundedCornerShape(14.dp))
            .border(1.dp, tone.copy(alpha = .35f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = tone, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = c.text, modifier = Modifier.weight(1f).padding(vertical = 4.dp))
        if (action != null) TextButton(onClick = onAction) { Text(action, color = tone) }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    body: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = Noor.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceHigh,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(body, color = c.textMuted) },
        confirmButton = {
            TextButton(onClick = { onConfirm(); onDismiss() }) { Text(confirm, color = c.danger) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف", color = c.gold) } }
    )
}

@Composable
fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = Noor.colors
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        shape = CircleShape,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = c.surface,
            labelColor = c.textMuted,
            selectedContainerColor = c.gold,
            selectedLabelColor = c.onGold
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = c.outline,
            selectedBorderColor = Color.Transparent
        )
    )
}

@Composable
fun SearchField(value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier) {
    val c = Noor.colors
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        placeholder = { Text(hint, color = c.textMuted) },
        leadingIcon = { Icon(Icons.Rounded.Search, null, tint = c.gold) },
        trailingIcon = if (value.isEmpty()) null else {
            { IconButton(onClick = { onChange("") }) { Icon(Icons.Rounded.Close, "پاک کردن جست‌وجو", tint = c.textMuted) } }
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = c.surface,
            unfocusedContainerColor = c.surface,
            focusedBorderColor = c.gold.copy(alpha = .7f),
            unfocusedBorderColor = c.outline,
            cursorColor = c.gold
        )
    )
}

/** Square cover: the image when there is one, otherwise an icon on an emerald tile. */
@Composable
fun Cover(model: String, icon: ImageVector, size: Dp, modifier: Modifier = Modifier) {
    val c = Noor.colors
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier.size(size).clip(shape)
            .background(Brush.linearGradient(listOf(c.emerald.copy(alpha = if (c.isDark) .55f else .18f), c.surfaceHigh)))
            .border(1.dp, c.outline, shape),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = c.gold, modifier = Modifier.size(size * 0.46f))
        if (model.isNotBlank()) {
            AsyncImage(model, null, Modifier.size(size), contentScale = ContentScale.Crop)
        }
    }
}
