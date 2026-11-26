package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.*
import com.example.ui.viewmodel.DashboardSummary

@Composable
fun DashboardScreen(
    org: Organization,
    role: AppRole,
    userName: String,
    summary: DashboardSummary,
    openIncidentsCount: Int,
    horses: List<Horse>,
    healthRecords: List<HealthRecord>,
    clients: List<BoardingClient>,
    diets: List<DietPlan>,
    onNavigateToHorses: () -> Unit,
    onNavigateToManagement: (Int) -> Unit,
    onNavigateToFinance: () -> Unit,
    onOpenAiAssistant: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onQuickAddFinancialEntry: (FinancialEntry) -> Unit,
    onQuickAddHealthRecord: (HealthRecord, Boolean) -> Unit,
    onCompleteHealthTask: (HealthRecord, Int?) -> Unit,
    onQuickConfirmFeeding: (DietPlan, FeedingPeriod, String) -> Unit,
    onQuickAddHorse: (Horse) -> Unit
) {
    val strings = LocalAppStrings.current
    val canViewFinance = role == AppRole.ADMIN
    val todayLabel = remember { formatDateShortWithDay(System.currentTimeMillis()) }

    var showQuickMenu by remember { mutableStateOf(false) }
    var showQuickFinanceDialog by remember { mutableStateOf(false) }
    var showQuickHealthDialog by remember { mutableStateOf(false) }
    var showQuickFeedDialog by remember { mutableStateOf(false) }
    var showQuickHorseDialog by remember { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showQuickMenu = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("dashboard_quick_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = strings.quickEntry)
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.quickEntry, fontWeight = FontWeight.Bold)
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Banner
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, SolarYellow.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_haras_hero),
                            contentDescription = org.name,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            ObsidianBlack.copy(alpha = 0.94f),
                                            ObsidianBlack.copy(alpha = 0.62f)
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = SolarYellow.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(50.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, SolarYellow.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = "${OrgType.fromRaw(org.type).label.uppercase()} • $todayLabel",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SolarYellow,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                RoleBadge(role = role)
                            }
                            Column {
                                Text(
                                    text = org.name,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = org.city.ifBlank { "Operação Equestre Integrada" },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.86f)
                                )
                            }
                        }
                    }
                }
            }

            // KPI Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiCard(
                            title = strings.totalHorses,
                            value = "${summary.totalHorsesCount}",
                            subtitle = strings.activeInHerd(summary.activeHorsesCount),
                            icon = Icons.Rounded.Pets,
                            accentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        if (canViewFinance) {
                            KpiCard(
                                title = strings.monthlyExpense,
                                value = formatBrl(summary.monthlyExpense),
                                subtitle = "Ração, Vet, Casco, Geral",
                                icon = Icons.Rounded.ArrowCircleDown,
                                accentColor = CrimsonAlert,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            KpiCard(
                                title = strings.activeAlerts,
                                value = "${summary.alerts.size}",
                                subtitle = "Sanidade e estoque",
                                icon = Icons.Rounded.NotificationsActive,
                                accentColor = AmberGold,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (canViewFinance) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            KpiCard(
                                title = strings.avgCostPerHorse,
                                value = formatBrl(summary.avgCostPerHorse),
                                subtitle = "Média do mês atual",
                                icon = Icons.Rounded.Calculate,
                                accentColor = SaddleLeatherLight,
                                modifier = Modifier.weight(1f)
                            )
                            KpiCard(
                                title = strings.netBalance,
                                value = formatBrl(summary.netBalance),
                                subtitle = "${strings.revenueLabel}: ${formatBrl(summary.monthlyRevenue)}",
                                icon = Icons.AutoMirrored.Rounded.TrendingUp,
                                accentColor = if (summary.netBalance >= 0) SuccessEmerald else CrimsonAlert,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            KpiCard(
                                title = strings.openIncidents,
                                value = "$openIncidentsCount",
                                subtitle = "Em aberto nas baias",
                                icon = Icons.Rounded.ReportProblem,
                                accentColor = SaddleLeatherLight,
                                modifier = Modifier.weight(1f)
                            )
                            KpiCard(
                                title = strings.accessLabel,
                                value = role.shortLabel,
                                subtitle = "Financeiro restrito",
                                icon = Icons.Rounded.VerifiedUser,
                                accentColor = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // AI & Stall QR Power Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = onOpenAiAssistant,
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dashboard_ai_assistant_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = "Assistente IA",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = "IA Nota / Voz",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "Foto NF ou ditado",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                    Surface(
                        onClick = onOpenQrScanner,
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dashboard_qr_scanner_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Rounded.QrCodeScanner,
                                contentDescription = "Ler QR da Baia",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = "Ler QR Baia",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Dieta & ficha rápida",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Quick Action Shortcuts
            item {
                Text(strings.quickAccess, style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickShortcutCard(
                        icon = Icons.Rounded.Pets,
                        label = strings.navHerd,
                        tint = MaterialTheme.colorScheme.primary,
                        onClick = onNavigateToHorses,
                        modifier = Modifier.weight(1f).testTag("quick_horses")
                    )
                    QuickShortcutCard(
                        icon = Icons.Rounded.Restaurant,
                        label = strings.feedAndStock,
                        tint = SaddleLeatherLight,
                        onClick = { onNavigateToManagement(0) },
                        modifier = Modifier.weight(1f).testTag("quick_feed")
                    )
                    QuickShortcutCard(
                        icon = Icons.Rounded.Vaccines,
                        label = strings.healthAndGta,
                        tint = CrimsonAlert,
                        onClick = { onNavigateToManagement(1) },
                        modifier = Modifier.weight(1f).testTag("quick_health")
                    )
                    if (canViewFinance) {
                        QuickShortcutCard(
                            icon = Icons.Rounded.Payments,
                            label = strings.navFinance,
                            tint = MaterialTheme.colorScheme.primary,
                            onClick = onNavigateToFinance,
                            modifier = Modifier.weight(1f).testTag("quick_finance")
                        )
                    } else {
                        QuickShortcutCard(
                            icon = Icons.Rounded.Handyman,
                            label = strings.structureMaintenance,
                            tint = MaterialTheme.colorScheme.primary,
                            onClick = { onNavigateToManagement(4) },
                            modifier = Modifier.weight(1f).testTag("quick_structure")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickShortcutCard(
                        icon = Icons.Rounded.Handyman,
                        label = strings.structureMaintenance,
                        tint = MaterialTheme.colorScheme.primary,
                        onClick = { onNavigateToManagement(4) },
                        modifier = Modifier.weight(1f).testTag("quick_structure_row")
                    )
                    QuickShortcutCard(
                        icon = Icons.Rounded.Favorite,
                        label = strings.tabReproduction,
                        tint = SaddleLeatherLight,
                        onClick = { onNavigateToManagement(2) },
                        modifier = Modifier.weight(1f).testTag("quick_reproduction")
                    )
                    QuickShortcutCard(
                        icon = Icons.Rounded.EmojiEvents,
                        label = strings.tabTraining,
                        tint = AmberGoldBright,
                        onClick = { onNavigateToManagement(3) },
                        modifier = Modifier.weight(1f).testTag("quick_training")
                    )
                }
            }

            // Interactive Calendar-Based Sanitary Dashboard View (Vaccination & Deworming Schedules)
            item {
                SanitaryCalendarCard(
                    horses = horses,
                    healthRecords = healthRecords,
                    onCompleteTask = onCompleteHealthTask,
                    onOpenHealthTab = { onNavigateToManagement(1) }
                )
            }

            // Dedicated Health & Operations Alerts Section
            item {
                val healthAndOpsAlerts = remember(summary.alerts) {
                    summary.alerts.filter {
                        it.kind != AlertKind.ESTOQUE_CRITICO && it.kind != AlertKind.VALIDADE_INSUMO
                    }
                }
                val stockAndExpiryAlerts = remember(summary.alerts) {
                    summary.alerts.filter {
                        it.kind == AlertKind.ESTOQUE_CRITICO || it.kind == AlertKind.VALIDADE_INSUMO
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(strings.healthAlertsSection, style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Exames AIE/Mormo (GTA), vacinas, casco e estrutura",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (healthAndOpsAlerts.isNotEmpty()) {
                        Surface(color = CrimsonAlert.copy(alpha = 0.16f), shape = RoundedCornerShape(50.dp)) {
                            Text(
                                text = "${healthAndOpsAlerts.size} pendências",
                                style = MaterialTheme.typography.labelMedium,
                                color = CrimsonAlert,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                if (healthAndOpsAlerts.isEmpty()) {
                    Surface(
                        color = SuccessEmerald.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = SuccessEmerald)
                            Text(
                                "Sanidade e estrutura em dia! Nenhuma pendência urgente.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        healthAndOpsAlerts.forEach { alert ->
                            AlertBannerCard(
                                alert = alert,
                                modifier = Modifier.clickable {
                                    when (alert.kind) {
                                        AlertKind.MANUTENCAO_ESTRUTURA -> onNavigateToManagement(4)
                                        else -> onNavigateToManagement(1)
                                    }
                                }
                            )
                        }
                    }
                }

                if (stockAndExpiryAlerts.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text("Alertas de Estoque & Validade", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        stockAndExpiryAlerts.forEach { alert ->
                            AlertBannerCard(
                                alert = alert,
                                modifier = Modifier.clickable {
                                    onNavigateToManagement(0)
                                }
                            )
                        }
                    }
                }
            }

            // Charts (Admin only)
            if (canViewFinance) {
                item {
                    ExpenseDonutChart(
                        slices = summary.expenseSlices,
                        totalExpense = summary.monthlyExpense
                    )
                }
                item {
                    MonthlyCostBarChart(bars = summary.monthlyCostBars)
                }
            }

            item { Spacer(modifier = Modifier.height(78.dp)) }
        }
    }

    if (showQuickMenu) {
        AlertDialog(
            onDismissRequest = { showQuickMenu = false },
            title = { Text("Lançamento Rápido no Campo") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickMenuActionRow(
                        icon = Icons.Rounded.AutoAwesome,
                        tint = MaterialTheme.colorScheme.primary,
                        title = "Assistente IA (Foto Nota / Voz)",
                        subtitle = "Tire foto de nota fiscal ou fale o lançamento",
                        onClick = {
                            showQuickMenu = false
                            onOpenAiAssistant()
                        }
                    )
                    QuickMenuActionRow(
                        icon = Icons.Rounded.QrCodeScanner,
                        tint = MaterialTheme.colorScheme.primary,
                        title = "Ler QR Code da Baia",
                        subtitle = "Trato rápido e ficha do animal na cocheira",
                        onClick = {
                            showQuickMenu = false
                            onOpenQrScanner()
                        }
                    )
                    if (canViewFinance) {
                        QuickMenuActionRow(
                            icon = Icons.Rounded.AccountBalanceWallet,
                            tint = AmberGold,
                            title = "Lançar Despesa / Receita",
                            subtitle = "Com rateio automático por cavalo ou grupo",
                            onClick = {
                                showQuickMenu = false
                                showQuickFinanceDialog = true
                            }
                        )
                    }
                    QuickMenuActionRow(
                        icon = Icons.Rounded.Vaccines,
                        tint = CrimsonAlert,
                        title = "Vacina, AIE/Mormo ou Casco",
                        subtitle = "Agenda vencimento e atualiza alertas",
                        onClick = {
                            showQuickMenu = false
                            showQuickHealthDialog = true
                        }
                    )
                    QuickMenuActionRow(
                        icon = Icons.Rounded.Restaurant,
                        tint = SaddleLeatherLight,
                        title = "Confirmar Trato Diário",
                        subtitle = "Baixa automática no estoque + custo por animal",
                        onClick = {
                            showQuickMenu = false
                            showQuickFeedDialog = true
                        }
                    )
                    QuickMenuActionRow(
                        icon = Icons.Rounded.Pets,
                        tint = MaterialTheme.colorScheme.primary,
                        title = "Cadastrar Novo Cavalo",
                        subtitle = "Ficha completa, baia e nascimento",
                        onClick = {
                            showQuickMenu = false
                            showQuickHorseDialog = true
                        }
                    )
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showQuickMenu = false }) {
                    Text("Fechar")
                }
            }
        )
    }

    if (showQuickFinanceDialog) {
        AddFinancialEntryDialog(
            horses = horses,
            clients = clients,
            onDismiss = { showQuickFinanceDialog = false },
            onSave = { entry ->
                onQuickAddFinancialEntry(entry)
                showQuickFinanceDialog = false
            }
        )
    }

    if (showQuickHealthDialog) {
        if (horses.isEmpty()) {
            AlertDialog(
                onDismissRequest = { showQuickHealthDialog = false },
                title = { Text("Cadastre um cavalo primeiro") },
                text = { Text("Para lançar vacinas ou exames AIE/Mormo, adicione pelo menos 1 animal no Plantel.") },
                confirmButton = {
                    Button(onClick = {
                        showQuickHealthDialog = false
                        showQuickHorseDialog = true
                    }) { Text("Cadastrar Cavalo") }
                },
                dismissButton = {
                    TextButton(onClick = { showQuickHealthDialog = false }) { Text("Fechar") }
                }
            )
        } else {
            AddHealthRecordDialog(
                horses = horses,
                showPrices = canViewFinance,
                onDismiss = { showQuickHealthDialog = false },
                onSave = { rec, alsoExp ->
                    onQuickAddHealthRecord(rec, alsoExp)
                    showQuickHealthDialog = false
                }
            )
        }
    }

    if (showQuickFeedDialog) {
        QuickFeedingDialog(
            diets = diets,
            userName = userName,
            onDismiss = { showQuickFeedDialog = false },
            onConfirmFeeding = onQuickConfirmFeeding
        )
    }

    if (showQuickHorseDialog) {
        AddHorseDialog(
            clients = clients,
            onDismiss = { showQuickHorseDialog = false },
            onSave = { horse ->
                onQuickAddHorse(horse)
                showQuickHorseDialog = false
            }
        )
    }
}

@Composable
private fun QuickMenuActionRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = tint)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun QuickShortcutCard(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.heightIn(min = 76.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 1.dp,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1
            )
        }
    }
}
