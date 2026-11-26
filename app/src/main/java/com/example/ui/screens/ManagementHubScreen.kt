package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.FeedStockNotificationHelper
import com.example.model.*
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.formatBrl
import com.example.ui.components.formatDateBr
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.*

@Composable
fun ManagementHubScreen(
    initialTab: Int,
    role: AppRole,
    userName: String,
    horses: List<Horse>,
    healthRecords: List<HealthRecord>,
    feedItems: List<FeedItem>,
    diets: List<DietPlan>,
    feedLogs: List<FeedLog>,
    reproductionRecords: List<ReproductionRecord>,
    trainingRecords: List<TrainingRecord>,
    maintenanceTasks: List<MaintenanceTask>,
    consumptionInsights: List<FeedConsumptionInsight>,
    onAddHealthRecord: (HealthRecord, Boolean) -> Unit,
    onAddFeedItem: (FeedItem) -> Unit,
    onRecordFeedPurchase: (FeedItem, Double, Double, String, String, String, Long?, Boolean) -> Unit,
    onUpdateFeedThreshold: (FeedItem, Double) -> Unit,
    onAddDietPlan: (DietPlan) -> Unit,
    onConfirmFeeding: (DietPlan, FeedingPeriod, String) -> Unit,
    onReverseFeedLog: (FeedLog, String) -> Unit,
    onAddReproductionRecord: (ReproductionRecord) -> Unit,
    onAddTrainingRecord: (TrainingRecord, Boolean) -> Unit,
    onAddMaintenanceTask: (MaintenanceTask) -> Unit,
    onUpdateMaintenanceStatus: (MaintenanceTask, MaintenanceStatus) -> Unit,
    onOpenAiAssistant: () -> Unit,
    onExportInventoryCsv: () -> Unit
) {
    val strings = LocalAppStrings.current
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 4)) }
    val tabs = listOf(
        strings.tabStockFeed,
        strings.tabHealthGta,
        strings.tabReproduction,
        strings.tabTraining,
        strings.tabStructure
    )

    var showHealthDialog by remember { mutableStateOf(false) }
    var showFeedItemDialog by remember { mutableStateOf(false) }
    var purchaseTargetItem by remember { mutableStateOf<FeedItem?>(null) }
    var thresholdTargetItem by remember { mutableStateOf<FeedItem?>(null) }
    var showDietDialog by remember { mutableStateOf(false) }
    var showReproDialog by remember { mutableStateOf(false) }
    var showTrainingDialog by remember { mutableStateOf(false) }
    var showMaintenanceDialog by remember { mutableStateOf(false) }
    var reversalTargetFeedLog by remember { mutableStateOf<FeedLog?>(null) }

    val showPrices = role == AppRole.ADMIN

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            val fabLabel = when (selectedTab) {
                0 -> strings.newFeedItemBtn
                1 -> strings.newHealthBtn
                2 -> strings.newReproBtn
                3 -> strings.newTrainingBtn
                else -> strings.newMaintenanceBtn
            }
            ExtendedFloatingActionButton(
                onClick = {
                    when (selectedTab) {
                        0 -> showFeedItemDialog = true
                        1 -> showHealthDialog = true
                        2 -> showReproDialog = true
                        3 -> showTrainingDialog = true
                        else -> showMaintenanceDialog = true
                    }
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("management_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = fabLabel)
                Spacer(modifier = Modifier.width(8.dp))
                Text(fabLabel, fontWeight = FontWeight.Bold)
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(title) },
                        modifier = Modifier.testTag("management_tab_$idx")
                    )
                }
            }

            when (selectedTab) {
                0 -> FeedAndDietTabContent(
                    feedItems = feedItems,
                    diets = diets,
                    feedLogs = feedLogs,
                    consumptionInsights = consumptionInsights,
                    showPrices = showPrices,
                    onPurchaseClick = { purchaseTargetItem = it },
                    onEditThresholdClick = { thresholdTargetItem = it },
                    onAddDietClick = { showDietDialog = true },
                    onConfirmFeeding = { diet, period -> onConfirmFeeding(diet, period, userName) },
                    onReverseFeedLogClick = { reversalTargetFeedLog = it },
                    onOpenAiAssistant = onOpenAiAssistant,
                    onExportCsv = onExportInventoryCsv
                )
                1 -> HealthTabContent(
                    records = healthRecords,
                    showPrices = showPrices,
                    onAddClick = { showHealthDialog = true }
                )
                2 -> ReproductionTabContent(
                    records = reproductionRecords,
                    onAddClick = { showReproDialog = true }
                )
                3 -> TrainingTabContent(
                    records = trainingRecords,
                    showPrices = showPrices,
                    onAddClick = { showTrainingDialog = true }
                )
                4 -> MaintenanceTabContent(
                    tasks = maintenanceTasks,
                    onAddClick = { showMaintenanceDialog = true },
                    onUpdateStatus = onUpdateMaintenanceStatus
                )
            }
        }
    }

    if (showHealthDialog && horses.isNotEmpty()) {
        AddHealthRecordDialog(
            horses = horses,
            showPrices = showPrices,
            onDismiss = { showHealthDialog = false },
            onSave = { rec, alsoExpense ->
                onAddHealthRecord(rec, alsoExpense)
                showHealthDialog = false
            }
        )
    }

    if (showFeedItemDialog) {
        AddFeedItemDialog(
            onDismiss = { showFeedItemDialog = false },
            onSave = { item ->
                onAddFeedItem(item)
                showFeedItemDialog = false
            }
        )
    }

    val pItem = purchaseTargetItem
    if (pItem != null) {
        FeedPurchaseDialog(
            item = pItem,
            showPrices = showPrices,
            onDismiss = { purchaseTargetItem = null },
            onSave = { qty, price, supplier, invoice, batch, expiry, createExpense ->
                onRecordFeedPurchase(pItem, qty, price, supplier, invoice, batch, expiry, createExpense)
                purchaseTargetItem = null
            }
        )
    }

    val thItem = thresholdTargetItem
    if (thItem != null) {
        EditFeedThresholdDialog(
            item = thItem,
            onDismiss = { thresholdTargetItem = null },
            onSave = { newMin ->
                onUpdateFeedThreshold(thItem, newMin)
                thresholdTargetItem = null
            }
        )
    }

    if (showDietDialog && horses.isNotEmpty() && feedItems.isNotEmpty()) {
        AddDietPlanDialog(
            horses = horses,
            feedItems = feedItems,
            onDismiss = { showDietDialog = false },
            onSave = { diet ->
                onAddDietPlan(diet)
                showDietDialog = false
            }
        )
    }

    if (showReproDialog && horses.isNotEmpty()) {
        AddReproductionDialog(
            horses = horses,
            onDismiss = { showReproDialog = false },
            onSave = { rec ->
                onAddReproductionRecord(rec)
                showReproDialog = false
            }
        )
    }

    if (showTrainingDialog && horses.isNotEmpty()) {
        AddTrainingDialog(
            horses = horses,
            showPrices = showPrices,
            onDismiss = { showTrainingDialog = false },
            onSave = { rec, alsoExpense ->
                onAddTrainingRecord(rec, alsoExpense)
                showTrainingDialog = false
            }
        )
    }

    if (showMaintenanceDialog) {
        AddMaintenanceTaskDialog(
            reportedBy = userName,
            onDismiss = { showMaintenanceDialog = false },
            onSave = { task ->
                onAddMaintenanceTask(task)
                showMaintenanceDialog = false
            }
        )
    }

    val revLog = reversalTargetFeedLog
    if (revLog != null) {
        ReversalReasonDialog(
            title = strings.reverseFeedTitle,
            itemSummary = "${revLog.horseName} • ${revLog.quantity} ${revLog.unit} ${revLog.feedItemName}",
            onDismiss = { reversalTargetFeedLog = null },
            onConfirm = { reason ->
                onReverseFeedLog(revLog, reason)
                reversalTargetFeedLog = null
            }
        )
    }
}

@Composable
private fun HealthTabContent(
    records: List<HealthRecord>,
    showPrices: Boolean,
    onAddClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    var filterType by remember { mutableStateOf<HealthRecordType?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    val filtered = remember(records, filterType, searchQuery) {
        records.filter { rec ->
            val matchType = filterType == null || rec.recordType == filterType!!.name
            val q = searchQuery.trim()
            val matchQuery = q.isBlank() ||
                rec.horseName.contains(q, ignoreCase = true) ||
                rec.title.contains(q, ignoreCase = true) ||
                rec.productOrDetail.contains(q, ignoreCase = true) ||
                rec.batch.contains(q, ignoreCase = true) ||
                rec.invoiceRef.contains(q, ignoreCase = true)
            matchType && matchQuery
        }.sortedByDescending { it.appliedDateMillis }
    }
    val now = System.currentTimeMillis()
    val dayMs = 86_400_000L

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(strings.batchSearchHint) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("health_batch_search_input")
            )
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(selected = filterType == null, onClick = { filterType = null }, label = { Text(strings.allFilter) })
                HealthRecordType.entries.forEach { t ->
                    FilterChip(
                        selected = filterType == t,
                        onClick = { filterType = if (filterType == t) null else t },
                        label = { Text(t.label) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.HealthAndSafety,
                    title = "Prontuário Sanitário",
                    description = "Controle vacinas, vermífugos, exames AIE/Mormo (60 dias), lotes e notas fiscais.",
                    actionLabel = "Adicionar Registro",
                    onAction = onAddClick
                )
            }
        } else {
            items(filtered, key = { it.id }) { rec ->
                val type = HealthRecordType.fromRaw(rec.recordType)
                val due = rec.nextDueDateMillis
                val daysLeft = if (due != null) ((due - now) / dayMs).toInt() else null
                val badgeColor = when {
                    daysLeft == null -> MaterialTheme.colorScheme.primary
                    daysLeft <= 0 -> CrimsonAlert
                    daysLeft <= 15 -> AmberGold
                    else -> SuccessEmerald
                }
                val badgeTextColor = if (daysLeft == null) MaterialTheme.colorScheme.onPrimary else Color.White
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${rec.horseName} • ${type.label}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (daysLeft != null) {
                                Surface(color = badgeColor, shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        text = when {
                                            daysLeft < 0 -> "VENCIDO ${-daysLeft}d"
                                            daysLeft == 0 -> "VENCE HOJE"
                                            else -> "Vence em ${daysLeft}d"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = badgeTextColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                        Text(rec.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            buildString {
                                append("Aplicado: ${formatDateBr(rec.appliedDateMillis)}")
                                if (due != null) append(" • Vence: ${formatDateBr(due)}")
                                if (rec.productOrDetail.isNotBlank()) append(" • ${rec.productOrDetail}")
                                if (rec.dose.isNotBlank()) append(" (${rec.dose})")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (rec.batch.isNotBlank() || rec.invoiceRef.isNotBlank() || rec.supplier.isNotBlank()) {
                            Text(
                                buildString {
                                    if (rec.batch.isNotBlank()) append("${strings.lotLabel}: ${rec.batch}")
                                    if (rec.batchExpiryMillis != null) {
                                        if (isNotEmpty()) append(" • ")
                                        append("${strings.expiryLabel}: ${formatDateBr(rec.batchExpiryMillis)}")
                                    }
                                    if (rec.invoiceRef.isNotBlank()) {
                                        if (isNotEmpty()) append(" • ")
                                        append("${strings.invoiceLabel}: ${rec.invoiceRef}")
                                    }
                                    if (rec.supplier.isNotBlank()) {
                                        if (isNotEmpty()) append(" • ")
                                        append(rec.supplier)
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Resp.: ${rec.professional.ifBlank { "Equipe" }}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (showPrices && rec.cost > 0) {
                                Text(
                                    text = formatBrl(rec.cost),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}

@Composable
private fun FeedAndDietTabContent(
    feedItems: List<FeedItem>,
    diets: List<DietPlan>,
    feedLogs: List<FeedLog>,
    consumptionInsights: List<FeedConsumptionInsight>,
    showPrices: Boolean,
    onPurchaseClick: (FeedItem) -> Unit,
    onEditThresholdClick: (FeedItem) -> Unit,
    onAddDietClick: () -> Unit,
    onConfirmFeeding: (DietPlan, FeedingPeriod) -> Unit,
    onReverseFeedLogClick: (FeedLog) -> Unit,
    onOpenAiAssistant: () -> Unit,
    onExportCsv: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val now = System.currentTimeMillis()
    val dayMs = 86_400_000L

    var hasPushPermission by remember {
        mutableStateOf(FeedStockNotificationHelper.hasNotificationPermission(context))
    }
    val pushPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPushPermission = granted || FeedStockNotificationHelper.hasNotificationPermission(context)
        if (hasPushPermission) {
            val lowNow = FeedStockNotificationHelper.findLowStockFeedItems(feedItems)
            FeedStockNotificationHelper.notifyNewlyLowStockItems(
                context = context,
                allFeedItems = feedItems,
                forceNotifyItemIds = lowNow.map { it.id }.toSet()
            )
        }
    }
    val lowStockItems = remember(feedItems) {
        FeedStockNotificationHelper.findLowStockFeedItems(feedItems)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Low Stock Push Notification Status & Alert Banner
        item {
            val alertAccent = if (lowStockItems.isNotEmpty()) CrimsonAlert else SuccessEmerald
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = alertAccent.copy(alpha = 0.09f),
                border = BorderStroke(1.dp, alertAccent.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("low_stock_alert_banner")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (lowStockItems.isNotEmpty()) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsNone,
                                contentDescription = null,
                                tint = alertAccent
                            )
                            Column {
                                Text(
                                    text = if (lowStockItems.isNotEmpty()) {
                                        "Alerta de Estoque Baixo (${lowStockItems.size})"
                                    } else {
                                        "Monitoramento Push de Estoque"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = alertAccent
                                )
                                Text(
                                    text = if (lowStockItems.isNotEmpty()) {
                                        "Marcas abaixo do limite mínimo definido"
                                    } else {
                                        "Notifica automaticamente quando uma ração atingir o mínimo"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (!hasPushPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            FilledTonalButton(
                                onClick = {
                                    pushPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("enable_push_notifications_btn")
                            ) {
                                Text("Ativar Push", style = MaterialTheme.typography.labelMedium)
                            }
                        } else if (lowStockItems.isNotEmpty()) {
                            FilledTonalButton(
                                onClick = {
                                    FeedStockNotificationHelper.notifyNewlyLowStockItems(
                                        context = context,
                                        allFeedItems = feedItems,
                                        forceNotifyItemIds = lowStockItems.map { it.id }.toSet()
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("send_low_stock_push_now_btn")
                            ) {
                                Text("Notificar", style = MaterialTheme.typography.labelMedium)
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = SuccessEmerald.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "Push Ativo",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SuccessEmerald,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    lowStockItems.forEach { lowItem ->
                        val deficit = (lowItem.minStockQty - lowItem.stockQty).coerceAtLeast(0.0)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = lowItem.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Atual: ${"%.1f".format(lowItem.stockQty)} ${lowItem.unit} • Limite: ${"%.0f".format(lowItem.minStockQty)} ${lowItem.unit} (-${"%.1f".format(deficit)})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CrimsonAlert
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(
                                        onClick = { onEditThresholdClick(lowItem) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text("Limite")
                                    }
                                    FilledTonalButton(
                                        onClick = { onPurchaseClick(lowItem) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text("+ Repor")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (consumptionInsights.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Analytics, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column {
                                    Text("Controle de Consumo (7 dias)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        "Previsto pelas dietas vs. saída real registrada",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        consumptionInsights.forEach { insight ->
                            val badgeFg = when (insight.deviationKind) {
                                ConsumptionDeviationKind.EXCESSO -> CrimsonAlert
                                ConsumptionDeviationKind.SUBDOSAGEM -> AmberGold
                                ConsumptionDeviationKind.NORMAL -> SuccessEmerald
                            }
                            val badgeBg = badgeFg.copy(alpha = 0.16f)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(insight.feedItemName, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                        Surface(color = badgeBg, shape = RoundedCornerShape(8.dp)) {
                                            Text(
                                                text = if (insight.deviationKind == ConsumptionDeviationKind.NORMAL) "Normal" else "${if (insight.deviationPercent >= 0) "+" else ""}${insight.deviationPercent}%",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = badgeFg,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        "Previsto: ${"%.1f".format(insight.expectedWeeklyQty)} ${insight.unit} • Real: ${"%.1f".format(insight.actualWeeklyQty)} ${insight.unit}" +
                                            (insight.autonomyDays?.let { " • Autonomia: ${it}d" } ?: ""),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (insight.deviationKind == ConsumptionDeviationKind.EXCESSO) {
                                        Text(
                                            "Atenção: saída acima do previsto — conferir dosagem ou estoque.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CrimsonAlert
                                        )
                                    } else if (insight.autonomyDays != null && insight.autonomyDays <= 5) {
                                        Text(
                                            "Estoque cobre apenas ${insight.autonomyDays} dia(s) com as dietas atuais.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AmberGold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Estoque de Insumos & Lotes",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalButton(
                        onClick = onOpenAiAssistant,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("management_ai_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("IA Nota/Voz", style = MaterialTheme.typography.labelMedium)
                    }
                    TextButton(
                        onClick = onExportCsv,
                        modifier = Modifier.testTag("export_stock_csv_button")
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = strings.exportReportBtn, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.exportReportBtn)
                    }
                }
            }
        }

        items(feedItems, key = { it.id }) { item ->
            val lowStock = item.minStockQty > 0.0 && item.stockQty < item.minStockQty
            val expDays = item.expiryDateMillis?.let { ((it - now) / dayMs).toInt() }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = if (lowStock) BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.45f)) else null,
                tonalElevation = 1.dp,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(item.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f, fill = false))
                            if (lowStock) {
                                Surface(color = CrimsonAlert.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        "ESTOQUE BAIXO",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CrimsonAlert,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (expDays != null && expDays <= 30) {
                                val expFg = if (expDays <= 0) CrimsonAlert else AmberGold
                                Surface(color = expFg.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        text = if (expDays <= 0) strings.expiredBadge(-expDays) else strings.expiresInDays(expDays),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = expFg,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            buildString {
                                append(FeedCategory.fromRaw(item.category).label)
                                if (item.subType.isNotBlank()) append(" (${item.subType})")
                                append(" • Saldo: ${"%.1f".format(item.stockQty)} ${item.unit}")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (item.minStockQty > 0.0) {
                                "Limite alerta push: ${"%.0f".format(item.minStockQty)} ${item.unit}"
                            } else {
                                "Alerta push desativado (toque em Limite)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (lowStock) CrimsonAlert else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (item.batchNumber.isNotBlank() || item.expiryDateMillis != null) {
                            Text(
                                buildString {
                                    if (item.batchNumber.isNotBlank()) append("${strings.lotLabel}: ${item.batchNumber}")
                                    if (item.expiryDateMillis != null) {
                                        if (isNotEmpty()) append(" • ")
                                        append("${strings.expiryLabel}: ${formatDateBr(item.expiryDateMillis)}")
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = SaddleLeatherLight
                            )
                        }
                        if (showPrices) {
                            Text(
                                "Preço Médio: ${formatBrl(item.avgUnitPrice)} / ${item.unit} • NF: ${item.lastInvoice.ifBlank { "—" }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        FilledTonalButton(
                            onClick = { onPurchaseClick(item) },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("+ Entrada")
                        }
                        OutlinedButton(
                            onClick = { onEditThresholdClick(item) },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("edit_feed_threshold_${item.id}")
                        ) {
                            Icon(
                                Icons.Rounded.NotificationsActive,
                                contentDescription = "Definir limite mínimo de estoque",
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Limite", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Dieta Individual & Baixa Automática", style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = onAddDietClick) {
                    Text("+ Nova Dieta")
                }
            }
        }

        items(diets.filter { it.active }, key = { it.id }) { diet ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(diet.horseName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${diet.feedItemName} • Total/dia: ${"%.1f".format(diet.totalDailyQty)} ${diet.unit}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (diet.morningQty > 0) {
                            OutlinedButton(
                                onClick = { onConfirmFeeding(diet, FeedingPeriod.MANHA) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                            ) {
                                Text("Manhã ${diet.morningQty}${diet.unit}", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        if (diet.afternoonQty > 0) {
                            OutlinedButton(
                                onClick = { onConfirmFeeding(diet, FeedingPeriod.TARDE) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                            ) {
                                Text("Tarde ${diet.afternoonQty}${diet.unit}", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        if (diet.nightQty > 0) {
                            OutlinedButton(
                                onClick = { onConfirmFeeding(diet, FeedingPeriod.NOITE) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                            ) {
                                Text("Noite ${diet.nightQty}${diet.unit}", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }

        if (feedLogs.isNotEmpty()) {
            item {
                Text(strings.recentFeedLogsTitle, style = MaterialTheme.typography.titleMedium)
            }
            items(feedLogs.sortedByDescending { it.createdAt?.seconds ?: 0L }.take(8), key = { it.id }) { log ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (log.reversed) 0.45f else 0.75f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "${log.horseName} • ${FeedingPeriod.fromRaw(log.period).label}: ${log.quantity}${log.unit} ${log.feedItemName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (log.reversed) {
                                    Surface(color = CrimsonAlert.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            strings.reversedBadge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CrimsonAlert,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                "${log.logDateStr} • Confirmado por ${log.confirmedBy}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (log.reversed && log.reversalReason.isNotBlank()) {
                                Text(
                                    "Motivo: ${log.reversalReason} (${log.reversedBy})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CrimsonAlert
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            if (showPrices && !log.reversed) {
                                Text(
                                    formatBrl(log.calculatedCost),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (!log.reversed) {
                                TextButton(
                                    onClick = { onReverseFeedLogClick(log) },
                                    modifier = Modifier.testTag("reverse_feed_log_${log.id}")
                                ) {
                                    Text(strings.reverseAction, color = CrimsonAlert)
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}

@Composable
private fun ReproductionTabContent(
    records: List<ReproductionRecord>,
    onAddClick: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (records.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Favorite,
                    title = "Reprodução & Genética",
                    description = "Controle estações de monta, cios, inseminação, TE, ultrassom e previsão de parto.",
                    actionLabel = "Registrar Evento",
                    onAction = onAddClick
                )
            }
        } else {
            items(records.sortedByDescending { it.eventDateMillis }, key = { it.id }) { rec ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            ReproductionEventType.fromRaw(rec.eventType).label.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = SaddleLeather
                        )
                        Text("${rec.mareName} x ${rec.stallionName.ifBlank { "A definir" }}", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Data: ${formatDateBr(rec.eventDateMillis)} • Resultado: ${rec.result.ifBlank { "Em acompanhamento" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (rec.expectedFoalingMillis != null) {
                            Text(
                                "Previsão de Parto: ${formatDateBr(rec.expectedFoalingMillis)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}

@Composable
private fun TrainingTabContent(
    records: List<TrainingRecord>,
    showPrices: Boolean,
    onAddClick: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (records.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.EmojiEvents,
                    title = "Treinos & Competições",
                    description = "Acompanhe treinos de pista, redondel, esteira e resultados em provas com premiações.",
                    actionLabel = "Registrar Treino / Prova",
                    onAction = onAddClick
                )
            }
        } else {
            items(records.sortedByDescending { it.dateMillis }, key = { it.id }) { tr ->
                val isComp = tr.recordKind == TrainingKind.COMPETICAO.name
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                if (isComp) "COMPETIÇÃO" else "TREINO",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isComp) AmberGold else MaterialTheme.colorScheme.primary
                            )
                            Text(formatDateBr(tr.dateMillis), style = MaterialTheme.typography.labelSmall)
                        }
                        Text(
                            if (isComp) "${tr.horseName} • ${tr.eventName}" else "${tr.horseName} • ${tr.modality} (${tr.durationMinutes} min)",
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (isComp && tr.placement.isNotBlank()) {
                            Text("Colocação: ${tr.placement}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                        }
                        Text(
                            "Intensidade: ${tr.intensity} • Treinador: ${tr.trainerName.ifBlank { "Equipe" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (showPrices && (tr.prizeAmount > 0 || tr.entryCost > 0)) {
                            Text(
                                "Prêmio: ${formatBrl(tr.prizeAmount)} • Inscrição/Frete: ${formatBrl(tr.entryCost)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SaddleLeatherLight
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}

@Composable
private fun MaintenanceTabContent(
    tasks: List<MaintenanceTask>,
    onAddClick: () -> Unit,
    onUpdateStatus: (MaintenanceTask, MaintenanceStatus) -> Unit
) {
    val strings = LocalAppStrings.current
    var statusFilter by remember { mutableStateOf<MaintenanceStatus?>(null) }
    val filtered = remember(tasks, statusFilter) {
        tasks
            .filter { statusFilter == null || it.status == statusFilter!!.name }
            .sortedWith(
                compareBy<MaintenanceTask> {
                    when (MaintenanceStatus.fromRaw(it.status)) {
                        MaintenanceStatus.ABERTO -> 0
                        MaintenanceStatus.EM_ANDAMENTO -> 1
                        MaintenanceStatus.RESOLVIDO -> 2
                    }
                }.thenByDescending {
                    MaintenancePriority.fromRaw(it.priority).ordinal
                }
            )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(strings.maintenanceTitle, style = MaterialTheme.typography.titleLarge)
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = statusFilter == null,
                    onClick = { statusFilter = null },
                    label = { Text("${strings.allFilter} (${tasks.size})") }
                )
                MaintenanceStatus.entries.forEach { st ->
                    FilterChip(
                        selected = statusFilter == st,
                        onClick = { statusFilter = if (statusFilter == st) null else st },
                        label = { Text(strings.maintenanceStatusLabel(st)) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Handyman,
                    title = strings.maintenanceEmptyTitle,
                    description = strings.maintenanceEmptyDesc,
                    actionLabel = strings.newMaintenanceBtn,
                    onAction = onAddClick
                )
            }
        } else {
            items(filtered, key = { it.id }) { task ->
                val area = MaintenanceArea.fromRaw(task.area)
                val priority = MaintenancePriority.fromRaw(task.priority)
                val status = MaintenanceStatus.fromRaw(task.status)
                val prioFg = when (priority) {
                    MaintenancePriority.URGENTE -> CrimsonAlert
                    MaintenancePriority.ALTA -> AmberGold
                    else -> MaterialTheme.colorScheme.primary
                }
                val prioBg = prioFg.copy(alpha = 0.16f)
                val statusColor = when (status) {
                    MaintenanceStatus.ABERTO -> AmberGold
                    MaintenanceStatus.EM_ANDAMENTO -> MaterialTheme.colorScheme.primary
                    MaintenanceStatus.RESOLVIDO -> SuccessEmerald
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Surface(color = prioBg, shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        text = strings.maintenancePriorityLabel(priority).uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = prioFg,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = strings.maintenanceAreaLabel(area),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SaddleLeatherLight
                                )
                            }
                            Surface(color = statusColor.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    text = strings.maintenanceStatusLabel(status),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusColor,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(task.title, style = MaterialTheme.typography.titleMedium)
                        if (task.description.isNotBlank()) {
                            Text(
                                text = task.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = buildString {
                                    append("Relato: ${task.reportedBy}")
                                    if (task.assignedTo.isNotBlank()) append(" • Resp.: ${task.assignedTo}")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (status == MaintenanceStatus.ABERTO) {
                                    OutlinedButton(
                                        onClick = { onUpdateStatus(task, MaintenanceStatus.EM_ANDAMENTO) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(strings.startWorkBtn, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                if (status != MaintenanceStatus.RESOLVIDO) {
                                    Button(
                                        onClick = { onUpdateStatus(task, MaintenanceStatus.RESOLVIDO) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(strings.markResolvedBtn, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}
