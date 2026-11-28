package com.ecoceipt.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.painterResource
import com.ecoceipt.app.R
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import java.util.Locale

val Mint = Color(0xFFDDF3EF)
val Teal = Color(0xFF117970)
val DarkTeal = Color(0xFF0F6865)
val Ink = Color(0xFF263238)
val Muted = Color(0xFF5A686C)
val Danger = Color(0xFF9C1C14)
val Warning = Color(0xFFE08E26)
val SafeGreen = Color(0xFF16A34A)
val LightGray = Color(0xFFE6ECEC)
val Round = RoundedCornerShape(16.dp)
fun rupiah(amount: Long) = "Rp" + NumberFormat.getIntegerInstance(Locale.forLanguageTag("id-ID")).format(amount)
fun decimal(number: Double) = String.format(Locale.forLanguageTag("id-ID"), "%.2f", number)

@Composable fun EcoceiptTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = lightColorScheme(primary = DarkTeal, secondary = Teal, background = Mint,
        surface = Color.White, onSurface = Ink, onBackground = Ink, error = Danger,
        onPrimary = Color.White, onSecondary = Color.White,
        primaryContainer = Mint, onPrimaryContainer = DarkTeal,
        secondaryContainer = Mint, onSecondaryContainer = DarkTeal,
        surfaceVariant = LightGray, onSurfaceVariant = Muted,
        surfaceContainer = Color.White, surfaceContainerHigh = Color.White,
        outline = Muted, outlineVariant = LightGray,
        errorContainer = Color(0xFFFDE8E6), onErrorContainer = Danger), content = content)
}
@Composable fun Label(text: String, size: Int = 14, color: Color = Ink, bold: Boolean = false, modifier: Modifier = Modifier) {
    Text(text, modifier, color = color, fontSize = size.sp, lineHeight = (size + 4).sp,
        fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal)
}
@Composable fun Panel(modifier: Modifier = Modifier, color: Color = Color.White, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().background(color, Round).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
}
@Composable fun Action(text: String, enabled: Boolean = true, secondary: Boolean = false, framed: Boolean = false, onClick: () -> Unit) {
    Button(onClick, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = enabled, shape = Round,
        border = if (framed) BorderStroke(1.5.dp, if (enabled) DarkTeal else LightGray) else null,
        colors = ButtonDefaults.buttonColors(containerColor = if (secondary) Color.White else DarkTeal,
            contentColor = if (secondary) DarkTeal else Color.White)) {
        Text(text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}
@Composable fun Link(text: String, onClick: () -> Unit, color: Color = DarkTeal) {
    TextButton(onClick, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)) { Label(text, 12, color, true) }
}
@Composable fun Filters(labels: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEach { label ->
            FilterChip(selected = label == selected, onClick = { onSelect(label) },
                label = { Label(label, 12, if (label == selected) Color.White else Muted, label == selected) },
                shape = Round, border = null,
                colors = FilterChipDefaults.filterChipColors(containerColor = LightGray, selectedContainerColor = Teal))
        }
    }
}
@Composable fun FilterButton(active: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(56.dp).background(Teal, Round), contentAlignment = Alignment.Center) {
        IconButton(onClick = onClick, modifier = Modifier.fillMaxSize()) {
            Icon(painterResource(R.drawable.ic_filter), "Buka filter", Modifier.size(24.dp), tint = Color.White)
        }
        if (active) Box(Modifier.size(8.dp).align(Alignment.TopEnd).background(Color.White, CircleShape))
    }
}
@Composable fun FilterSearchField(value: String, onChange: (String) -> Unit, placeholder: String,
    active: Boolean, onFilter: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f)) { SearchField(value, onChange, placeholder) }
        FilterButton(active, onFilter)
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun FilterSheet(onDismiss: () -> Unit, onReset: () -> Unit, onApply: () -> Unit,
    content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color.White) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                Label("Filter", 18, bold = true)
                Link("Reset", onReset, Muted)
            }
            Column(Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
            Action("Tampilkan hasil", onClick = onApply)
            Spacer(Modifier.height(12.dp))
        }
    }
}
@Composable fun KeyValue(key: String, value: String, color: Color = Ink) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Label(key, modifier = Modifier.weight(1f)); Label(value, color = color, bold = true)
    }
}
@Composable fun Badge(text: String, danger: Boolean = false) {
    Box(Modifier.background(if (danger) Color(0xFFFDE8E6) else LightGray, RoundedCornerShape(99.dp))
        .padding(horizontal = 10.dp, vertical = 3.dp)) { Label(text, 11, if (danger) Danger else Muted, true) }
}
@Composable fun Empty(title: String, message: String, icon: Int = R.drawable.ic_stock, action: (@Composable () -> Unit)? = null) {
    Panel {
        Column(Modifier.fillMaxWidth().padding(vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(56.dp).background(Mint, Round), contentAlignment = Alignment.Center) {
                Icon(painterResource(icon), null, Modifier.size(28.dp), tint = DarkTeal)
            }
            Text(title, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            Text(message, color = Muted, fontSize = 13.sp, lineHeight = 19.sp, textAlign = TextAlign.Center)
            action?.invoke()
        }
    }
}
@Composable fun BackButton(back: () -> Unit) {
    IconButton(onClick = back, modifier = Modifier.size(48.dp)) {
        Icon(painterResource(R.drawable.ic_back), "Kembali", tint = DarkTeal)
    }
}
@Composable fun SearchField(value: String, onChange: (String) -> Unit, placeholder: String) {
    val focusManager = LocalFocusManager.current
    OutlinedTextField(
        value = value, onValueChange = onChange,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        singleLine = true, shape = Round,
        placeholder = { Text(placeholder, fontSize = 14.sp) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), null, Modifier.size(22.dp)) },
        trailingIcon = { if (value.isNotEmpty()) IconButton(onClick = { onChange("") }) {
            Icon(painterResource(R.drawable.ic_clear), "Hapus pencarian", tint = Muted)
        } },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Color.White, unfocusedContainerColor = Color.White,
            focusedBorderColor = Teal, unfocusedBorderColor = LightGray,
            focusedLeadingIconColor = Teal, unfocusedLeadingIconColor = Muted,
            focusedPlaceholderColor = Muted, unfocusedPlaceholderColor = Muted
        )
    )
}
@Composable fun BottomNav(screen: Screen, navigate: (Screen) -> Unit) {
    Box(Modifier.fillMaxWidth().height(94.dp)) {
        Row(Modifier.fillMaxWidth().height(72.dp).align(Alignment.BottomCenter)
            .background(Color.White, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)),
            verticalAlignment = Alignment.CenterVertically) {
            NavDestination(Screen.HOME, "Beranda", R.drawable.ic_home, screen == Screen.HOME, navigate)
            NavDestination(Screen.HISTORY, "Riwayat", R.drawable.ic_history, screen == Screen.HISTORY, navigate)
            Spacer(Modifier.weight(1f))
            NavDestination(Screen.STOCK, "Stok", R.drawable.ic_stock, screen == Screen.STOCK, navigate)
            NavDestination(Screen.ACCOUNT, "Akun", R.drawable.ic_account, screen == Screen.ACCOUNT, navigate)
        }
        Box(Modifier.align(Alignment.TopCenter).size(68.dp)
            .background(Mint, CircleShape).padding(5.dp)
            .background(DarkTeal, CircleShape)
            .clickable { navigate(Screen.SCAN) }, contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_nav_scan), "Pindai nota", Modifier.size(30.dp), tint = Color.White)
        }
        Label("Pindai", 11, Muted, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 7.dp))
    }
}

@Composable private fun RowScope.NavDestination(
    destination: Screen, title: String, icon: Int, selected: Boolean, navigate: (Screen) -> Unit
) {
    Column(Modifier.weight(1f).fillMaxHeight().clickable { navigate(destination) },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(painterResource(icon), title, Modifier.size(24.dp),
            tint = if (selected) DarkTeal else Muted)
        Spacer(Modifier.height(4.dp))
        Label(title, 11, if (selected) DarkTeal else Muted, selected)
    }
}
