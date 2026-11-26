package com.example.model

import androidx.compose.ui.graphics.Color

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class AlertSeverity {
    CRITICAL,
    WARNING,
    INFO
}

enum class AlertKind {
    GTA_AIE_MORMO,
    VACINA_VERMIFUGO,
    FERRAGEAMENTO,
    ESTOQUE_CRITICO,
    VALIDADE_INSUMO,
    MANUTENCAO_ESTRUTURA,
    OCORRENCIA_BAIA
}

data class DashboardAlert(
    val id: String,
    val kind: AlertKind,
    val severity: AlertSeverity,
    val title: String,
    val subtitle: String,
    val badgeText: String
)

data class ExpenseSlice(
    val category: FinancialCategory,
    val amount: Double,
    val percentage: Float,
    val color: Color
)

data class MonthlyCostBar(
    val monthKey: String,
    val label: String,
    val totalExpense: Double,
    val costPerHorse: Double
)

data class HorseCostBreakdown(
    val horseId: String,
    val totalCost: Double,
    val totalRevenue: Double,
    val netBalance: Double,
    val feedCost: Double,
    val vetCost: Double,
    val farrierCost: Double,
    val trainingAndCompetitionCost: Double,
    val otherCost: Double,
    val boardingAndFeeRevenue: Double,
    val prizeAndBreedingRevenue: Double,
    val otherRevenue: Double,
    val entries: List<FinancialEntry>,
    val allEntries: List<FinancialEntry>
)

enum class TravelState(val label: String) {
    PRONTO("Pronto para Viajar"),
    ATENCAO("Renovação Próxima"),
    BLOQUEADO("Trânsito Bloqueado")
}

data class TravelCheckItem(
    val label: String,
    val isOk: Boolean,
    val isWarning: Boolean,
    val detail: String,
    val daysRemaining: Int?
)

data class TravelReadinessStatus(
    val state: TravelState,
    val summaryBadge: String,
    val minDaysRemaining: Int?,
    val checks: List<TravelCheckItem>
)

enum class ConsumptionDeviationKind(val label: String) {
    NORMAL("Consumo Normal"),
    EXCESSO("Acima do Previsto"),
    SUBDOSAGEM("Abaixo do Previsto")
}

data class FeedConsumptionInsight(
    val feedItemId: String,
    val feedItemName: String,
    val unit: String,
    val expectedWeeklyQty: Double,
    val actualWeeklyQty: Double,
    val deviationPercent: Int,
    val deviationKind: ConsumptionDeviationKind,
    val autonomyDays: Int?
)

data class PendingSyncItem(
    val id: String,
    val categoryLabel: String,
    val description: String
)

data class ClientInvoiceSummary(
    val client: BoardingClient,
    val horses: List<Horse>,
    val baseFees: Double,
    val extraExpenses: Double,
    val totalDue: Double
)

data class HealthScheduleTask(
    val record: HealthRecord,
    val scheduledMillis: Long,
    val dayKey: String,
    val isCompleted: Boolean,
    val isOverdue: Boolean
)

