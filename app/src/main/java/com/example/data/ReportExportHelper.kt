package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.model.*
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class ExportReportKind(val labelPt: String, val labelEn: String) {
    FINANCE("Financeiro Contábil", "Financial Accounting"),
    INVENTORY("Estoque & Valoração", "Inventory & Valuation")
}

enum class ExportFormat(
    val label: String,
    val extension: String,
    val mimeType: String
) {
    PDF("PDF", "pdf", "application/pdf"),
    CSV("CSV (Excel)", "csv", "text/csv")
}

enum class ReportPeriodFilter(val labelPt: String, val labelEn: String) {
    CURRENT_MONTH("Mês Atual", "Current Month"),
    LAST_30_DAYS("Últimos 30 dias", "Last 30 Days"),
    LAST_90_DAYS("Últimos 90 dias", "Last 90 Days"),
    ALL_TIME("Todo o Período", "All Time")
}

data class FinanceAccountingSummary(
    val filteredEntries: List<FinancialEntry>,
    val activeRevenue: Double,
    val activeExpense: Double,
    val netResult: Double,
    val pendingAmount: Double,
    val overdueAmount: Double,
    val reversedCount: Int,
    val categoryTotals: List<Pair<FinancialCategory, Double>>
)

data class InventoryAccountingSummary(
    val items: List<FeedItem>,
    val totalValuation: Double,
    val lowStockCount: Int,
    val expiredOrExpiringCount: Int,
    val categoryTotals: List<Pair<FeedCategory, Double>>
)

object ReportExportHelper {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_H = 28f
    private const val MARGIN_TOP = 32f
    private const val PAGE_BOTTOM = 796f

    private val brLocale: Locale = Locale.forLanguageTag("pt-BR")

    private fun fmtDate(millis: Long?): String {
        if (millis == null || millis <= 0L) return ""
        return SimpleDateFormat("dd/MM/yyyy", brLocale).format(Date(millis))
    }

    private fun fmtDateTime(millis: Long): String =
        SimpleDateFormat("dd/MM/yyyy HH:mm", brLocale).format(Date(millis))

    private fun fmtBrl(amount: Double): String =
        NumberFormat.getCurrencyInstance(brLocale).format(amount)

    private fun escapeCsv(value: String): String {
        val clean = value.replace("\r\n", " ").replace("\n", " ")
        return if (clean.contains(";") || clean.contains("\"") || clean.contains(",")) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }

    fun filterEntriesByPeriod(
        entries: List<FinancialEntry>,
        period: ReportPeriodFilter,
        nowMillis: Long = System.currentTimeMillis()
    ): List<FinancialEntry> {
        val dayMs = 86_400_000L
        return when (period) {
            ReportPeriodFilter.CURRENT_MONTH -> {
                val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
                val year = cal.get(Calendar.YEAR)
                val month = cal.get(Calendar.MONTH)
                val startCal = Calendar.getInstance().apply {
                    clear()
                    set(Calendar.YEAR, year)
                    set(Calendar.MONTH, month)
                    set(Calendar.DAY_OF_MONTH, 1)
                }
                val startMillis = startCal.timeInMillis
                entries.filter { it.dateMillis >= startMillis }
            }
            ReportPeriodFilter.LAST_30_DAYS -> {
                val cutoff = nowMillis - 30L * dayMs
                entries.filter { it.dateMillis >= cutoff }
            }
            ReportPeriodFilter.LAST_90_DAYS -> {
                val cutoff = nowMillis - 90L * dayMs
                entries.filter { it.dateMillis >= cutoff }
            }
            ReportPeriodFilter.ALL_TIME -> entries
        }
    }

    fun buildFinanceAccountingSummary(
        entries: List<FinancialEntry>,
        period: ReportPeriodFilter,
        includeReversed: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): FinanceAccountingSummary {
        val periodEntries = filterEntriesByPeriod(entries, period, nowMillis)
            .sortedByDescending { it.dateMillis }
        val active = periodEntries.filter { !it.reversed }
        val revenue = active
            .filter { it.entryType == FinancialEntryType.RECEITA.name }
            .sumOf { it.totalAmount }
        val expense = active
            .filter { it.entryType == FinancialEntryType.DESPESA.name }
            .sumOf { it.totalAmount }
        val pending = active
            .filter { it.status == FinancialStatus.PENDENTE.name }
            .sumOf { it.totalAmount }
        val overdue = active
            .filter { it.status == FinancialStatus.ATRASADO.name }
            .sumOf { it.totalAmount }
        val categories = active
            .filter { it.entryType == FinancialEntryType.DESPESA.name }
            .groupBy { FinancialCategory.fromRaw(it.category) }
            .map { (cat, list) -> cat to list.sumOf { it.totalAmount } }
            .sortedByDescending { it.second }

        val displayed = if (includeReversed) periodEntries else active
        return FinanceAccountingSummary(
            filteredEntries = displayed,
            activeRevenue = revenue,
            activeExpense = expense,
            netResult = revenue - expense,
            pendingAmount = pending,
            overdueAmount = overdue,
            reversedCount = periodEntries.count { it.reversed },
            categoryTotals = categories
        )
    }

    fun buildInventoryAccountingSummary(
        feedItems: List<FeedItem>,
        nowMillis: Long = System.currentTimeMillis()
    ): InventoryAccountingSummary {
        val sorted = feedItems.sortedBy { it.name }
        val totalVal = sorted.sumOf { (it.stockQty * it.avgUnitPrice).coerceAtLeast(0.0) }
        val lowCount = sorted.count { it.minStockQty > 0.0 && it.stockQty < it.minStockQty }
        val expLimit = nowMillis + 30L * 86_400_000L
        val expCount = sorted.count { it.expiryDateMillis != null && it.expiryDateMillis <= expLimit }
        val catTotals = sorted
            .groupBy { FeedCategory.fromRaw(it.category) }
            .map { (cat, list) ->
                cat to list.sumOf { (it.stockQty * it.avgUnitPrice).coerceAtLeast(0.0) }
            }
            .sortedByDescending { it.second }

        return InventoryAccountingSummary(
            items = sorted,
            totalValuation = totalVal,
            lowStockCount = lowCount,
            expiredOrExpiringCount = expCount,
            categoryTotals = catTotals
        )
    }

    fun buildFinanceCsvContent(
        orgName: String,
        entries: List<FinancialEntry>,
        period: ReportPeriodFilter,
        includeReversed: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val summary = buildFinanceAccountingSummary(entries, period, includeReversed, nowMillis)
        val sb = StringBuilder()
        sb.appendLine("Data;Tipo;Categoria;Descricao;ValorTotal;Status;Rateio;Cavalos;Cliente;Estornado;MotivoEstorno;Observacoes")
        summary.filteredEntries.forEach { e ->
            sb.appendLine(
                listOf(
                    fmtDate(e.dateMillis),
                    FinancialEntryType.fromRaw(e.entryType).label,
                    FinancialCategory.fromRaw(e.category).label,
                    e.description,
                    "%.2f".format(Locale.US, e.totalAmount),
                    FinancialStatus.fromRaw(e.status).label,
                    AllocationType.fromRaw(e.allocationType).label,
                    e.horseNamesSummary,
                    e.clientName.orEmpty(),
                    if (e.reversed) "SIM" else "NAO",
                    e.reversalReason,
                    e.notes
                ).joinToString(";") { escapeCsv(it) }
            )
        }
        sb.appendLine()
        sb.appendLine(listOf("RESUMO CONTABIL", orgName, period.labelPt, fmtDateTime(nowMillis)).joinToString(";") { escapeCsv(it) })
        sb.appendLine(listOf("Receitas Ativas", "%.2f".format(Locale.US, summary.activeRevenue)).joinToString(";") { escapeCsv(it) })
        sb.appendLine(listOf("Despesas Ativas", "%.2f".format(Locale.US, summary.activeExpense)).joinToString(";") { escapeCsv(it) })
        sb.appendLine(listOf("Saldo Liquido", "%.2f".format(Locale.US, summary.netResult)).joinToString(";") { escapeCsv(it) })
        sb.appendLine(listOf("Pendente", "%.2f".format(Locale.US, summary.pendingAmount)).joinToString(";") { escapeCsv(it) })
        sb.appendLine(listOf("Atrasado", "%.2f".format(Locale.US, summary.overdueAmount)).joinToString(";") { escapeCsv(it) })
        return sb.toString()
    }

    fun buildInventoryCsvContent(
        orgName: String,
        feedItems: List<FeedItem>,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val summary = buildInventoryAccountingSummary(feedItems, nowMillis)
        val sb = StringBuilder()
        sb.appendLine("Insumo;Categoria;Subtipo;Saldo;Unidade;EstoqueMinimo;StatusAlerta;PrecoMedio;ValorTotalEstoque;Lote;Validade;Fornecedor;NotaFiscal")
        summary.items.forEach { item ->
            val totalItemValue = (item.stockQty * item.avgUnitPrice).coerceAtLeast(0.0)
            val statusFlag = if (item.minStockQty > 0.0 && item.stockQty < item.minStockQty) {
                "ESTOQUE_BAIXO"
            } else {
                "OK"
            }
            sb.appendLine(
                listOf(
                    item.name,
                    FeedCategory.fromRaw(item.category).label,
                    item.subType,
                    "%.2f".format(Locale.US, item.stockQty),
                    item.unit,
                    "%.2f".format(Locale.US, item.minStockQty),
                    statusFlag,
                    "%.2f".format(Locale.US, item.avgUnitPrice),
                    "%.2f".format(Locale.US, totalItemValue),
                    item.batchNumber,
                    fmtDate(item.expiryDateMillis),
                    item.lastSupplier,
                    item.lastInvoice
                ).joinToString(";") { escapeCsv(it) }
            )
        }
        sb.appendLine()
        sb.appendLine(listOf("RESUMO CONTABIL DE ESTOQUE", orgName, fmtDateTime(nowMillis)).joinToString(";") { escapeCsv(it) })
        sb.appendLine(listOf("Total de Itens", summary.items.size.toString()).joinToString(";") { escapeCsv(it) })
        sb.appendLine(listOf("Valor Total em Estoque", "%.2f".format(Locale.US, summary.totalValuation)).joinToString(";") { escapeCsv(it) })
        sb.appendLine(listOf("Itens Abaixo do Minimo", summary.lowStockCount.toString()).joinToString(";") { escapeCsv(it) })
        return sb.toString()
    }

    fun defaultFileName(
        kind: ExportReportKind,
        format: ExportFormat,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))
        val prefix = when (kind) {
            ExportReportKind.FINANCE -> "equigestao_financeiro_contabil"
            ExportReportKind.INVENTORY -> "equigestao_estoque_contabil"
        }
        return "${prefix}_$stamp.${format.extension}"
    }

    fun generateFinancePdfBytes(
        orgName: String,
        entries: List<FinancialEntry>,
        period: ReportPeriodFilter,
        includeReversed: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): ByteArray {
        val summary = buildFinanceAccountingSummary(entries, period, includeReversed, nowMillis)
        val doc = PdfDocument()
        val p = PdfStylePaints()
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
        var canvas = page.canvas

        fun drawFooter(c: android.graphics.Canvas, num: Int) {
            c.drawLine(MARGIN_H, PAGE_BOTTOM + 6f, PAGE_WIDTH - MARGIN_H, PAGE_BOTTOM + 6f, p.divider)
            c.drawText(
                "EquiGestao Pro • Relatorio Financeiro Contabil • $orgName",
                MARGIN_H,
                PAGE_BOTTOM + 20f,
                p.footer
            )
            val pageStr = "Pagina $num"
            c.drawText(
                pageStr,
                PAGE_WIDTH - MARGIN_H - p.footer.measureText(pageStr),
                PAGE_BOTTOM + 20f,
                p.footer
            )
        }

        fun drawTableHeader(c: android.graphics.Canvas, topY: Float): Float {
            c.drawRect(MARGIN_H, topY, PAGE_WIDTH - MARGIN_H, topY + 20f, p.tableHeaderBg)
            val textY = topY + 13.5f
            c.drawText("DATA", MARGIN_H + 4f, textY, p.tableHeaderText)
            c.drawText("TIPO", MARGIN_H + 60f, textY, p.tableHeaderText)
            c.drawText("CATEGORIA", MARGIN_H + 105f, textY, p.tableHeaderText)
            c.drawText("DESCRICAO / RATEIO", MARGIN_H + 185f, textY, p.tableHeaderText)
            c.drawText("STATUS", MARGIN_H + 392f, textY, p.tableHeaderText)
            val amtHeader = "VALOR (R$)"
            c.drawText(amtHeader, PAGE_WIDTH - MARGIN_H - 4f - p.tableHeaderText.measureText(amtHeader), textY, p.tableHeaderText)
            return topY + 22f
        }

        var y = drawHeaderBanner(
            canvas = canvas,
            p = p,
            title = "RELATORIO FINANCEIRO CONTABIL",
            orgName = orgName,
            subtitle = "Periodo: ${period.labelPt} • Gerado em ${fmtDateTime(nowMillis)}"
        )

        // Summary KPI cards
        val boxWidth = (PAGE_WIDTH - MARGIN_H * 2 - 16f) / 3f
        drawSummaryBox(canvas, p, MARGIN_H, y, boxWidth, "RECEITAS ATIVAS", fmtBrl(summary.activeRevenue), Color.rgb(16, 124, 65))
        drawSummaryBox(canvas, p, MARGIN_H + boxWidth + 8f, y, boxWidth, "DESPESAS ATIVAS", fmtBrl(summary.activeExpense), Color.rgb(185, 28, 28))
        val netColor = if (summary.netResult >= 0) Color.rgb(16, 124, 65) else Color.rgb(185, 28, 28)
        drawSummaryBox(canvas, p, MARGIN_H + (boxWidth + 8f) * 2f, y, boxWidth, "SALDO LIQUIDO", fmtBrl(summary.netResult), netColor)
        y += 50f

        canvas.drawText(
            "Pendente: ${fmtBrl(summary.pendingAmount)}   |   Atrasado: ${fmtBrl(summary.overdueAmount)}   |   Estornos no periodo: ${summary.reversedCount}",
            MARGIN_H,
            y,
            p.meta
        )
        y += 14f

        if (summary.categoryTotals.isNotEmpty()) {
            canvas.drawText("Resumo de Despesas por Categoria Contabil:", MARGIN_H, y + 4f, p.sectionTitle)
            y += 18f
            summary.categoryTotals.take(6).chunked(2).forEach { pair ->
                val left = pair[0]
                val leftStr = "${left.first.label}: ${fmtBrl(left.second)}"
                canvas.drawText(leftStr, MARGIN_H + 6f, y, p.body)
                if (pair.size > 1) {
                    val right = pair[1]
                    val rightStr = "${right.first.label}: ${fmtBrl(right.second)}"
                    canvas.drawText(rightStr, PAGE_WIDTH / 2f, y, p.body)
                }
                y += 13f
            }
            y += 6f
        }

        canvas.drawText("Lancamentos (${summary.filteredEntries.size}):", MARGIN_H, y + 4f, p.sectionTitle)
        y += 12f
        y = drawTableHeader(canvas, y)

        if (summary.filteredEntries.isEmpty()) {
            canvas.drawText("Nenhum lancamento encontrado no periodo selecionado.", MARGIN_H + 4f, y + 16f, p.body)
        } else {
            summary.filteredEntries.forEachIndexed { idx, entry ->
                val rowHeight = 22f
                if (y + rowHeight > PAGE_BOTTOM) {
                    drawFooter(canvas, pageNum)
                    doc.finishPage(page)
                    pageNum++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                    canvas = page.canvas
                    y = MARGIN_TOP
                    y = drawTableHeader(canvas, y)
                }

                if (idx % 2 == 1) {
                    canvas.drawRect(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + rowHeight, p.zebraBg)
                }
                val isExpense = entry.entryType == FinancialEntryType.DESPESA.name
                val textY = y + 14f
                val rowPaint = if (entry.reversed) p.muted else p.body

                canvas.drawText(fmtDate(entry.dateMillis), MARGIN_H + 4f, textY, rowPaint)
                canvas.drawText(if (isExpense) "Desp." else "Rec.", MARGIN_H + 60f, textY, rowPaint)
                canvas.drawText(
                    truncateText(FinancialCategory.fromRaw(entry.category).label, p.body, 74f),
                    MARGIN_H + 105f,
                    textY,
                    rowPaint
                )

                val detail = buildString {
                    if (entry.reversed) append("[ESTORNADO] ")
                    append(entry.description)
                    if (entry.horseNamesSummary.isNotBlank()) append(" (${entry.horseNamesSummary})")
                }
                canvas.drawText(
                    truncateText(detail, p.body, 200f),
                    MARGIN_H + 185f,
                    textY,
                    rowPaint
                )

                val statusStr = if (entry.reversed) "Estornado" else FinancialStatus.fromRaw(entry.status).label
                canvas.drawText(truncateText(statusStr, p.body, 66f), MARGIN_H + 392f, textY, rowPaint)

                val amtPaint = when {
                    entry.reversed -> p.muted
                    isExpense -> p.expenseAmt
                    else -> p.revenueAmt
                }
                val amtStr = (if (isExpense) "- " else "+ ") + fmtBrl(entry.totalAmount)
                canvas.drawText(amtStr, PAGE_WIDTH - MARGIN_H - 4f - amtPaint.measureText(amtStr), textY, amtPaint)
                canvas.drawLine(MARGIN_H, y + rowHeight, PAGE_WIDTH - MARGIN_H, y + rowHeight, p.divider)
                y += rowHeight
            }
        }

        drawFooter(canvas, pageNum)
        doc.finishPage(page)

        return ByteArrayOutputStream().use { out ->
            doc.writeTo(out)
            doc.close()
            out.toByteArray()
        }
    }

    fun generateInventoryPdfBytes(
        orgName: String,
        feedItems: List<FeedItem>,
        nowMillis: Long = System.currentTimeMillis()
    ): ByteArray {
        val summary = buildInventoryAccountingSummary(feedItems, nowMillis)
        val doc = PdfDocument()
        val p = PdfStylePaints()
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
        var canvas = page.canvas

        fun drawFooter(c: android.graphics.Canvas, num: Int) {
            c.drawLine(MARGIN_H, PAGE_BOTTOM + 6f, PAGE_WIDTH - MARGIN_H, PAGE_BOTTOM + 6f, p.divider)
            c.drawText(
                "EquiGestao Pro • Posicao Contabil de Estoque • $orgName",
                MARGIN_H,
                PAGE_BOTTOM + 20f,
                p.footer
            )
            val pageStr = "Pagina $num"
            c.drawText(
                pageStr,
                PAGE_WIDTH - MARGIN_H - p.footer.measureText(pageStr),
                PAGE_BOTTOM + 20f,
                p.footer
            )
        }

        fun drawTableHeader(c: android.graphics.Canvas, topY: Float): Float {
            c.drawRect(MARGIN_H, topY, PAGE_WIDTH - MARGIN_H, topY + 20f, p.tableHeaderBg)
            val textY = topY + 13.5f
            c.drawText("INSUMO / MARCA", MARGIN_H + 4f, textY, p.tableHeaderText)
            c.drawText("CATEG.", MARGIN_H + 162f, textY, p.tableHeaderText)
            c.drawText("SALDO", MARGIN_H + 230f, textY, p.tableHeaderText)
            c.drawText("MINIMO", MARGIN_H + 292f, textY, p.tableHeaderText)
            c.drawText("LOTE / VAL.", MARGIN_H + 348f, textY, p.tableHeaderText)
            c.drawText("CUSTO UN.", MARGIN_H + 428f, textY, p.tableHeaderText)
            val totalHeader = "TOTAL (R$)"
            c.drawText(totalHeader, PAGE_WIDTH - MARGIN_H - 4f - p.tableHeaderText.measureText(totalHeader), textY, p.tableHeaderText)
            return topY + 22f
        }

        var y = drawHeaderBanner(
            canvas = canvas,
            p = p,
            title = "RELATORIO CONTABIL DE ESTOQUE & INSUMOS",
            orgName = orgName,
            subtitle = "Posicao patrimonial e lotes • Gerado em ${fmtDateTime(nowMillis)}"
        )

        val boxWidth = (PAGE_WIDTH - MARGIN_H * 2 - 16f) / 3f
        drawSummaryBox(canvas, p, MARGIN_H, y, boxWidth, "VALOR TOTAL EM ESTOQUE", fmtBrl(summary.totalValuation), Color.rgb(27, 67, 50))
        drawSummaryBox(canvas, p, MARGIN_H + boxWidth + 8f, y, boxWidth, "ITENS CADASTRADOS", "${summary.items.size} insumos", Color.rgb(31, 41, 55))
        val alertColor = if (summary.lowStockCount > 0) Color.rgb(185, 28, 28) else Color.rgb(16, 124, 65)
        drawSummaryBox(canvas, p, MARGIN_H + (boxWidth + 8f) * 2f, y, boxWidth, "ALERTAS ESTOQUE BAIXO", "${summary.lowStockCount} marca(s)", alertColor)
        y += 50f

        if (summary.categoryTotals.isNotEmpty()) {
            canvas.drawText("Valoracao Contabil por Categoria:", MARGIN_H, y + 4f, p.sectionTitle)
            y += 18f
            summary.categoryTotals.chunked(2).forEach { pair ->
                val left = pair[0]
                canvas.drawText("${left.first.label}: ${fmtBrl(left.second)}", MARGIN_H + 6f, y, p.body)
                if (pair.size > 1) {
                    val right = pair[1]
                    canvas.drawText("${right.first.label}: ${fmtBrl(right.second)}", PAGE_WIDTH / 2f, y, p.body)
                }
                y += 13f
            }
            y += 6f
        }

        canvas.drawText("Inventario Detalhado (${summary.items.size} itens):", MARGIN_H, y + 4f, p.sectionTitle)
        y += 12f
        y = drawTableHeader(canvas, y)

        if (summary.items.isEmpty()) {
            canvas.drawText("Nenhum item de estoque cadastrado.", MARGIN_H + 4f, y + 16f, p.body)
        } else {
            summary.items.forEachIndexed { idx, item ->
                val rowHeight = 22f
                if (y + rowHeight > PAGE_BOTTOM) {
                    drawFooter(canvas, pageNum)
                    doc.finishPage(page)
                    pageNum++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                    canvas = page.canvas
                    y = MARGIN_TOP
                    y = drawTableHeader(canvas, y)
                }

                if (idx % 2 == 1) {
                    canvas.drawRect(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + rowHeight, p.zebraBg)
                }
                val textY = y + 14f
                val isLow = item.minStockQty > 0.0 && item.stockQty < item.minStockQty
                val nameDisplay = buildString {
                    append(item.name)
                    if (item.subType.isNotBlank()) append(" (${item.subType})")
                }
                canvas.drawText(truncateText(nameDisplay, p.body, 152f), MARGIN_H + 4f, textY, p.body)
                canvas.drawText(
                    truncateText(FeedCategory.fromRaw(item.category).label, p.body, 62f),
                    MARGIN_H + 162f,
                    textY,
                    p.body
                )
                val qtyStr = "${"%.1f".format(item.stockQty)} ${item.unit}"
                canvas.drawText(
                    truncateText(qtyStr, p.body, 58f),
                    MARGIN_H + 230f,
                    textY,
                    if (isLow) p.expenseAmt else p.body
                )
                val minStr = if (item.minStockQty > 0.0) "${"%.0f".format(item.minStockQty)} ${item.unit}" else "-"
                canvas.drawText(truncateText(minStr, p.body, 52f), MARGIN_H + 292f, textY, p.body)

                val lotStr = buildString {
                    if (item.batchNumber.isNotBlank()) append(item.batchNumber)
                    if (item.expiryDateMillis != null) {
                        if (isNotEmpty()) append(" ")
                        append(fmtDate(item.expiryDateMillis))
                    }
                    if (isEmpty()) append("-")
                }
                canvas.drawText(truncateText(lotStr, p.body, 74f), MARGIN_H + 348f, textY, p.body)

                val unitPriceStr = fmtBrl(item.avgUnitPrice)
                canvas.drawText(truncateText(unitPriceStr, p.body, 54f), MARGIN_H + 428f, textY, p.body)

                val totalVal = (item.stockQty * item.avgUnitPrice).coerceAtLeast(0.0)
                val totalStr = fmtBrl(totalVal)
                canvas.drawText(totalStr, PAGE_WIDTH - MARGIN_H - 4f - p.bodyBold.measureText(totalStr), textY, p.bodyBold)
                canvas.drawLine(MARGIN_H, y + rowHeight, PAGE_WIDTH - MARGIN_H, y + rowHeight, p.divider)
                y += rowHeight
            }
        }

        drawFooter(canvas, pageNum)
        doc.finishPage(page)

        return ByteArrayOutputStream().use { out ->
            doc.writeTo(out)
            doc.close()
            out.toByteArray()
        }
    }

    fun buildExportBytes(
        orgName: String,
        kind: ExportReportKind,
        format: ExportFormat,
        entries: List<FinancialEntry>,
        feedItems: List<FeedItem>,
        period: ReportPeriodFilter,
        includeReversed: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): ByteArray {
        return when (kind) {
            ExportReportKind.FINANCE -> when (format) {
                ExportFormat.PDF -> generateFinancePdfBytes(orgName, entries, period, includeReversed, nowMillis)
                ExportFormat.CSV -> {
                    val csv = buildFinanceCsvContent(orgName, entries, period, includeReversed, nowMillis)
                    byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + csv.toByteArray(Charsets.UTF_8)
                }
            }
            ExportReportKind.INVENTORY -> when (format) {
                ExportFormat.PDF -> generateInventoryPdfBytes(orgName, feedItems, nowMillis)
                ExportFormat.CSV -> {
                    val csv = buildInventoryCsvContent(orgName, feedItems, nowMillis)
                    byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + csv.toByteArray(Charsets.UTF_8)
                }
            }
        }
    }

    fun shareBytesReport(
        context: Context,
        fileName: String,
        mimeType: String,
        subject: String,
        bytes: ByteArray
    ): Boolean {
        return runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(exportDir, fileName)
            file.writeBytes(bytes)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, subject))
            true
        }.getOrDefault(false)
    }

    fun writeBytesToUri(context: Context, uri: Uri, bytes: ByteArray): Boolean {
        return runCatching {
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(bytes)
                stream.flush()
            } ?: return false
            true
        }.getOrDefault(false)
    }

    private fun drawHeaderBanner(
        canvas: android.graphics.Canvas,
        p: PdfStylePaints,
        title: String,
        orgName: String,
        subtitle: String
    ): Float {
        val top = MARGIN_TOP
        val height = 56f
        canvas.drawRoundRect(
            RectF(MARGIN_H, top, PAGE_WIDTH - MARGIN_H, top + height),
            8f,
            8f,
            p.bannerBg
        )
        canvas.drawText(title, MARGIN_H + 14f, top + 20f, p.bannerTitle)
        canvas.drawText(orgName, MARGIN_H + 14f, top + 35f, p.bannerOrg)
        canvas.drawText(subtitle, MARGIN_H + 14f, top + 48f, p.bannerSub)
        return top + height + 14f
    }

    private fun drawSummaryBox(
        canvas: android.graphics.Canvas,
        p: PdfStylePaints,
        x: Float,
        y: Float,
        width: Float,
        label: String,
        value: String,
        accentColor: Int
    ) {
        val height = 38f
        canvas.drawRoundRect(RectF(x, y, x + width, y + height), 6f, 6f, p.cardBg)
        canvas.drawRoundRect(RectF(x, y, x + width, y + height), 6f, 6f, p.cardStroke)
        canvas.drawText(label, x + 8f, y + 13f, p.cardLabel)
        val valPaint = Paint(p.cardValue).apply { color = accentColor }
        canvas.drawText(truncateText(value, valPaint, width - 16f), x + 8f, y + 30f, valPaint)
    }

    private fun truncateText(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        val ellipsis = "..."
        val ellipsisWidth = paint.measureText(ellipsis)
        val count = paint.breakText(text, true, (maxWidth - ellipsisWidth).coerceAtLeast(10f), null)
        return text.take(count) + ellipsis
    }

    private class PdfStylePaints {
        val bannerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(27, 67, 50)
            style = Paint.Style.FILL
        }
        val bannerTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(250, 204, 21)
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bannerOrg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bannerSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(220, 232, 224)
            textSize = 8.5f
        }
        val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(248, 250, 252)
            style = Paint.Style.FILL
        }
        val cardStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val cardLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 7.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cardValue = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val sectionTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val meta = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            textSize = 8f
        }
        val tableHeaderBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            style = Paint.Style.FILL
        }
        val tableHeaderText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 7.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val zebraBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(248, 250, 252)
            style = Paint.Style.FILL
        }
        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 8f
        }
        val bodyBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val muted = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(148, 163, 184)
            textSize = 8f
        }
        val expenseAmt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(185, 28, 28)
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val revenueAmt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(16, 124, 65)
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val divider = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            strokeWidth = 0.6f
        }
        val footer = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 7.5f
        }
    }
}
