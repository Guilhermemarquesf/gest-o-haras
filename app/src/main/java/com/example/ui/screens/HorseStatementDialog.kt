package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.*
import com.example.ui.components.formatBrl
import com.example.ui.components.formatDateBr
import com.example.ui.components.formatDateShortWithDay
import com.example.ui.theme.*

@Composable
fun HorseOwnerStatementDialog(
    orgName: String,
    horse: Horse,
    costBreakdown: HorseCostBreakdown,
    travelStatus: TravelReadinessStatus,
    healthRecords: List<HealthRecord>,
    diets: List<DietPlan>,
    feedLogs: List<FeedLog>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val horseDiets = remember(diets, horse.id) {
        diets.filter { it.horseId == horse.id && it.active }
    }
    val recentLogs = remember(feedLogs, horse.id) {
        feedLogs.filter { it.horseId == horse.id }
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
            .take(5)
    }
    val recentHealth = remember(healthRecords, horse.id) {
        healthRecords.filter { it.horseId == horse.id }
            .sortedByDescending { it.appliedDateMillis }
            .take(4)
    }

    val shareText = remember(orgName, horse, costBreakdown, travelStatus, horseDiets, recentHealth) {
        buildString {
            appendLine("*EXTRATO DO ANIMAL — $orgName*")
            appendLine("Animal: ${horse.name} (${horse.breed})")
            appendLine("Baia/Local: ${horse.location.ifBlank { "Não informada" }}")
            if (!horse.clientName.isNullOrBlank()) {
                appendLine("Proprietário: ${horse.clientName}")
            }
            appendLine("Status GTA/Viagem: ${travelStatus.state.label}")
            appendLine("Emitido em: ${formatDateShortWithDay(System.currentTimeMillis())}")
            appendLine()
            appendLine("*RESUMO FINANCEIRO ACUMULADO*")
            appendLine("• Total Gasto: ${formatBrl(costBreakdown.totalCost)}")
            appendLine("  - Ração/Supl.: ${formatBrl(costBreakdown.feedCost)}")
            appendLine("  - Veterinário/Exames: ${formatBrl(costBreakdown.vetCost)}")
            appendLine("  - Ferrageamento: ${formatBrl(costBreakdown.farrierCost)}")
            appendLine("  - Provas/Frete: ${formatBrl(costBreakdown.trainingAndCompetitionCost)}")
            appendLine("• Retorno/Receitas: ${formatBrl(costBreakdown.totalRevenue)}")
            appendLine("• Saldo Líquido: ${formatBrl(costBreakdown.netBalance)}")
            if (horseDiets.isNotEmpty()) {
                appendLine()
                appendLine("*DIETA DIÁRIA ATIVA*")
                horseDiets.forEach { d ->
                    appendLine("• ${d.feedItemName}: ${"%.1f".format(d.totalDailyQty)} ${d.unit}/dia")
                }
            }
            if (recentHealth.isNotEmpty()) {
                appendLine()
                appendLine("*ÚLTIMOS MANEJOS SANITÁRIOS*")
                recentHealth.forEach { hr ->
                    val dueTxt = hr.nextDueDateMillis?.let { " | Vence: ${formatDateBr(it)}" } ?: ""
                    appendLine("• ${hr.title} (${formatDateBr(hr.appliedDateMillis)}$dueTxt)")
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Extrato do Animal", style = MaterialTheme.typography.titleLarge)
                Text(
                    "${horse.name} • ${horse.clientName ?: orgName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ForestGreen,
                    contentColor = Color.White,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "PRESTAÇÃO DE CONTAS • ${horse.location.ifBlank { "Plantel" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Custos", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
                                Text(formatBrl(costBreakdown.totalCost), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Column {
                                Text("Retorno", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
                                Text(formatBrl(costBreakdown.totalRevenue), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Saldo", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
                                Text(
                                    formatBrl(costBreakdown.netBalance),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (costBreakdown.netBalance >= 0) SageContainer else AmberGoldBright
                                )
                            }
                        }
                    }
                }

                // Travel readiness summary
                val travelBg = when (travelStatus.state) {
                    TravelState.PRONTO -> SuccessContainer
                    TravelState.ATENCAO -> AmberContainer
                    TravelState.BLOQUEADO -> CrimsonContainer
                }
                val travelFg = when (travelStatus.state) {
                    TravelState.PRONTO -> SuccessEmerald
                    TravelState.ATENCAO -> AmberGold
                    TravelState.BLOQUEADO -> CrimsonAlert
                }
                Surface(color = travelBg, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = travelFg)
                        Text(
                            "GTA & Viagem: ${travelStatus.state.label}",
                            style = MaterialTheme.typography.labelLarge,
                            color = travelFg
                        )
                    }
                }

                Text("Resumo de Manejo & Dieta", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                if (horseDiets.isEmpty()) {
                    Text("Nenhuma dieta ativa vinculada.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    horseDiets.forEach { diet ->
                        Text(
                            "• ${diet.feedItemName}: ${"%.1f".format(diet.totalDailyQty)} ${diet.unit}/dia",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                if (recentLogs.isNotEmpty()) {
                    Text("Últimos Tratos Confirmados", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    recentLogs.forEach { log ->
                        Text(
                            "• ${log.logDateStr} (${FeedingPeriod.fromRaw(log.period).label}): ${log.quantity} ${log.unit} ${log.feedItemName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text("Custos & Lançamentos Recentes", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                if (costBreakdown.allEntries.isEmpty()) {
                    Text("Sem lançamentos financeiros vinculados ainda.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    costBreakdown.allEntries.take(8).forEach { entry ->
                        val isExpense = entry.entryType == FinancialEntryType.DESPESA.name
                        val share = if (isExpense) entry.amountForHorse(horse.id) else entry.revenueForHorse(horse.id)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "${formatDateBr(entry.dateMillis)} • ${entry.description}",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                (if (isExpense) "- " else "+ ") + formatBrl(share),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isExpense) CrimsonAlert else SuccessEmerald
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Extrato do Animal - ${horse.name}")
                        putExtra(Intent.EXTRA_TEXT, shareText)
                    }
                    context.startActivity(Intent.createChooser(sendIntent, "Compartilhar Extrato do Animal"))
                },
                colors = ButtonDefaults.buttonColors(containerColor = ForestGreen),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Compartilhar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Fechar") }
        }
    )
}
