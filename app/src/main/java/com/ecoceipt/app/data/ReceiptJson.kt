package com.ecoceipt.app.data

import com.ecoceipt.app.domain.*
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import kotlin.math.abs

data class OcrLine(val left: Int, val top: Int, val bottom: Int, val text: String) {
    val centerY: Double get() = (top + bottom) / 2.0
}

/** Groups ML Kit OCR lines into horizontal table rows sorted left-to-right to preserve receipt columns. */
fun formatOcrRows(lines: List<OcrLine>): String {
    val clean = lines.filter { it.text.isNotBlank() }
    if (clean.isEmpty()) return ""
    val avgHeight = clean.map { (it.bottom - it.top).coerceAtLeast(1) }.average()
    val tolerance = (avgHeight * 0.55).coerceAtLeast(8.0)
    val sorted = clean.sortedBy { it.centerY }
    val rows = mutableListOf<MutableList<OcrLine>>()
    for (line in sorted) {
        val current = rows.lastOrNull()
        if (current != null && abs(line.centerY - current.first().centerY) <= tolerance) {
            current.add(line)
        } else {
            rows.add(mutableListOf(line))
        }
    }
    return rows.joinToString("\n") { row ->
        row.sortedBy { it.left }.joinToString(" | ") { it.text.trim() }
    }
}

fun stackedReceiptCut(headerTops: List<Int>, imageHeight: Int): Int? {
    if (imageHeight < 200) return null
    val positions = headerTops.sorted()
    if (positions.firstOrNull()?.let { it < imageHeight * 0.25f } != true) return null
    val next = positions.firstOrNull { it > imageHeight * 0.40f && it < imageHeight * 0.80f } ?: return null
    return (next - (imageHeight * 0.03f).toInt())
        .takeIf { it >= imageHeight * 0.30f && it <= imageHeight * 0.70f }
}

object ReceiptJson {
    data class ScannedReceipt(val items: List<ReceiptItem>, val date: LocalDate?)
    fun item(item: ReceiptItem) = JSONObject().put("name", item.name).put("quantity", item.quantity)
        .put("unitPrice", item.unitPrice).put("needsReview", item.needsReview).put("unit", item.unit)
    fun item(json: JSONObject) = ReceiptItem(json.optString("name"), json.optInt("quantity"),
        json.optLong("unitPrice"), json.optBoolean("needsReview", true), StockUnit.normalize(json.optString("unit")))
    fun receipt(receipt: Receipt) = JSONObject().put("id", receipt.id).put("date", receipt.date.toString())
        .put("type", receipt.type.name).put("createdAt", receipt.createdAt)
        .put("items", JSONArray(receipt.items.map(::item)))
    fun receipt(json: JSONObject) = Receipt(json.getString("id"), LocalDate.parse(json.getString("date")),
        ReceiptType.valueOf(json.getString("type")), json.getJSONArray("items").let { a ->
            (0 until a.length()).map { item(a.getJSONObject(it)) }
        }, json.optLong("createdAt"))
    fun product(product: Product) = JSONObject().put("id", product.id).put("name", product.name)
        .put("stock", product.stock ?: JSONObject.NULL).put("leadTimeDays", product.leadTimeDays ?: JSONObject.NULL)
        .put("safetyStock", product.safetyStock ?: JSONObject.NULL).put("revision", product.revision)
        .put("unit", product.unit).put("stockBaselineAt", product.stockBaselineAt ?: JSONObject.NULL)
    fun product(json: JSONObject) = Product(json.getString("id"), json.getString("name"),
        if (json.isNull("stock")) null else json.getInt("stock"),
        if (json.isNull("leadTimeDays")) null else json.getInt("leadTimeDays"),
        if (json.isNull("safetyStock")) null else json.getInt("safetyStock"), json.optLong("revision"),
        StockUnit.normalize(json.optString("unit")),
        if (json.isNull("stockBaselineAt")) null else json.getLong("stockBaselineAt"))

    private fun extractJsonObject(text: String): JSONObject {
        val trimmed = text.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        val jsonText = if (start >= 0 && end > start) trimmed.substring(start, end + 1) else trimmed
        return JSONObject(jsonText)
    }

    fun parseAi(text: String): List<ReceiptItem> =
        parseItems(extractJsonObject(text).getJSONArray("items"))

    fun parseAiReceipts(text: String): List<ScannedReceipt> {
        val root = extractJsonObject(text)
        if (!root.has("receipts")) return listOf(ScannedReceipt(parseItems(root.getJSONArray("items")), null))
        val receipts = root.getJSONArray("receipts")
        require(receipts.length() in 1..10) { "AI tidak menghasilkan nota yang dapat diperiksa. Isi nota secara manual." }
        return (0 until receipts.length()).map { index ->
            val receipt = receipts.getJSONObject(index)
            val date = receipt.optString("date").takeIf { it.isNotBlank() }
                ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ScannedReceipt(parseItems(receipt.getJSONArray("items")), date)
        }
    }

    private fun parseItems(array: JSONArray): List<ReceiptItem> {
        require(array.length() in 1..100) { "AI tidak menghasilkan item yang dapat diperiksa. Isi nota secara manual." }
        return (0 until array.length()).map { index ->
            val row = array.getJSONObject(index)
            val quantity = row.optDouble("quantity", Double.NaN)
            val price = row.optDouble("unitPrice", Double.NaN)
            ReceiptItem((row.opt("name") as? String)?.trim().orEmpty(),
                if (quantity.isFinite() && quantity % 1.0 == 0.0 && quantity in 1.0..1_000_000.0) quantity.toInt() else 0,
                if (price.isFinite() && price % 1.0 == 0.0 && price in 0.0..1_000_000_000.0) price.toLong() else -1,
                needsReview = true, unit = StockUnit.normalize(row.optString("unit")))
        }
    }
}
