package com.ecoceipt.app.domain

import java.security.MessageDigest
import java.time.LocalDate
import java.util.Locale

enum class ReceiptType { SALE, PURCHASE }

data class ReceiptItem(
    val name: String = "", val quantity: Int = 0, val unitPrice: Long = 0,
    val needsReview: Boolean = true, val unit: String = "pcs"
) {
    val subtotal: Long get() = quantity.toLong() * unitPrice
    val valid: Boolean get() = name.isNotBlank() && name.length <= 120 &&
        quantity in 1..1_000_000 && unitPrice in 0..1_000_000_000L
    val productId: String get() = productId(name)
}

data class Receipt(
    val id: String = "", val date: LocalDate = LocalDate.now(),
    val type: ReceiptType = ReceiptType.SALE, val items: List<ReceiptItem> = emptyList(),
    val createdAt: Long = 0
) {
    val total: Long get() = items.sumOf { it.subtotal }
}

data class Product(
    val id: String = "", val name: String = "", val stock: Int? = null,
    val leadTimeDays: Int? = null, val safetyStock: Int? = null,
    val revision: Long = 0, val unit: String = "pcs", val stockBaselineAt: Long? = null
) {
    val complete: Boolean get() = stock != null && leadTimeDays != null && safetyStock != null
    val missing: String get() = listOfNotNull(
        if (stock == null) "stok tersedia" else null,
        if (leadTimeDays == null) "lama barang datang" else null,
        if (safetyStock == null) "stok cadangan" else null
    ).joinToString(", ")
}

enum class StockUnit(val label: String) {
    PCS("pcs"), KG("kg"), GRAM("g"), LITER("liter"), ML("ml"),
    LEMBAR("lembar"), PACK("pack"), DUS("dus"), BOTOL("botol");

    companion object {
        /** Returns null if units are unrelated or a whole-unit conversion is impossible. */
        fun convert(quantity: Long, from: String, to: String): Long? = when {
            from == to -> quantity
            from == KG.label && to == GRAM.label -> quantity * 1_000L
            from == LITER.label && to == ML.label -> quantity * 1_000L
            from == GRAM.label && to == KG.label && quantity % 1_000L == 0L -> quantity / 1_000L
            from == ML.label && to == LITER.label && quantity % 1_000L == 0L -> quantity / 1_000L
            else -> null
        }

        fun preciseUnit(current: String, units: List<Pair<String, Int>>): String = when {
            current == KG.label && units.any { it.first == GRAM.label && it.second % 1_000 != 0 } -> GRAM.label
            current == LITER.label && units.any { it.first == ML.label && it.second % 1_000 != 0 } -> ML.label
            else -> current
        }

        fun normalize(value: String?): String = when (value?.trim()?.lowercase(Locale.ROOT)) {
            "kg", "kilogram" -> KG.label
            "g", "gr", "gram" -> GRAM.label
            "l", "lt", "ltr", "liter" -> LITER.label
            "ml", "mililiter" -> ML.label
            "lembar", "lbr" -> LEMBAR.label
            "pack", "pak", "bungkus" -> PACK.label
            "dus", "box", "kotak" -> DUS.label
            "botol", "btl" -> BOTOL.label
            else -> PCS.label
        }
    }
}

fun productId(name: String): String = MessageDigest.getInstance("SHA-256")
    .digest(name.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ").toByteArray(Charsets.UTF_8))
    .joinToString("") { "%02x".format(it) }

enum class Period(val label: String) {
    ALL("Semua"), TODAY("Hari Ini"), WEEK("Minggu Ini"), MONTH("Bulan Ini")
}
