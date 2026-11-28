package com.ecoceipt.app.domain

object Inventory {
    /** Calculate current stock from a balance measured before every saved receipt for this product. */
    fun stockAfterHistory(openingStock: Int, productId: String, unit: String, receipts: List<Receipt>): Int {
        require(openingStock in 0..1_000_000_000) { "Stok awal harus 0-1.000.000.000." }
        val records = receipts.sortedWith(compareBy<Receipt> { it.date }.thenBy { it.createdAt })
        var balance = openingStock.toLong()
        records.forEach { receipt ->
            receipt.items.filter { it.productId == productId }.forEach { item ->
                val amount = StockUnit.convert(item.quantity.toLong(), item.unit, unit)
                    ?: throw IllegalArgumentException("Satuan nota ${item.name} (${item.unit}) tidak dapat dikonversi ke $unit. Gunakan g atau ml untuk pecahan.")
                balance += amount * if (receipt.type == ReceiptType.SALE) -1 else 1
                require(balance in 0..1_000_000_000L) {
                    "Stok awal tidak mencukupi untuk seluruh nota lama, atau jumlah stok melebihi batas."
                }
            }
        }
        return balance.toInt()
    }

    fun validate(receipt: Receipt) {
        require(receipt.id.isNotBlank()) { "ID transaksi tidak valid." }
        require(!receipt.date.isAfter(java.time.LocalDate.now())) { "Tanggal nota tidak boleh di masa depan." }
        require(receipt.items.size in 1..100) { "Nota harus berisi 1–100 item." }
        require(receipt.items.all { it.valid && !it.needsReview && StockUnit.entries.any { unit -> unit.label == it.unit } }) {
            "Periksa dan konfirmasi seluruh item serta satuannya terlebih dahulu."
        }
    }

    fun apply(receipt: Receipt, current: List<Product>): List<Product> =
        applyDelta(receipt, current, if (receipt.type == ReceiptType.SALE) -1L else 1L, validateReceipt = true)

    /** Reverts a previously saved receipt's stock effect without modifying products that have unknown stock. */
    fun revert(receipt: Receipt, current: List<Product>): List<Product> =
        applyDelta(receipt, current, if (receipt.type == ReceiptType.SALE) 1L else -1L, validateReceipt = false)

    private fun applyDelta(
        receipt: Receipt,
        current: List<Product>,
        sign: Long,
        validateReceipt: Boolean
    ): List<Product> {
        if (validateReceipt) validate(receipt)
        val result = current.associateBy { it.id }.toMutableMap()
        receipt.items.groupBy { it.productId }.forEach { (id, items) ->
            val old = result[id] ?: if (validateReceipt) Product(id, items.first().name.trim(), unit = items.first().unit) else return@forEach
            // A later physical stock count already includes older receipts. Do not undo them twice.
            if (!validateReceipt && old.stockBaselineAt != null && receipt.createdAt < old.stockBaselineAt)
                return@forEach
            val unit = StockUnit.preciseUnit(old.unit, items.map { it.unit to it.quantity })
            val amounts = items.map { item -> StockUnit.convert(item.quantity.toLong(), item.unit, unit)
                ?: throw IllegalArgumentException("Satuan ${item.unit} pada ${old.name} tidak bisa dikonversi ke $unit. Pilih satuan produk yang sesuai.") }
            val stock = old.stock?.let { StockUnit.convert(it.toLong(), old.unit, unit) }
            val safety = old.safetyStock?.let { StockUnit.convert(it.toLong(), old.unit, unit) }
            require((old.stock == null || stock in 0..1_000_000_000L) &&
                (old.safetyStock == null || safety in 0..1_000_000_000L)) {
                "Stok atau cadangan ${old.name} terlalu besar untuk dikonversi ke $unit."
            }
            val delta = amounts.sum() * sign
            val newStock = stock?.let {
                val next = it + delta
                require(next in 0..1_000_000_000L) { "Stok ${old.name} tidak mencukupi atau jumlah melebihi batas. Periksa Data Stok." }
                next.toInt()
            }
            result[id] = old.copy(stock = newStock, safetyStock = safety?.toInt(), unit = unit, revision = old.revision + 1)
        }
        return result.values.toList()
    }

    fun validateProduct(product: Product) {
        require(product.name.isNotBlank() && product.name.length <= 120) { "Nama produk wajib diisi (maksimal 120 karakter)." }
        require(product.id == productId(product.name)) { "Nama produk yang sudah tersimpan tidak dapat diubah." }
        require(product.stock == null || product.stock in 0..1_000_000_000) { "Stok harus 0–1.000.000.000." }
        require(product.leadTimeDays == null || product.leadTimeDays in 0..365) { "Lead time harus 0–365 hari." }
        require(product.safetyStock == null || product.safetyStock in 0..1_000_000_000) { "Stok cadangan tidak valid." }
        require(StockUnit.entries.any { it.label == product.unit }) { "Pilih satuan produk yang tersedia." }
    }
}
