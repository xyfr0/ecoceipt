package com.ecoceipt.app.data

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class ReceiptJsonTest {
    @Test fun repeatedHeadersSplitTwoStackedReceiptsNearSecondHeader() {
        assertEquals(891, stackedReceiptCut(listOf(945, 42), 1800))
        assertNull(stackedReceiptCut(listOf(42), 1800))
        assertNull(stackedReceiptCut(listOf(42, 145), 1800))
    }
    @Test fun missingOrNonTextNameMustBeCorrected() {
        for (name in listOf("null", "123", "{}")) {
            val item = ReceiptJson.parseAi("""{"items":[{"name":$name,"quantity":1,"unitPrice":100}]}""").single()
            assertFalse(item.valid)
            assertTrue(item.needsReview)
        }
    }
    @Test fun longProductNameIsNotSilentlyTruncated() {
        val name = "A".repeat(121)
        val item = ReceiptJson.parseAi("""{"items":[{"name":"$name","quantity":1,"unitPrice":100}]}""").single()
        assertEquals(name, item.name)
        assertFalse(item.valid)
    }
    @Test fun parsesItemsButRequiresHumanReview() {
        val item = ReceiptJson.parseAi("""{"items":[{"name":"Beras 5 kg","quantity":2,"unitPrice":65000}]}""").single()
        assertEquals(130000L, item.subtotal)
        assertTrue(item.needsReview)
    }
    @Test fun ambiguousNumbersRemainInvalidRatherThanBeingGuessed() {
        val item = ReceiptJson.parseAi("""{"items":[{"name":"Beras","quantity":null,"unitPrice":null}]}""").single()
        assertFalse(item.valid)
    }
    @Test fun fractionalQuantityCannotSilentlyTruncate() {
        val item = ReceiptJson.parseAi("""{"items":[{"name":"Beras","quantity":1.5,"unitPrice":12000}]}""").single()
        assertFalse(item.valid)
    }
    @Test fun emptyResponseIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { ReceiptJson.parseAi("""{"items":[]}""") }
    }
    @Test fun multiplePhysicalReceiptsRemainSeparate() {
        val result = ReceiptJson.parseAiReceipts("""
            {"receipts":[
                {"date":"2015-05-23","items":[{"name":"Poster","quantity":1,"unitPrice":35000}]},
                {"date":"2015-05-23","items":[{"name":"Cover A3","quantity":3,"unitPrice":8000}]}
            ]}
        """.trimIndent())
        assertEquals(2, result.size)
        assertEquals(LocalDate.of(2015, 5, 23), result[0].date)
        assertEquals("Poster", result[0].items.single().name)
        assertEquals("Cover A3", result[1].items.single().name)
        assertEquals(24000L, result[1].items.single().subtotal)
        assertTrue(result.all { entry -> entry.items.all { it.needsReview } })
    }
    @Test fun unclearDateAndPriceStillNeedManualReview() {
        val result = ReceiptJson.parseAiReceipts("""
            {"receipts":[{"date":null,"items":[{"name":"Cover A3","quantity":3,"unitPrice":null}]}]}
        """.trimIndent()).single()
        assertNull(result.date)
        assertFalse(result.items.single().valid)
    }
    @Test fun olderRecordsDefaultToPiecesAndNewUnitsSurviveStorage() {
        val old = org.json.JSONObject("""{"name":"Tepung","quantity":2,"unitPrice":20000}""")
        assertEquals("pcs", ReceiptJson.item(old).unit)
        val item = ReceiptJson.item(ReceiptJson.item(ReceiptJson.item(old).copy(unit = "kg")))
        assertEquals("kg", item.unit)
        val oldProduct = org.json.JSONObject("""{"id":"t","name":"Tepung","stock":2,"leadTimeDays":1,"safetyStock":1,"revision":0}""")
        assertEquals("pcs", ReceiptJson.product(oldProduct).unit)
        assertNull(ReceiptJson.product(oldProduct).stockBaselineAt)
        val newProduct = ReceiptJson.product(ReceiptJson.product(ReceiptJson.product(oldProduct).copy(unit = "liter")))
        assertEquals("liter", newProduct.unit)
        val counted = ReceiptJson.product(ReceiptJson.product(newProduct.copy(stockBaselineAt = 1_700_000_000_000L)))
        assertEquals(1_700_000_000_000L, counted.stockBaselineAt)
    }
    @Test fun formatOcrRowsGroupsColumnsOnSameLineLeftToRight() {
        val lines = listOf(
            OcrLine(200, 10, 30, "Beras 5 kg"),
            OcrLine(40, 12, 32, "2 pcs"),
            OcrLine(420, 11, 31, "65.000"),
            OcrLine(40, 50, 70, "1 kg"),
            OcrLine(200, 52, 72, "Gula")
        )
        assertEquals("2 pcs | Beras 5 kg | 65.000\n1 kg | Gula", formatOcrRows(lines))
    }
    @Test fun parseAiReceiptsHandlesSurroundingText() {
        val receipts = ReceiptJson.parseAiReceipts("Berikut hasilnya:\n```json\n{\"receipts\":[{\"date\":\"2026-11-20\",\"items\":[{\"name\":\"Gula\",\"quantity\":1,\"unit\":\"kg\",\"unitPrice\":15000}]}]}\n```")
        assertEquals(1, receipts.size)
        assertEquals("Gula", receipts.single().items.single().name)
    }
}
