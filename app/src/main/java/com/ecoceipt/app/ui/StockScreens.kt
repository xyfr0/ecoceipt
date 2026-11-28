package com.ecoceipt.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.ecoceipt.app.domain.*
import java.time.LocalDate
import java.util.UUID

@Composable fun StockScreen(s: UiState, vm: EcoceiptViewModel) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("Semua") }
    var draftFilter by remember { mutableStateOf(filter) }
    var showFilters by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Product?>(null) }
    var form by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Product?>(null) }
    FilterSearchField(query, { query = it }, "Cari nama produk", filter != "Semua") {
        draftFilter = filter; showFilters = true
    }
    if (showFilters) FilterSheet(onDismiss = { showFilters = false },
        onReset = { draftFilter = "Semua" },
        onApply = { filter = draftFilter; showFilters = false }) {
        Label("Kelengkapan data", bold = true)
        Filters(listOf("Semua", "Lengkap", "Belum Lengkap"), draftFilter) { draftFilter = it }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Label("Daftar produk", bold = true); Link("+ Tambah Produk", { editing = null; form = true })
    }
    val products = s.products.filter { it.name.contains(query.trim(), true) && (filter == "Semua" || (filter == "Lengkap") == it.complete) }
    if (products.isEmpty()) {
        if (s.products.isEmpty()) Empty("Belum ada produk", "Tambahkan produk atau simpan nota. Isi stok tersedia sesuai jumlah saat ini.")
        else Empty("Produk tidak ditemukan", "Coba kata kunci lain atau ubah filter stok.")
    }
    products.forEach { product ->
        Panel {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Label(product.name, bold = true, modifier = Modifier.weight(1f))
                Link(if (product.complete) "Ubah" else "Lengkapi", { editing = product; form = true })
                Link("Hapus", { deleting = product }, Danger)
            }
            if (!product.complete) Badge("Data belum lengkap")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Label("Stok ${product.stock?.let { "$it ${product.unit}" } ?: "-"}", 12, Muted)
                Label("Lead time ${product.leadTimeDays?.let { "$it hari" } ?: "—"}", 12, Muted)
                Label("Cadangan ${product.safetyStock?.let { "$it ${product.unit}" } ?: "-"}", 12, Muted)
            }
        }
    }
    if (form) ProductSheet(editing, s.receipts, s.busy, { form = false }) { product -> vm.saveProduct(product) { form = false } }
    deleting?.let { product ->
        AlertDialog(onDismissRequest = { if (!s.busy) deleting = null },
            title = { Text("Hapus produk?") },
            text = { Text("${product.name} akan dihapus dari daftar stok dan rekomendasi. Riwayat transaksi tetap tersimpan. Jika produk ini ada di nota baru, produk akan muncul kembali.") },
            confirmButton = { TextButton(onClick = { vm.deleteProduct(product) { deleting = null } }, enabled = !s.busy) {
                Text("Hapus", color = Danger)
            } },
            dismissButton = { TextButton(onClick = { deleting = null }, enabled = !s.busy) { Text("Batal") } })
    }
}

@Composable fun RecommendationsScreen(s: UiState, vm: EcoceiptViewModel) {
    var filter by rememberSaveable { mutableStateOf(RecommendationFilter.ALL) }
    var draftFilter by remember { mutableStateOf(filter) }
    var query by rememberSaveable { mutableStateOf("") }
    var showFilters by remember { mutableStateOf(false) }
    var explanation by remember { mutableStateOf(false) }
    val recommendations = s.recommendations
    FilterSearchField(query, { query = it }, "Cari rekomendasi produk", filter != RecommendationFilter.ALL) {
        draftFilter = filter; showFilters = true
    }
    if (showFilters) FilterSheet(onDismiss = { showFilters = false },
        onReset = { draftFilter = RecommendationFilter.ALL },
        onApply = { filter = draftFilter; showFilters = false }) {
        Label("Status stok", bold = true)
        Filters(RecommendationFilter.entries.map { it.label }, draftFilter.label) { label ->
            draftFilter = RecommendationFilter.entries.first { it.label == label }
        }
    }
    val missing = s.products.count { !it.complete }
    if (missing > 0) Panel(Modifier.clickable { vm.navigate(Screen.INCOMPLETE) }) {
        Label("$missing produk belum lengkap", 12, bold = true)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Label("Belum ikut dihitung dalam rekomendasi", 11, Muted)
            Label("Lengkapi", 12, DarkTeal, true)
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Label("Rekomendasi", bold = true); Link("ⓘ Batas pesan ulang?", { explanation = true })
    }
    val shown = recommendations.filter { r ->
        r.product.name.contains(query.trim(), ignoreCase = true) &&
            filter.matches(r)
    }
    if (shown.isEmpty()) {
        val searching = query.isNotBlank() || filter != RecommendationFilter.ALL
        Empty(
            when {
                s.products.isEmpty() -> "Belum ada produk"
                searching -> "Produk tidak ditemukan"
                else -> "Belum ada rekomendasi"
            },
            when {
                s.products.isEmpty() -> "Tambahkan produk di halaman Stok untuk mulai melihat rekomendasi."
                searching -> "Tidak ada produk yang cocok dengan pencarian atau status ini. Coba ubah filter."
                else -> "Lengkapi stok dan catat penjualan agar kebutuhan barang dapat dihitung."
            },
            com.ecoceipt.app.R.drawable.ic_recommendations
        ) {
            if (searching) Link("Reset pencarian dan filter", {
                query = ""; filter = RecommendationFilter.ALL
            })
        }
    }
    shown.forEach { r ->
        Panel(Modifier.clickable { if (r.product.complete) vm.selectProduct(r.product.id) else vm.navigate(Screen.INCOMPLETE) }) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Label(r.product.name, bold = true, modifier = Modifier.weight(1f))
                val badgeColor = when {
                    r.needsRestock -> Danger
                    r.nearRestock -> Warning
                    else -> SafeGreen
                }
                val badgeBg = when {
                    r.needsRestock -> Color(0xFFFDE8E6)
                    r.nearRestock -> Color(0xFFFFF4DC)
                    else -> Mint
                }
                Text(r.status, color = badgeColor, fontSize = androidx.compose.ui.unit.TextUnit(11f, androidx.compose.ui.unit.TextUnitType.Sp),
                    modifier = Modifier.background(badgeBg, Round).padding(horizontal = 8.dp, vertical = 4.dp))
            }
            if (!r.product.complete) Label("Belum ada: ${r.product.missing}", 12, Muted)
            else if (r.unitMismatch) Label("Satuan nota tidak bisa dihitung sebagai ${r.product.unit}. Gunakan g atau ml bila diperlukan, atau periksa satuannya.", 12, Danger)
            else if (!r.hasSalesHistory) Label("Belum ada penjualan 7 hari terakhir. Rekomendasi belum dihitung.", 12, Muted)
            else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Label("Stok ${r.product.stock} ${r.product.unit}", 12, Muted)
                    Label("Batas ${r.reorderPoint} ${r.product.unit}", 12, Muted)
                    Label("Beli ${r.suggestedPurchase} ${r.product.unit}", 12, Muted)
                }
                val ratio = (requireNotNull(r.product.stock).toFloat() / requireNotNull(r.reorderPoint).coerceAtLeast(1)).coerceIn(0f, 1f)
                Box(Modifier.fillMaxWidth().height(6.dp).background(LightGray, Round)) {
                    val barColor = when {
                        r.needsRestock -> Danger
                        r.nearRestock -> Warning
                        else -> SafeGreen
                    }
                    Box(Modifier.fillMaxWidth(ratio).fillMaxHeight().background(barColor, Round))
                }
            }
        }
    }
    if (explanation) ExplanationSheet { explanation = false }
}

@Composable fun ProductScreen(s: UiState, vm: EcoceiptViewModel) {
    val product = s.products.find { it.id == s.selectedProduct }
    if (product == null) { Empty("Produk tidak ditemukan", "Kembali ke daftar stok."); return }
    val r = s.recommendations.find { it.product.id == product.id } ?: return
    var purchase by remember { mutableStateOf(false) }
    Badge(r.status, r.needsRestock)
    if (r.unitMismatch) Panel { Label("Satuan nota tidak dapat dikonversi ke ${product.unit}. Gunakan g atau ml untuk jumlah pecahan, atau periksa satuannya.", 12, Danger) }
    Panel {
        Label("Penjualan 7 hari terakhir", 13, bold = true)
        Bars(r.dailySales)
        Label("Rata-rata ${decimal(r.averageDailySales)} ${product.unit} per hari", 12, Muted)
    }
    Panel {
        Label("Rincian batas pesan ulang", 13, bold = true)
        KeyValue("Terjual per hari", "${decimal(r.averageDailySales)} ${product.unit}")
        KeyValue("Lama barang datang", "${product.leadTimeDays ?: "—"} hari")
        KeyValue("Stok cadangan", "${product.safetyStock ?: "-"} ${product.unit}")
        HorizontalDivider()
        KeyValue("Batas pesan ulang", r.reorderPoint?.let { "$it ${product.unit}" } ?: "Belum dihitung", DarkTeal)
        KeyValue("Stok saat ini", product.stock?.let { "$it ${product.unit}" } ?: "Belum diisi", if (r.needsRestock) Danger else Ink)
    }
    Panel {
        KeyValue("Saran pengadaan", r.suggestedPurchase?.let { "$it ${product.unit}" } ?: "Belum dihitung")
        Label("Target stok: kebutuhan selama lead time + 7 hari, ditambah stok cadangan, dikurangi stok tersedia. Dibulatkan ke atas.", 12, Muted)
    }
    Action("Catat Pembelian") { purchase = true }
    if (purchase) PurchaseSheet(product, r.suggestedPurchase, s.busy, { purchase = false }) { qty, price, date, id ->
        vm.recordPurchase(product, qty, price, date, id) { purchase = false }
    }
}

@Composable fun IncompleteScreen(s: UiState, vm: EcoceiptViewModel) {
    var editing by remember { mutableStateOf<Product?>(null) }
    Label("Data stok belum lengkap", 20, bold = true)
    Label("Kami butuh stok tersedia, lama barang datang, dan stok cadangan agar bisa menghitung kapan kamu perlu belanja.", 14, Muted)
    val missing = s.products.filter { !it.complete }
    if (missing.isEmpty()) Empty("Data sudah lengkap", "Kembali ke rekomendasi untuk melihat hasil perhitungan.")
    missing.forEach { p -> Panel(Modifier.clickable { editing = p }) { Label(p.name, 15, bold = true); Label("Belum ada: ${p.missing}", 12, Muted); Link("Lengkapi", { editing = p }) } }
    editing?.let { p -> ProductSheet(p, s.receipts, s.busy, { editing = null }) { vm.saveProduct(it) { editing = null } } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun ExplanationSheet(close: () -> Unit) {
    ModalBottomSheet(onDismissRequest = close, containerColor = Color.White) {
        Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Label("Apa itu batas pesan ulang?", 20, bold = true)
            Label("Jumlah stok minimum sebelum kamu perlu belanja lagi. Jika stok sudah sama atau di bawah angka ini, aplikasi menyarankan restock.", 14, Muted)
            Panel(color = Mint) { Label("Rata-rata terjual per hari", 13, DarkTeal, true); Label("Total penjualan 7 hari terakhir dibagi 7, termasuk hari tanpa penjualan.", 13) }
            Panel(color = Mint) { Label("Lama barang datang", 13, DarkTeal, true); Label("Berapa hari dari pesan sampai barang tiba (lead time).", 13) }
            Panel(color = Mint) { Label("Stok cadangan", 13, DarkTeal, true); Label("Jaga-jaga jika penjualan tiba-tiba naik (safety stock).", 13) }
            Panel(color = Mint) { Label("Batas pesan ulang = rata-rata × lead time + cadangan", 13, bold = true); Label("Contoh: 3 pcs/hari × 4 hari + 6 pcs = 18 pcs. Stok 4 pcs berarti perlu restock.", 13) }
            Action("Mengerti", onClick = close)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun ProductSheet(product: Product?, receipts: List<Receipt>, busy: Boolean, close: () -> Unit, save: (Product) -> Unit) {
    var name by remember { mutableStateOf(product?.name ?: "") }
    var stock by remember { mutableStateOf(product?.stock?.toString() ?: "") }
    var lead by remember { mutableStateOf(product?.leadTimeDays?.toString() ?: "") }
    var safety by remember { mutableStateOf(product?.safetyStock?.toString() ?: "") }
    var unit by remember { mutableStateOf(product?.unit ?: StockUnit.PCS.label) }
    var stockEdited by remember(product?.id) { mutableStateOf(false) }
    var unitNotice by remember { mutableStateOf<String?>(null) }
    var useOpeningStock by remember(product?.id) { mutableStateOf(false) }
    val canChooseStockBasis = product != null
    val hasHistory = product != null && receipts.any { receipt ->
        receipt.items.any { it.productId == product.id }
    }
    fun selectUnit(next: String) {
        if (next == unit) return
        val nextStock = stock.toLongOrNull()?.let { StockUnit.convert(it, unit, next) }
        val nextSafety = safety.toLongOrNull()?.let { StockUnit.convert(it, unit, next) }
        val compatible = StockUnit.convert(0, unit, next) != null
        if (compatible && ((stock.isNotBlank() && nextStock !in 0..1_000_000_000L) ||
                (safety.isNotBlank() && nextSafety !in 0..1_000_000_000L))) {
            unitNotice = "Jumlah tidak dapat dinyatakan dalam $next sebagai bilangan bulat. Gunakan g atau ml."
            return
        }
        if (compatible) {
            if (stock.isNotBlank()) stock = nextStock.toString()
            if (safety.isNotBlank()) safety = nextSafety.toString()
            unitNotice = "Jumlah stok dan cadangan dikonversi otomatis ke $next."
        } else {
            stock = ""
            safety = ""
            unitNotice = "Konversi dari $unit ke $next memerlukan ukuran per barang. Isi ulang stok dan cadangan."
        }
        unit = next
    }
    val openingResult = if (canChooseStockBasis && useOpeningStock && stock.toIntOrNull() != null)
        runCatching { Inventory.stockAfterHistory(stock.toInt(), requireNotNull(product).id, unit, receipts) }
    else null
    val currentStock = if (canChooseStockBasis && useOpeningStock) openingResult?.getOrNull() else stock.toIntOrNull()
    val baselineAt = when {
        currentStock == null || (canChooseStockBasis && useOpeningStock) -> null
        product?.stock == null || stockEdited -> System.currentTimeMillis()
        else -> product.stockBaselineAt
    }
    val p = Product(product?.id ?: productId(name), name.trim(), currentStock, lead.toIntOrNull(), safety.toIntOrNull(),
        product?.revision ?: 0, unit, baselineAt)
    val valid = name.isNotBlank() && listOf(stock, lead, safety).all { it.isBlank() || it.toIntOrNull() != null } &&
        (!useOpeningStock || (canChooseStockBasis && stock.isNotBlank() && openingResult?.isSuccess == true)) &&
        runCatching { Inventory.validateProduct(p) }.isSuccess
    ModalBottomSheet(onDismissRequest = { if (!busy) close() }, containerColor = Color.White) {
        Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()).imePadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Label("Form Data Stok", 20, bold = true)
            Input("Nama produk", name, { name = it.take(120) }, enabled = product == null)
            Label("Satuan produk", 12, Muted)
            StockUnit.entries.chunked(3).forEach { row ->
                Filters(row.map { it.label }, unit, ::selectUnit)
            }
            unitNotice?.let { Label(it, 12, Muted) }
            if (canChooseStockBasis) {
                Label("Stok yang ingin diisi", 12, Muted)
                Filters(listOf("Stok saat ini", "Stok sebelum nota"),
                    if (useOpeningStock) "Stok sebelum nota" else "Stok saat ini") {
                    useOpeningStock = it == "Stok sebelum nota"
                    stock = ""
                    stockEdited = false
                }
                Label(when {
                    !hasHistory -> "Belum ada nota produk ini. Kedua pilihan akan menghasilkan jumlah stok yang sama."
                    useOpeningStock -> "Masukkan stok sebelum semua nota produk ini tersimpan. Penjualan lama dikurangi dan pembelian lama ditambahkan satu kali."
                    else -> "Masukkan stok yang tersedia sekarang, setelah semua nota lama. Nota lama tidak dihitung ulang."
                }, 12, Muted)
            }
            Input(if (useOpeningStock) "Stok sebelum nota ($unit)" else "Stok tersedia saat ini ($unit)",
                stock, { stock = it; stockEdited = true }, true, enabled = !busy,
                error = numberError(stock, 0, 1000000000, optional = !useOpeningStock))
            if (useOpeningStock && stock.isNotBlank() && openingResult != null) {
                val result = openingResult
                if (result.isSuccess) Panel(color = Mint) {
                    KeyValue("Stok saat ini setelah nota lama", "${result.getOrThrow()} $unit", DarkTeal)
                }
                else Label(result.exceptionOrNull()?.message ?: "Periksa stok awal.", 12, Danger)
            }
            Input("Lama barang datang (hari)", lead, { lead = it }, true, enabled = !busy, error = numberError(lead, 0, 365, optional = true))
            Input("Stok cadangan ($unit)", safety, { safety = it }, true, enabled = !busy, error = numberError(safety, 0, 1000000000, optional = true))
            Label("Kosongkan data yang belum diketahui. Isi 0 jika memang nol. Jumlah harus bilangan bulat; untuk pecahan kg atau liter gunakan g atau ml. Pcs, dus, dan kemasan lain perlu ukuran isi sebelum bisa dikonversi.", 12, Muted)
            Action("Simpan Data", valid && !busy) { save(p) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun PurchaseSheet(product: Product, suggested: Long?, busy: Boolean, close: () -> Unit,
    save: (Int, Long, LocalDate, String) -> Unit) {
    var qty by remember { mutableStateOf(suggested?.takeIf { it > 0 }?.toString() ?: "") }
    var price by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(LocalDate.now()) }
    val id = rememberSaveable { UUID.randomUUID().toString() }
    val item = ReceiptItem(product.name, qty.toIntOrNull() ?: 0, price.toLongOrNull() ?: -1, false, product.unit)
    ModalBottomSheet(onDismissRequest = { if (!busy) close() }, containerColor = Color.White) {
        Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()).imePadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Label("Catat Pembelian", 20, bold = true); Label(product.name, 16, bold = true)
            Label("Catat hanya barang yang sudah diterima. Pembelian tidak dihitung sebagai penjualan.", 12, Muted)
            Input("Jumlah diterima (${product.unit})", qty, { qty = it }, true, enabled = !busy, error = numberError(qty, 1, 1000000, optional = false))
            Input("Harga beli per ${product.unit} (Rp)", price, { price = it }, true, enabled = !busy, error = numberError(price, 0, 1000000000, optional = false))
            DateField(date) { date = it }
            Panel(color = Mint) { KeyValue("Total", if (item.valid) rupiah(item.subtotal) else "—") }
            Action("Simpan Pembelian", item.valid && !busy) { save(item.quantity, item.unitPrice, date, id) }
        }
    }
}
