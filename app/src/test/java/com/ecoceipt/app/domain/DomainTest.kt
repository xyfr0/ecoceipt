package com.ecoceipt.app.domain

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class DomainTest {
    @Test fun numericInputDistinguishesUnknownZeroAndInvalidValues() {
        assertNull(numberError("", 0, 365, optional = true))
        assertNotNull(numberError("", 1, 100))
        assertNull(numberError("0", 0, 365))
        assertNotNull(numberError("0", 1, 100))
        assertNotNull(numberError("366", 0, 365))
        assertNotNull(numberError("9999999999999999999999999", 0, 365))
        assertNotNull(numberError("1.5", 0, 365))
        assertNotNull(numberError("-1", 0, 365))
    }
    private val today = LocalDate.of(2026, 11, 22)
    private val rice = Product(productId("Beras 5 kg"), "Beras 5 kg", 4, 4, 6)
    private fun receipt(q: Int, daysAgo: Long = 0, type: ReceiptType = ReceiptType.SALE, name: String = rice.name) =
        Receipt("r-$q-$daysAgo-$type", today.minusDays(daysAgo), type, listOf(ReceiptItem(name, q, 65000, false)))

    @Test fun ropUsesSevenCalendarDaysIncludingZeroDays() {
        val result = StockRecommender.calculate(rice, listOf(receipt(21)), today)
        assertEquals(3.0, result.averageDailySales, 0.0001)
        assertEquals(18L, result.reorderPoint)
        assertEquals(35L, result.suggestedPurchase)
        assertTrue(result.needsRestock)
    }
    @Test fun purchasesNeverCountAsSales() {
        val records = listOf(receipt(14), receipt(500, type = ReceiptType.PURCHASE))
        assertEquals(2.0, StockRecommender.calculate(rice, records, today).averageDailySales, 0.0001)
        assertEquals(910000L, SalesAnalysis.calculate(records, Period.ALL, today).revenue)
    }
    @Test fun oldAndFutureRecordsAreOutsideRecommendationWindow() {
        val result = StockRecommender.calculate(rice, listOf(receipt(7, 6), receipt(99, 7), receipt(99, -1)), today)
        assertEquals(1.0, result.averageDailySales, 0.0001)
    }
    @Test fun zeroLeadAndSafetyAreCompleteNotMissing() {
        assertTrue(rice.copy(leadTimeDays = 0, safetyStock = 0).complete)
        assertFalse(rice.copy(leadTimeDays = null).complete)
    }
    @Test fun missingParametersAndNoHistoryDoNotFabricateRecommendation() {
        assertNull(StockRecommender.calculate(rice.copy(safetyStock = null), listOf(receipt(7)), today).reorderPoint)
        assertNull(StockRecommender.calculate(rice, emptyList(), today).suggestedPurchase)
    }
    @Test fun thresholdEqualityTriggersRestock() {
        val r = StockRecommender.calculate(rice.copy(stock = 18), listOf(receipt(21)), today)
        assertTrue(r.needsRestock)
        assertFalse(r.nearRestock)
    }
    @Test fun stockJustAboveRopTriggersNearRestockWarning() {
        val near = StockRecommender.calculate(rice.copy(stock = 21), listOf(receipt(21)), today)
        assertFalse(near.needsRestock)
        assertTrue(near.nearRestock)
        assertEquals("Mendekati batas", near.status)
    }
    @Test fun sufficientStockHasZeroSuggestedPurchase() {
        val r = StockRecommender.calculate(rice.copy(stock = 100), listOf(receipt(21)), today)
        assertFalse(r.needsRestock)
        assertEquals(0L, r.suggestedPurchase)
    }
    @Test fun recommendationFiltersKeepNearAndSufficientSeparate() {
        val restock = StockRecommender.calculate(rice.copy(stock = 4), listOf(receipt(21)), today)
        val near = StockRecommender.calculate(rice.copy(stock = 21), listOf(receipt(21)), today)
        val sufficient = StockRecommender.calculate(rice.copy(stock = 100), listOf(receipt(21)), today)
        val unavailable = StockRecommender.calculate(rice, emptyList(), today)
        assertEquals(listOf(true, false, false, false), listOf(restock, near, sufficient, unavailable)
            .map(RecommendationFilter.RESTOCK::matches))
        assertEquals(listOf(false, true, false, false), listOf(restock, near, sufficient, unavailable)
            .map(RecommendationFilter.NEAR::matches))
        assertEquals(listOf(false, false, true, false), listOf(restock, near, sufficient, unavailable)
            .map(RecommendationFilter.SUFFICIENT::matches))
        assertTrue(RecommendationFilter.ALL.matches(unavailable))
    }
    @Test fun fractionalThresholdIsRoundedUp() {
        assertEquals(7L, StockRecommender.calculate(rice, listOf(receipt(1)), today).reorderPoint)
    }
    @Test fun stockUpdatesCombineDuplicateLines() {
        val r = receipt(1).copy(items = listOf(ReceiptItem(rice.name, 1, 1, false), ReceiptItem("  BERAS   5 kg ", 2, 1, false)))
        assertEquals(1, Inventory.apply(r, listOf(rice)).single().stock)
    }
    @Test fun stockIncreasesOnlyOnPurchase() {
        assertEquals(9, Inventory.apply(receipt(5, type = ReceiptType.PURCHASE), listOf(rice)).single().stock)
    }
    @Test fun productUnitsDoNotMixWhenUpdatingStock() {
        val flour = Product(productId("Tepung"), "Tepung", 8, 2, 1, unit = "kg")
        val sale = Receipt("kg-sale", today, items = listOf(ReceiptItem("Tepung", 2, 20000, false, "kg")))
        assertEquals(6, Inventory.apply(sale, listOf(flour)).single().stock)
        assertEquals("kg", Inventory.apply(sale, listOf(flour)).single().unit)
        val incorrect = sale.copy(items = listOf(ReceiptItem("Tepung", 2, 20000, false, "pcs")))
        assertThrows(IllegalArgumentException::class.java) { Inventory.apply(incorrect, listOf(flour)) }
    }
    @Test fun kilogramsAndLitersConvertAutomaticallyWhenWhole() {
        val riceKg = Product(productId("Beras"), "Beras", 4, 2, 1, unit = "kg")
        val sale = Receipt("sale-grams", today, items = listOf(ReceiptItem("Beras", 1_000, 10, false, "g")))
        val after = Inventory.apply(sale, listOf(riceKg)).single()
        assertEquals(3, after.stock)
        assertEquals("kg", after.unit)
        assertEquals(4, Inventory.revert(sale, listOf(after)).single().stock)
        assertEquals(1.0 / 7, StockRecommender.calculate(riceKg, listOf(sale), today).averageDailySales, 0.00001)

        val milk = Product(productId("Susu"), "Susu", 3, 2, 1, unit = "liter")
        val purchase = Receipt("buy-ml", today, ReceiptType.PURCHASE,
            listOf(ReceiptItem("Susu", 2_000, 20, false, "ml")))
        assertEquals(5, Inventory.apply(purchase, listOf(milk)).single().stock)
    }
    @Test fun fractionalKilogramsSwitchInventoryToGramsWithoutRounding() {
        val riceKg = Product(productId("Beras"), "Beras", 2, 2, 1, unit = "kg")
        val sale = Receipt("half-kg", today, items = listOf(ReceiptItem("Beras", 500, 20, false, "g")))
        val after = Inventory.apply(sale, listOf(riceKg)).single()
        assertEquals("g", after.unit)
        assertEquals(1_500, after.stock)
        assertEquals(1_000, after.safetyStock)
        assertEquals(500.0 / 7, StockRecommender.calculate(after, listOf(sale), today).averageDailySales, 0.00001)
        assertEquals(2_000, Inventory.revert(sale, listOf(after)).single().stock)
    }
    @Test fun unrelatedUnitsNeedAnExplicitPackageSize() {
        assertNull(StockUnit.convert(1, "pcs", "kg"))
        assertNull(StockUnit.convert(1, "dus", "pcs"))
        assertNull(StockUnit.convert(500, "g", "kg"))
        assertEquals(2_000L, StockUnit.convert(2, "liter", "ml"))
    }
    @Test fun firstReceiptCreatesProductUsingItsUnit() {
        val purchase = Receipt("sheet-purchase", today, ReceiptType.PURCHASE,
            listOf(ReceiptItem("Cover A3", 3, 8000, false, "lembar")))
        val result = Inventory.apply(purchase, emptyList()).single()
        assertEquals("lembar", result.unit)
        assertNull(result.stock)
    }
    @Test fun recommendationDoesNotCombineDifferentUnits() {
        val flour = Product(productId("Tepung"), "Tepung", 8, 2, 1, unit = "kg")
        val oldSale = Receipt("old-unit", today, items = listOf(ReceiptItem("Tepung", 4, 10000, false, "pcs")))
        val suggestion = StockRecommender.calculate(flour, listOf(oldSale), today)
        assertTrue(suggestion.unitMismatch)
        assertNull(suggestion.reorderPoint)
        assertEquals("Satuan nota berbeda", suggestion.status)
    }
    @Test fun salesAnalysisDoesNotAverageDifferentUnits() {
        val records = listOf(
            receipt(3),
            Receipt("kg-sale", today, items = listOf(ReceiptItem("Tepung", 2, 20000, false, "kg")))
        )
        val result = SalesAnalysis.calculate(records, Period.TODAY, today)
        assertNull(result.quantityUnit)
        assertNull(result.quantityChange)
        assertEquals(setOf("pcs", "kg"), result.bestSellers.map { it.unit }.toSet())
    }
    @Test fun unknownOpeningStockStaysUnknown() {
        val p = Inventory.apply(receipt(2), emptyList()).single()
        assertNull(p.stock)
        assertFalse(p.complete)
    }
    @Test fun openingStockAccountsForSavedSalesAndPurchasesOnce() {
        val earlier = receipt(3, daysAgo = 2)
        val purchase = receipt(5, daysAgo = 1, type = ReceiptType.PURCHASE)
        assertEquals(12, Inventory.stockAfterHistory(10, rice.id, "pcs", listOf(purchase, earlier)))
        assertEquals(10, Inventory.stockAfterHistory(10, rice.id, "pcs", emptyList()))
        assertEquals(10, Inventory.revert(purchase,
            Inventory.apply(purchase, listOf(rice.copy(stock = 10)))).single().stock)
        val grams = Receipt("gram-sale", today, items = listOf(ReceiptItem(rice.name, 1_000, 10, false, "g")))
        assertEquals(9, Inventory.stockAfterHistory(10, rice.id, "kg", listOf(grams)))
    }
    @Test fun openingStockRejectsNegativeBalanceAndMismatchedUnits() {
        assertThrows(IllegalArgumentException::class.java) {
            Inventory.stockAfterHistory(2, rice.id, "pcs", listOf(receipt(3)))
        }
        assertThrows(IllegalArgumentException::class.java) {
            Inventory.stockAfterHistory(10, rice.id, "kg", listOf(receipt(3)))
        }
    }
    @Test fun insufficientStockRejectsWholeTransactionWithoutMutatingInput() {
        val initial = listOf(rice)
        assertThrows(IllegalArgumentException::class.java) { Inventory.apply(receipt(5), initial) }
        assertEquals(4, initial.single().stock)
    }
    @Test fun futureReceiptCannotChangeStock() {
        val initial = listOf(rice)
        assertThrows(IllegalArgumentException::class.java) {
            Inventory.apply(receipt(1).copy(date = LocalDate.now().plusDays(1)), initial)
        }
        assertEquals(4, initial.single().stock)
    }
    @Test fun unreviewedOrInvalidItemsCannotBeSaved() {
        assertThrows(IllegalArgumentException::class.java) { Inventory.validate(receipt(1).copy(items = listOf(ReceiptItem(rice.name, 1, 10, true)))) }
        assertThrows(IllegalArgumentException::class.java) { Inventory.validate(receipt(0)) }
        assertThrows(IllegalArgumentException::class.java) { Inventory.validate(receipt(1).copy(items = emptyList())) }
    }
    @Test fun negativeAndOverflowStockCannotBeStored() {
        assertThrows(IllegalArgumentException::class.java) { Inventory.validateProduct(rice.copy(stock = -1)) }
        assertThrows(IllegalArgumentException::class.java) { Inventory.apply(receipt(1, type = ReceiptType.PURCHASE), listOf(rice.copy(stock = 1_000_000_000))) }
    }
    @Test fun productMatchingNormalizesCaseAndWhitespaceButPreservesSize() {
        assertEquals(productId("Beras 5 kg"), productId("  BERAS   5 kg "))
        assertNotEquals(productId("Beras 5 kg"), productId("Beras 10 kg"))
    }
    @Test fun comparisonUsesEqualLengthCalendarPeriods() {
        val result = SalesAnalysis.calculate(listOf(receipt(10), receipt(5, 7)), Period.WEEK, today)
        assertEquals(100.0, result.revenueChange!!, 0.0001)
        assertEquals(100.0, result.quantityChange!!, 0.0001)
        assertEquals(7, result.trend.size)
    }
    @Test fun noPreviousSalesReturnsUndefinedChangeNotInfinity() {
        assertNull(SalesAnalysis.calculate(listOf(receipt(1)), Period.TODAY, today).revenueChange)
    }
    @Test fun allPeriodHasNoMisleadingPriorPeriodComparison() {
        assertNull(SalesAnalysis.calculate(listOf(receipt(1, 20), receipt(3)), Period.ALL, today).revenueChange)
    }
    @Test fun bestSellersRankByUnitsAndExcludePurchases() {
        val result = SalesAnalysis.calculate(listOf(receipt(1), receipt(5, name = "Gula"), receipt(100, type = ReceiptType.PURCHASE)), Period.TODAY, today)
        assertEquals("Gula", result.bestSellers.first().name)
        assertEquals(2, result.transactions)
    }
    @Test fun monetaryBoundsAvoidLongOverflow() {
        val item = ReceiptItem("Barang", 1_000_000, 1_000_000_000, false)
        val r = receipt(1).copy(items = List(100) { item })
        Inventory.validate(r)
        assertEquals(100_000_000_000_000_000L, r.total)
        assertFalse(item.copy(unitPrice = Long.MAX_VALUE).valid)
    }
    @Test fun revertRestoresSaleAndDeductsPurchase() {
        val sale = receipt(3, type = ReceiptType.SALE)
        val afterSale = Inventory.apply(sale, listOf(rice))
        assertEquals(1, afterSale.single().stock)
        assertEquals(4, Inventory.revert(sale, afterSale).single().stock)

        val purchase = receipt(5, type = ReceiptType.PURCHASE)
        val afterPurchase = Inventory.apply(purchase, listOf(rice))
        assertEquals(9, afterPurchase.single().stock)
        assertEquals(4, Inventory.revert(purchase, afterPurchase).single().stock)
    }
    @Test fun deletingHistoricalReceiptDoesNotChangeLaterPhysicalStockCount() {
        val beforeCount = receipt(3).copy(createdAt = 100L)
        val afterCount = receipt(2).copy(createdAt = 300L)
        val current = rice.copy(stock = 7, stockBaselineAt = 200L)
        assertEquals(7, Inventory.revert(beforeCount, listOf(current)).single().stock)
        assertEquals(9, Inventory.revert(afterCount, listOf(current)).single().stock)
        assertEquals(10, Inventory.revert(beforeCount, listOf(current.copy(stockBaselineAt = null))).single().stock)
        val oldPurchase = receipt(5, type = ReceiptType.PURCHASE).copy(createdAt = 100L)
        assertEquals(7, Inventory.revert(oldPurchase, listOf(current)).single().stock)
    }
    @Test fun revertPurchaseRejectsNegativeStock() {
        assertThrows(IllegalArgumentException::class.java) {
            Inventory.revert(receipt(10, type = ReceiptType.PURCHASE), listOf(rice))
        }
    }
}
