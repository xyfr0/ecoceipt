package com.ecoceipt.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalFocusManager
import com.ecoceipt.app.R
import coil.compose.AsyncImage
import com.ecoceipt.app.domain.*
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable fun ReceiptCard(receipt: Receipt, onClick: (() -> Unit)? = null) {
    val sale = receipt.type == ReceiptType.SALE
    val accent = if (sale) DarkTeal else Danger
    val icon = if (sale) R.drawable.ic_receipt_sale else R.drawable.ic_receipt_purchase
    val background = if (sale) Mint else Color(0xFFFDE8E6)
    val click = if (onClick == null) Modifier else Modifier.clickable(onClick = onClick)
    Row(Modifier.fillMaxWidth().border(1.dp, accent.copy(alpha = 0.45f), Round)
        .background(Color.White, Round).then(click).padding(horizontal = 14.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).background(background, CircleShape), contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(28.dp), tint = accent)
        }
        Column(Modifier.weight(1f)) {
            Label("${if (sale) "Penjualan" else "Pembelian"} \u00b7 ${receipt.items.size} item", 14, bold = true)
            Label(receipt.date.format(DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.forLanguageTag("id-ID"))), 12, Muted)
        }
        Label("${if (sale) "+" else "−"}${rupiah(receipt.total)}", 15, accent, true)
    }
}

@Composable fun HistoryScreen(s: UiState, vm: EcoceiptViewModel) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("Semua") }
    var period by rememberSaveable { mutableStateOf(Period.ALL) }
    var showFilters by remember { mutableStateOf(false) }
    var draftFilter by remember { mutableStateOf(filter) }
    var draftPeriod by remember { mutableStateOf(period) }
    var selected by remember { mutableStateOf<Receipt?>(null) }
    var confirmDelete by remember { mutableStateOf<Receipt?>(null) }
    val focus = LocalFocusManager.current
    FilterSearchField(query, { query = it }, "Cari nama barang", period != Period.ALL || filter != "Semua") {
        draftPeriod = period; draftFilter = filter; showFilters = true
    }
    if (showFilters) FilterSheet(onDismiss = { showFilters = false },
        onReset = { draftPeriod = Period.ALL; draftFilter = "Semua" },
        onApply = { period = draftPeriod; filter = draftFilter; showFilters = false }) {
        Label("Periode", bold = true)
        Filters(Period.entries.map { it.label }, draftPeriod.label) { label ->
            draftPeriod = Period.entries.first { it.label == label }
        }
        HorizontalDivider(color = LightGray)
        Label("Jenis transaksi", bold = true)
        Filters(listOf("Semua", "Penjualan", "Pembelian"), draftFilter) { draftFilter = it }
    }
    val start = if (period == Period.ALL) java.time.LocalDate.MIN else SalesAnalysis.start(period, s.today, s.receipts)
    val receipts = s.receipts.filter { r ->
        !r.date.isBefore(start) && !r.date.isAfter(s.today) &&
        (filter == "Semua" || (filter == "Penjualan") == (r.type == ReceiptType.SALE)) &&
        (query.isBlank() || r.items.any { it.name.contains(query, ignoreCase = true) })
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically) {
        Label("Daftar transaksi", 14, bold = true)
        Badge("${receipts.size} transaksi")
    }
    if (receipts.isEmpty()) Empty(
        if (s.receipts.isEmpty()) "Belum ada transaksi" else "Transaksi tidak ditemukan",
        if (s.receipts.isEmpty()) "Nota yang telah disimpan akan tampil di sini." else "Coba kata pencarian lain atau ubah filter transaksi.",
        R.drawable.ic_history
    ) {
        if (query.isNotBlank() || period != Period.ALL || filter != "Semua") {
            Link("Reset pencarian dan filter", { query = ""; period = Period.ALL; filter = "Semua"; focus.clearFocus() })
        }
    }
    receipts.forEach { receipt -> ReceiptCard(receipt) { selected = receipt } }
    selected?.let { receipt ->
        AlertDialog(onDismissRequest = { selected = null }, title = { Text("Detail Transaksi") }, text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Label("${receipt.date} \u00b7 ${if (receipt.type == ReceiptType.SALE) "Penjualan" else "Pembelian"}", 12, Muted)
                receipt.items.forEach { Label("${it.name}\n${it.quantity} ${it.unit} \u00d7 ${rupiah(it.unitPrice)} = ${rupiah(it.subtotal)}", 13) }
                HorizontalDivider(); KeyValue("Total", rupiah(receipt.total), DarkTeal)
            }
        }, confirmButton = { TextButton({ selected = null }) { Text("Tutup") } },
            dismissButton = {
                TextButton(onClick = { confirmDelete = receipt; selected = null }, enabled = !s.busy) {
                    Text("Hapus", color = Danger)
                }
            })
    }
    confirmDelete?.let { receipt ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Hapus Transaksi?") },
            text = { Text("Transaksi akan dihapus dari riwayat dan perubahan stoknya akan dikembalikan.") },
            confirmButton = {
                TextButton(onClick = {
                    val target = receipt
                    confirmDelete = null
                    vm.deleteReceipt(target)
                }, enabled = !s.busy) { Text("Hapus", color = Danger) }
            },
            dismissButton = { TextButton({ confirmDelete = null }) { Text("Batal") } }
        )
    }
}

@Composable fun AnalysisScreen(s: UiState, vm: EcoceiptViewModel) {
    var period by rememberSaveable { mutableStateOf(Period.ALL) }
    var draftPeriod by remember { mutableStateOf(period) }
    var showFilters by remember { mutableStateOf(false) }
    val analysis = s.summaries[period] ?: SalesAnalysis.calculate(emptyList(), period, s.today)
    val count = s.recommendations.count { it.needsRestock }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically) {
        Label("Periode: ${period.label}", 14, bold = true, modifier = Modifier.weight(1f))
        FilterButton(period != Period.ALL) { draftPeriod = period; showFilters = true }
    }
    if (showFilters) FilterSheet(onDismiss = { showFilters = false },
        onReset = { draftPeriod = Period.ALL },
        onApply = { period = draftPeriod; showFilters = false }) {
        Label("Periode analisis", bold = true)
        Filters(Period.entries.map { it.label }, draftPeriod.label) { label ->
            draftPeriod = Period.entries.first { it.label == label }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Panel(Modifier.weight(1f).heightIn(min = 143.dp)) {
            AsyncImage("file:///android_asset/figma/53454.png", null, Modifier.size(40.dp))
            Label("Total Penjualan", 10, Muted); Label(rupiah(analysis.revenue), 20)
            Change(analysis.revenueChange)
        }
        Panel(Modifier.weight(1f).heightIn(min = 143.dp)) {
            AsyncImage("file:///android_asset/figma/7d5c6.png", null, Modifier.size(40.dp))
            Label("Total Transaksi", 10, Muted); Label(analysis.transactions.toString(), 20)
            Change(analysis.transactionChange)
        }
    }
    Panel {
        Label("Tren penjualan", bold = true)
        if (analysis.transactions == 0) Label("Belum ada penjualan pada periode ini.", 12, Muted)
        Bars(analysis.trend.map { it.revenue }, analysis.trend.map { it.date.format(DateTimeFormatter.ofPattern("EEE", Locale.forLanguageTag("id-ID"))) })
        Label("Nilai penjualan per hari (Rp) \u00b7 paling banyak 7 hari terakhir", 10, Muted)
        if (analysis.quantityUnit == null) Label("Jumlah terjual terdiri dari beberapa satuan; rata-rata jumlah tidak digabung.", 12, Muted)
        else {
            Label("Rata-rata ${decimal(analysis.averageDailyQuantity)} ${analysis.quantityUnit}/hari", 12, Muted)
            analysis.quantityChange?.let { Label("Jumlah terjual ${if (it >= 0) "+" else ""}${decimal(it)}% dari periode sebelumnya", 11, Muted) }
        }
    }
    Panel {
        Label("Produk terlaris", bold = true)
        val revenue = analysis.bestSellers.sumOf { it.revenue }.coerceAtLeast(1)
        if (analysis.bestSellers.isEmpty()) Label("Belum ada produk terjual.", 12, Muted)
        analysis.bestSellers.take(5).forEachIndexed { index, product ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Label("${index + 1}", 12, Teal, true, Modifier.width(24.dp))
                Column(Modifier.weight(1f)) { Label(product.name, 12, bold = true); Label("${product.quantity} ${product.unit} terjual", 10, Muted) }
                Label("${decimal(product.revenue * 100.0 / revenue)}% omzet", 11, Teal)
            }
        }
    }
    Panel(Modifier.clickable { vm.navigate(Screen.RECOMMENDATIONS) }, Teal) {
        Label("REKOMENDASI STOK", color = Color.White)
        Label("$count stok perlu segera restock", 12, Color.White, true)
    }
}

@Composable private fun Change(value: Double?) {
    Label(if (value == null) "Belum ada pembanding" else "${if (value >= 0) "\u2191" else "\u2193"} ${decimal(kotlin.math.abs(value))}% dari periode lalu", 10,
        if (value != null && value < 0) Danger else Teal)
}

@Composable fun Bars(values: List<Long>, labels: List<String> = emptyList()) {
    val max = values.maxOrNull()?.coerceAtLeast(1) ?: 1L
    Row(Modifier.fillMaxWidth().height(112.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
        values.forEachIndexed { index, value ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                Box(Modifier.fillMaxWidth().height((value.toFloat() / max * 82).coerceAtLeast(1f).dp)
                    .background(Teal, RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp)))
                if (labels.isNotEmpty()) Label(labels[index], 9, Muted)
            }
        }
    }
}
