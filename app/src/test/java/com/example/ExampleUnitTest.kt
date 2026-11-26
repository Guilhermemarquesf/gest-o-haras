package com.example

import com.example.ai.EquiAiAssistant
import com.example.data.FeedStockNotificationHelper
import com.example.data.QrCodeHelper
import com.example.data.ReportExportHelper
import com.example.data.ReportPeriodFilter
import com.example.data.SanitaryCalendarHelper
import com.example.model.AllocationType
import com.example.model.FeedItem
import com.example.model.FinancialCategory
import com.example.model.FinancialEntry
import com.example.model.FinancialEntryType
import com.example.model.FinancialStatus
import com.example.model.HealthRecord
import com.example.model.HealthRecordType
import com.example.model.Horse
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

class ExampleUnitTest {
  @Test
  fun horse_toCreateMap_preservesMultiTenantOrganizationIdAndTrimsFields() {
    val horse = Horse(
      orgId = "haras_alpha",
      organization_id = "haras_alpha",
      ownerId = "owner_1",
      memberUids = listOf("owner_1", "vet_2"),
      name = "  Imperador da Serra  ",
      breed = "  Mangalarga Marchador  ",
      birthDate = " 2020-05-12 "
    )
    val payload = horse.toCreateMap()
    assertEquals("haras_alpha", payload["orgId"])
    assertEquals("haras_alpha", payload["organization_id"])
    assertEquals("Imperador da Serra", payload["name"])
    assertEquals("Mangalarga Marchador", payload["breed"])
    assertEquals("2020-05-12", payload["birthDate"])
  }

  @Test
  fun financialEntry_allocatesPerHorseAndExcludesReversed() {
    val entry = FinancialEntry(
      orgId = "haras_alpha",
      organization_id = "haras_alpha",
      ownerId = "owner_1",
      memberUids = listOf("owner_1"),
      financeViewerUids = listOf("owner_1"),
      entryType = FinancialEntryType.DESPESA.name,
      category = FinancialCategory.RACAO.name,
      description = "  Ração 14%  ",
      totalAmount = 600.0,
      allocationType = AllocationType.GRUPO_CAVALOS.name,
      horseIds = listOf("h1", "h2", "h3")
    )
    val payload = entry.toCreateMap()
    assertEquals("haras_alpha", payload["orgId"])
    assertEquals("haras_alpha", payload["organization_id"])
    assertEquals("Ração 14%", payload["description"])
    assertEquals(200.0, entry.amountForHorse("h2"), 0.001)
    assertEquals(0.0, entry.revenueForHorse("h2"), 0.001)

    val reversed = entry.copy(reversed = true)
    assertEquals(0.0, reversed.amountForHorse("h2"), 0.001)
  }

  @Test
  fun qrCodeHelper_matchesHorseByDeepLinkStallUriAndLocation() {
    val horses = listOf(
      Horse(id = "h_1", name = "Trovão", location = "Baia 01", registrationNumber = "ABCCMM-101"),
      Horse(id = "h_2", name = "Estrela", location = "Baia 07", microchip = "900112000334")
    )

    assertEquals("h_1", QrCodeHelper.findHorseByQrPayload("EQUIGESTAO://horse/haras_1/h_1", horses)?.id)
    assertEquals("h_2", QrCodeHelper.findHorseByQrPayload("EQUIGESTAO://stall/Baia 07", horses)?.id)
    assertEquals("h_1", QrCodeHelper.findHorseByQrPayload("Baia 01", horses)?.id)
    assertEquals("h_2", QrCodeHelper.findHorseByQrPayload("900112000334", horses)?.id)
    assertNull(QrCodeHelper.findHorseByQrPayload("EQUIGESTAO://horse/haras_1/unknown", horses))
  }

  @Test
  fun equiAiAssistant_normalizesAndParsesReceiptDates() {
    assertEquals("2026-11-24", EquiAiAssistant.normalizeIsoDate("24/11/2026"))
    assertEquals("2026-11-24", EquiAiAssistant.normalizeIsoDate(" 2026-11-24 "))
    assertEquals("", EquiAiAssistant.normalizeIsoDate("invalido"))

    assertNotNull(EquiAiAssistant.parseIsoDateToMillis("24/11/2026"))
    assertNotNull(EquiAiAssistant.parseIsoDateToMillis("2026-11-24"))
    assertNull(EquiAiAssistant.parseIsoDateToMillis("2026-99-99"))
  }

  @Test
  fun sanitaryCalendarHelper_extractsVaccinationAndDewormingTasksAndMonthGrid() {
    val now = 1_764_000_000_000L
    val dayMs = 86_400_000L
    val records = listOf(
      HealthRecord(
        id = "vac_due",
        horseId = "h1",
        horseName = "Trovão",
        recordType = HealthRecordType.VACINA.name,
        title = "Influenza Equina",
        appliedDateMillis = now - 190 * dayMs,
        nextDueDateMillis = now - 2 * dayMs,
        completed = true
      ),
      HealthRecord(
        id = "verm_upcoming",
        horseId = "h2",
        horseName = "Estrela",
        recordType = HealthRecordType.VERMIFUGO.name,
        title = "Ivermectina",
        appliedDateMillis = now - 85 * dayMs,
        nextDueDateMillis = now + 5 * dayMs,
        completed = true
      ),
      HealthRecord(
        id = "vac_done_no_booster",
        horseId = "h1",
        horseName = "Trovão",
        recordType = HealthRecordType.VACINA.name,
        title = "Raiva Anual",
        appliedDateMillis = now,
        nextDueDateMillis = null,
        completed = true
      ),
      HealthRecord(
        id = "aie_exam",
        horseId = "h1",
        horseName = "Trovão",
        recordType = HealthRecordType.EXAME_AIE.name,
        title = "Exame AIE",
        appliedDateMillis = now - 55 * dayMs,
        nextDueDateMillis = now + 5 * dayMs,
        completed = true
      )
    )

    val vaccineAndDeworm = SanitaryCalendarHelper.extractScheduleTasks(
      records = records,
      onlyVaccineAndDeworming = true,
      nowMillis = now
    )
    assertEquals(3, vaccineAndDeworm.size)
    assertTrue(vaccineAndDeworm.first { it.record.id == "vac_due" }.isOverdue)
    assertFalse(vaccineAndDeworm.first { it.record.id == "verm_upcoming" }.isCompleted)
    assertTrue(vaccineAndDeworm.first { it.record.id == "vac_done_no_booster" }.isCompleted)

    val allSanitary = SanitaryCalendarHelper.extractScheduleTasks(
      records = records,
      onlyVaccineAndDeworming = false,
      nowMillis = now
    )
    assertEquals(4, allSanitary.size)

    val grid = SanitaryCalendarHelper.buildMonthGrid(2026, Calendar.NOVEMBER)
    assertTrue(grid.size % 7 == 0)
    assertEquals(30, grid.count { it.dayOfMonth != null })
  }

  @Test
  fun feedStockNotificationHelper_detectsOnlyBrandsStrictlyBelowUserThreshold() {
    val items = listOf(
      FeedItem(id = "f1", name = "Ração Atleta", stockQty = 35.0, minStockQty = 50.0),
      FeedItem(id = "f2", name = "Ração Manutenção", stockQty = 100.0, minStockQty = 100.0),
      FeedItem(id = "f3", name = "Ração Potro", stockQty = 10.0, minStockQty = 100.0),
      FeedItem(id = "f4", name = "Sal Mineral", stockQty = 5.0, minStockQty = 0.0)
    )

    val low = FeedStockNotificationHelper.findLowStockFeedItems(items)
    assertEquals(2, low.size)
    assertEquals("f3", low[0].id) // Lowest stock/threshold ratio first (10%)
    assertEquals("f1", low[1].id) // Second (70%)
  }

  @Test
  fun reportExportHelper_buildsFinanceAndInventoryAccountingSummariesAndCsv() {
    val now = 1_764_000_000_000L
    val dayMs = 86_400_000L
    val entries = listOf(
      FinancialEntry(
        id = "e1",
        entryType = FinancialEntryType.RECEITA.name,
        category = FinancialCategory.PENSAO.name,
        description = "Mensalidade Baia 02",
        totalAmount = 2500.0,
        status = FinancialStatus.PAGO.name,
        dateMillis = now - 2 * dayMs
      ),
      FinancialEntry(
        id = "e2",
        entryType = FinancialEntryType.DESPESA.name,
        category = FinancialCategory.RACAO.name,
        description = "Compra Ração Atleta",
        totalAmount = 900.0,
        status = FinancialStatus.PENDENTE.name,
        dateMillis = now - 5 * dayMs
      ),
      FinancialEntry(
        id = "e3",
        entryType = FinancialEntryType.DESPESA.name,
        category = FinancialCategory.VETERINARIO.name,
        description = "Lançamento Estornado",
        totalAmount = 400.0,
        reversed = true,
        reversalReason = "Duplicidade",
        dateMillis = now - 1 * dayMs
      ),
      FinancialEntry(
        id = "e4",
        entryType = FinancialEntryType.DESPESA.name,
        category = FinancialCategory.MANUTENCAO.name,
        description = "Despesa Antiga",
        totalAmount = 500.0,
        dateMillis = now - 45 * dayMs
      )
    )

    val summary30d = ReportExportHelper.buildFinanceAccountingSummary(
      entries = entries,
      period = ReportPeriodFilter.LAST_30_DAYS,
      includeReversed = false,
      nowMillis = now
    )
    assertEquals(2, summary30d.filteredEntries.size)
    assertEquals(2500.0, summary30d.activeRevenue, 0.001)
    assertEquals(900.0, summary30d.activeExpense, 0.001)
    assertEquals(1600.0, summary30d.netResult, 0.001)
    assertEquals(900.0, summary30d.pendingAmount, 0.001)
    assertEquals(1, summary30d.reversedCount)

    val financeCsv = ReportExportHelper.buildFinanceCsvContent(
      orgName = "Haras Teste",
      entries = entries,
      period = ReportPeriodFilter.LAST_30_DAYS,
      includeReversed = true,
      nowMillis = now
    )
    assertTrue(financeCsv.contains("Mensalidade Baia 02"))
    assertTrue(financeCsv.contains("RESUMO CONTABIL"))
    assertTrue(financeCsv.contains("1600.00"))

    val feedItems = listOf(
      FeedItem(id = "i1", name = "Ração Equina", stockQty = 20.0, minStockQty = 50.0, avgUnitPrice = 4.0),
      FeedItem(id = "i2", name = "Feno Tifton", stockQty = 100.0, minStockQty = 30.0, avgUnitPrice = 2.5)
    )
    val invSummary = ReportExportHelper.buildInventoryAccountingSummary(feedItems, nowMillis = now)
    assertEquals(330.0, invSummary.totalValuation, 0.001)
    assertEquals(1, invSummary.lowStockCount)

    val invCsv = ReportExportHelper.buildInventoryCsvContent("Haras Teste", feedItems, nowMillis = now)
    assertTrue(invCsv.contains("ESTOQUE_BAIXO"))
    assertTrue(invCsv.contains("330.00"))
  }
}
