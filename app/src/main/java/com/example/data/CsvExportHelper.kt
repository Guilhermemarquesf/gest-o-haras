package com.example.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.model.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CsvExportHelper {

    private fun escapeCsv(value: String): String {
        val clean = value.replace("\r\n", " ").replace("\n", " ")
        return if (clean.contains(";") || clean.contains("\"") || clean.contains(",")) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }

    private fun fmtDate(millis: Long?): String {
        if (millis == null || millis <= 0L) return ""
        return SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("pt-BR")).format(Date(millis))
    }

    fun exportHorsesCsv(
        context: Context,
        orgName: String,
        horses: List<Horse>,
        travelStatusProvider: (String) -> TravelReadinessStatus
    ) {
        val sb = StringBuilder()
        sb.appendLine("Nome;Registro;Microchip;Raca;Pelagem;Sexo;Nascimento;Categoria;Localizacao;Status;GTA;Proprietario")
        horses.sortedBy { it.name }.forEach { h ->
            val travel = travelStatusProvider(h.id)
            sb.appendLine(
                listOf(
                    h.name,
                    h.registrationNumber,
                    h.microchip,
                    h.breed,
                    h.coat,
                    HorseSex.fromRaw(h.sex).label,
                    h.birthDate,
                    HorseCategory.fromRaw(h.category).label,
                    h.location,
                    HorseStatus.fromRaw(h.status).label,
                    travel.summaryBadge,
                    h.clientName.orEmpty()
                ).joinToString(";") { escapeCsv(it) }
            )
        }
        shareCsvFile(
            context = context,
            fileName = "equigestao_plantel.csv",
            subject = "Plantel - $orgName",
            csvContent = sb.toString()
        )
    }

    fun exportInventoryCsv(
        context: Context,
        orgName: String,
        feedItems: List<FeedItem>
    ) {
        val sb = StringBuilder()
        sb.appendLine("Insumo;Categoria;Subtipo;Saldo;Unidade;EstoqueMinimo;PrecoMedio;Lote;Validade;Fornecedor;NotaFiscal")
        feedItems.sortedBy { it.name }.forEach { item ->
            sb.appendLine(
                listOf(
                    item.name,
                    FeedCategory.fromRaw(item.category).label,
                    item.subType,
                    "%.2f".format(Locale.US, item.stockQty),
                    item.unit,
                    "%.2f".format(Locale.US, item.minStockQty),
                    "%.2f".format(Locale.US, item.avgUnitPrice),
                    item.batchNumber,
                    fmtDate(item.expiryDateMillis),
                    item.lastSupplier,
                    item.lastInvoice
                ).joinToString(";") { escapeCsv(it) }
            )
        }
        shareCsvFile(
            context = context,
            fileName = "equigestao_estoque_lotes.csv",
            subject = "Estoque e Lotes - $orgName",
            csvContent = sb.toString()
        )
    }

    fun exportFinanceCsv(
        context: Context,
        orgName: String,
        entries: List<FinancialEntry>
    ) {
        val sb = StringBuilder()
        sb.appendLine("Data;Tipo;Categoria;Descricao;ValorTotal;Status;Rateio;Cavalos;Cliente;Estornado;MotivoEstorno;Observacoes")
        entries.sortedByDescending { it.dateMillis }.forEach { e ->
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
        shareCsvFile(
            context = context,
            fileName = "equigestao_financeiro.csv",
            subject = "Financeiro - $orgName",
            csvContent = sb.toString()
        )
    }

    private fun shareCsvFile(
        context: Context,
        fileName: String,
        subject: String,
        csvContent: String
    ) {
        runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(exportDir, fileName)
            // Write UTF-8 with BOM so Microsoft Excel opens Portuguese accents cleanly
            file.writeBytes(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + csvContent.toByteArray(Charsets.UTF_8))
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, subject))
        }.onFailure {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, csvContent)
            }
            context.startActivity(Intent.createChooser(fallback, subject))
        }
    }
}
