package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.model.FeedItem
import com.example.model.FinancialEntry
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.SuccessEmerald

@Composable
fun ExportReportDialog(
    orgName: String,
    initialKind: ExportReportKind,
    allowFinanceReport: Boolean,
    financialEntries: List<FinancialEntry>,
    feedItems: List<FeedItem>,
    onDismiss: () -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedKind by remember(initialKind, allowFinanceReport) {
        mutableStateOf(if (!allowFinanceReport) ExportReportKind.INVENTORY else initialKind)
    }
    var selectedFormat by remember { mutableStateOf(ExportFormat.PDF) }
    var selectedPeriod by remember { mutableStateOf(ReportPeriodFilter.CURRENT_MONTH) }
    var includeReversed by remember { mutableStateOf(false) }

    val financeSummary = remember(financialEntries, selectedPeriod, includeReversed) {
        ReportExportHelper.buildFinanceAccountingSummary(
            entries = financialEntries,
            period = selectedPeriod,
            includeReversed = includeReversed
        )
    }
    val inventorySummary = remember(feedItems) {
        ReportExportHelper.buildInventoryAccountingSummary(feedItems)
    }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            val bytes = ReportExportHelper.buildExportBytes(
                orgName = orgName,
                kind = selectedKind,
                format = ExportFormat.CSV,
                entries = financialEntries,
                feedItems = feedItems,
                period = selectedPeriod,
                includeReversed = includeReversed
            )
            val saved = ReportExportHelper.writeBytesToUri(context, uri, bytes)
            onFeedback(if (saved) "Relatório CSV salvo com sucesso!" else "Falha ao salvar arquivo CSV.")
            if (saved) onDismiss()
        }
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            val bytes = ReportExportHelper.buildExportBytes(
                orgName = orgName,
                kind = selectedKind,
                format = ExportFormat.PDF,
                entries = financialEntries,
                feedItems = feedItems,
                period = selectedPeriod,
                includeReversed = includeReversed
            )
            val saved = ReportExportHelper.writeBytesToUri(context, uri, bytes)
            onFeedback(if (saved) "Relatório PDF contábil salvo com sucesso!" else "Falha ao salvar arquivo PDF.")
            if (saved) onDismiss()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = if (selectedFormat == ExportFormat.PDF) Icons.Rounded.PictureAsPdf else Icons.Rounded.TableChart,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text("Exportar Relatório Contábil", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (allowFinanceReport) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Tipo de Relatório", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ExportReportKind.entries.forEach { kind ->
                                FilterChip(
                                    selected = selectedKind == kind,
                                    onClick = { selectedKind = kind },
                                    label = { Text(kind.labelPt) },
                                    modifier = Modifier.testTag("export_kind_${kind.name.lowercase()}")
                                )
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Formato de Exportação", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExportFormat.entries.forEach { format ->
                            FilterChip(
                                selected = selectedFormat == format,
                                onClick = { selectedFormat = format },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (format == ExportFormat.PDF) Icons.Rounded.PictureAsPdf else Icons.Rounded.Description,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(format.label) },
                                modifier = Modifier.testTag("export_format_${format.name.lowercase()}")
                            )
                        }
                    }
                }

                if (selectedKind == ExportReportKind.FINANCE) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Período Contábil", style = MaterialTheme.typography.titleSmall)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ReportPeriodFilter.entries.forEach { period ->
                                FilterChip(
                                    selected = selectedPeriod == period,
                                    onClick = { selectedPeriod = period },
                                    label = { Text(period.labelPt) },
                                    modifier = Modifier.testTag("export_period_${period.name.lowercase()}")
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = includeReversed,
                                onCheckedChange = { includeReversed = it }
                            )
                            Text(
                                text = "Incluir lançamentos estornados no extrato",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                // Live Accounting Summary Preview
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Prévia Contábil (${selectedFormat.label})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        if (selectedKind == ExportReportKind.FINANCE) {
                            Text(
                                text = "${financeSummary.filteredEntries.size} lançamento(s) • ${selectedPeriod.labelPt}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Receitas: ${formatBrl(financeSummary.activeRevenue)} • Despesas: ${formatBrl(financeSummary.activeExpense)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "Saldo Líquido: ${formatBrl(financeSummary.netResult)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (financeSummary.netResult >= 0) SuccessEmerald else CrimsonAlert
                            )
                        } else {
                            Text(
                                text = "${inventorySummary.items.size} insumo(s) em estoque",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Valor Imobilizado: ${formatBrl(inventorySummary.totalValuation)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (inventorySummary.lowStockCount > 0) {
                                Text(
                                    text = "${inventorySummary.lowStockCount} marca(s) abaixo do estoque mínimo",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CrimsonAlert
                                )
                            }
                        }
                    }
                }

                // Primary Export Action Buttons
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val fileName = ReportExportHelper.defaultFileName(selectedKind, selectedFormat)
                            val bytes = ReportExportHelper.buildExportBytes(
                                orgName = orgName,
                                kind = selectedKind,
                                format = selectedFormat,
                                entries = financialEntries,
                                feedItems = feedItems,
                                period = selectedPeriod,
                                includeReversed = includeReversed
                            )
                            val shared = ReportExportHelper.shareBytesReport(
                                context = context,
                                fileName = fileName,
                                mimeType = selectedFormat.mimeType,
                                subject = "${selectedKind.labelPt} - $orgName",
                                bytes = bytes
                            )
                            if (!shared) {
                                onFeedback("Nenhum app disponível para compartilhar o relatório.")
                            } else {
                                onDismiss()
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("export_share_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Compartilhar ${selectedFormat.label} (Contabilidade / Drive)")
                    }

                    OutlinedButton(
                        onClick = {
                            val fileName = ReportExportHelper.defaultFileName(selectedKind, selectedFormat)
                            if (selectedFormat == ExportFormat.PDF) {
                                savePdfLauncher.launch(fileName)
                            } else {
                                saveCsvLauncher.launch(fileName)
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("export_save_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Salvar ${selectedFormat.label} no Dispositivo")
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Fechar") }
        }
    )
}
