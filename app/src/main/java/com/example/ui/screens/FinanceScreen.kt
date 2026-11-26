package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.EquiRepository
import com.example.model.*
import com.example.ui.components.DatePickerField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.formatBrl
import com.example.ui.components.formatDateBr
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.*

@Composable
fun FinanceScreen(
    orgName: String,
    horses: List<Horse>,
    entries: List<FinancialEntry>,
    clients: List<BoardingClient>,
    clientInvoices: List<ClientInvoiceSummary>,
    healthRecords: List<HealthRecord>,
    diets: List<DietPlan>,
    feedLogs: List<FeedLog>,
    auditLogs: List<AuditLogEntry>,
    costBreakdownProvider: (String) -> HorseCostBreakdown,
    travelReadinessProvider: (String) -> TravelReadinessStatus,
    onAddEntry: (FinancialEntry) -> Unit,
    onMarkPaid: (String) -> Unit,
    onReverseEntry: (FinancialEntry, String) -> Unit,
    onAddClient: (BoardingClient) -> Unit,
    onGenerateInvoice: (ClientInvoiceSummary) -> Unit,
    onExportFinanceCsv: () -> Unit,
    onOpenAiReceipt: () -> Unit
) {
    val strings = LocalAppStrings.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddEntryDialog by remember { mutableStateOf(false) }
    var showAddClientDialog by remember { mutableStateOf(false) }
    var showAuditDialog by remember { mutableStateOf(false) }
    var reversalTargetEntry by remember { mutableStateOf<FinancialEntry?>(null) }
    var statementHorse by remember { mutableStateOf<Horse?>(null) }

    val activeEntries = remember(entries) { entries.filter { !it.reversed } }
    val totalReceitas = remember(activeEntries) {
        activeEntries.filter { it.entryType == FinancialEntryType.RECEITA.name }.sumOf { it.totalAmount }
    }
    val totalDespesas = remember(activeEntries) {
        activeEntries.filter { it.entryType == FinancialEntryType.DESPESA.name }.sumOf { it.totalAmount }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    if (selectedTab == 0) showAddEntryDialog = true else showAddClientDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("finance_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (selectedTab == 0) "Novo Lançamento" else "Novo Cliente")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text(strings.tabCashflow) },
                    modifier = Modifier.testTag("finance_tab_cashflow")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text(strings.tabBoarding) },
                    modifier = Modifier.testTag("finance_tab_boarding")
                )
            }

            if (selectedTab == 0) {
                CashFlowTab(
                    entries = entries,
                    totalReceitas = totalReceitas,
                    totalDespesas = totalDespesas,
                    onMarkPaid = onMarkPaid,
                    onReverseClick = { reversalTargetEntry = it },
                    onExportCsv = onExportFinanceCsv,
                    onOpenAudit = { showAuditDialog = true },
                    onOpenAiReceipt = onOpenAiReceipt,
                    onAddClick = { showAddEntryDialog = true }
                )
            } else {
                BoardingClientsTab(
                    clients = clients,
                    invoices = clientInvoices,
                    onGenerateInvoice = onGenerateInvoice,
                    onOpenHorseStatement = { horse -> statementHorse = horse },
                    onAddClientClick = { showAddClientDialog = true }
                )
            }
        }
    }

    val targetHorse = statementHorse
    if (targetHorse != null) {
        HorseOwnerStatementDialog(
            orgName = orgName,
            horse = targetHorse,
            costBreakdown = costBreakdownProvider(targetHorse.id),
            travelStatus = travelReadinessProvider(targetHorse.id),
            healthRecords = healthRecords,
            diets = diets,
            feedLogs = feedLogs,
            onDismiss = { statementHorse = null }
        )
    }

    if (showAddEntryDialog) {
        AddFinancialEntryDialog(
            horses = horses,
            clients = clients,
            onDismiss = { showAddEntryDialog = false },
            onSave = { entry ->
                onAddEntry(entry)
                showAddEntryDialog = false
            },
            onOpenAiReceipt = {
                showAddEntryDialog = false
                onOpenAiReceipt()
            }
        )
    }

    if (showAddClientDialog) {
        AddClientDialog(
            onDismiss = { showAddClientDialog = false },
            onSave = { client ->
                onAddClient(client)
                showAddClientDialog = false
            }
        )
    }

    val revTarget = reversalTargetEntry
    if (revTarget != null) {
        ReversalReasonDialog(
            title = strings.reverseEntryTitle,
            itemSummary = "${revTarget.description} • ${formatBrl(revTarget.totalAmount)}",
            onDismiss = { reversalTargetEntry = null },
            onConfirm = { reason ->
                onReverseEntry(revTarget, reason)
                reversalTargetEntry = null
            }
        )
    }

    if (showAuditDialog) {
        AuditLogDialog(
            logs = auditLogs,
            onDismiss = { showAuditDialog = false }
        )
    }
}

@Composable
private fun CashFlowTab(
    entries: List<FinancialEntry>,
    totalReceitas: Double,
    totalDespesas: Double,
    onMarkPaid: (String) -> Unit,
    onReverseClick: (FinancialEntry) -> Unit,
    onExportCsv: () -> Unit,
    onOpenAudit: () -> Unit,
    onOpenAiReceipt: () -> Unit,
    onAddClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    var filterStatus by remember { mutableStateOf<FinancialStatus?>(null) }
    val filtered = remember(entries, filterStatus) {
        entries.filter { filterStatus == null || it.status == filterStatus!!.name }
            .sortedByDescending { it.dateMillis }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(strings.revenuesLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            formatBrl(totalReceitas),
                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = SuccessEmerald
                        )
                    }
                    Column {
                        Text(strings.expensesLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            formatBrl(totalDespesas),
                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = CrimsonAlert
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(strings.balanceLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            formatBrl(totalReceitas - totalDespesas),
                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onOpenAiReceipt,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("finance_ai_receipt_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Nota / Recibo (OCR)")
                }
                OutlinedButton(
                    onClick = onExportCsv,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("export_finance_csv_button")
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.exportReportBtn)
                }
                OutlinedButton(
                    onClick = onOpenAudit,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("finance_audit_log_button")
                ) {
                    Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.viewAuditLogBtn)
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(selected = filterStatus == null, onClick = { filterStatus = null }, label = { Text(strings.allFilter) })
                FinancialStatus.entries.forEach { st ->
                    FilterChip(
                        selected = filterStatus == st,
                        onClick = { filterStatus = if (filterStatus == st) null else st },
                        label = { Text(st.label) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.AccountBalanceWallet,
                    title = "Sem movimentações",
                    description = "Registre receitas e despesas com rateio automático ou leia uma foto de nota fiscal com IA.",
                    actionLabel = "Lançar Agora",
                    onAction = onAddClick
                )
            }
        } else {
            items(filtered, key = { it.id }) { entry ->
                val isExpense = entry.entryType == FinancialEntryType.DESPESA.name
                val status = FinancialStatus.fromRaw(entry.status)
                val statusColor = when (status) {
                    FinancialStatus.PAGO -> SuccessEmerald
                    FinancialStatus.PENDENTE -> AmberGold
                    FinancialStatus.ATRASADO -> CrimsonAlert
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (entry.reversed) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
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
                                text = "${FinancialCategory.fromRaw(entry.category).label} • ${formatDateBr(entry.dateMillis)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (entry.reversed) {
                                    Surface(color = CrimsonContainer, shape = RoundedCornerShape(8.dp)) {
                                        Text(
                                            text = strings.reversedBadge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CrimsonAlert,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                } else {
                                    Surface(color = statusColor.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
                                        Text(
                                            text = status.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = statusColor,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = entry.description,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (entry.reversed) formatBrl(0.0) else ((if (isExpense) "- " else "+ ") + formatBrl(entry.totalAmount)),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = when {
                                    entry.reversed -> MaterialTheme.colorScheme.onSurfaceVariant
                                    isExpense -> CrimsonAlert
                                    else -> SuccessEmerald
                                }
                            )
                        }
                        if (entry.reversed && entry.reversalReason.isNotBlank()) {
                            Text(
                                text = "Motivo estorno: ${entry.reversalReason} (${entry.reversedBy})",
                                style = MaterialTheme.typography.labelSmall,
                                color = CrimsonAlert
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${AllocationType.fromRaw(entry.allocationType).label}: ${entry.horseNamesSummary}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.weight(1f)
                            )
                            if (!entry.reversed) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (status != FinancialStatus.PAGO) {
                                        TextButton(onClick = { onMarkPaid(entry.id) }) {
                                            Text(strings.markPaid)
                                        }
                                    }
                                    TextButton(
                                        onClick = { onReverseClick(entry) },
                                        modifier = Modifier.testTag("reverse_finance_entry_${entry.id}")
                                    ) {
                                        Text(strings.reverseAction, color = CrimsonAlert)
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

@Composable
private fun BoardingClientsTab(
    clients: List<BoardingClient>,
    invoices: List<ClientInvoiceSummary>,
    onGenerateInvoice: (ClientInvoiceSummary) -> Unit,
    onOpenHorseStatement: (Horse) -> Unit,
    onAddClientClick: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (clients.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Groups,
                    title = "Clientes de Pensão / CTE",
                    description = "Cadastre proprietários de animais hospedados para fechar faturas mensais somando pensão, treino e despesas extras.",
                    actionLabel = "Cadastrar Proprietário",
                    onAction = onAddClientClick
                )
            }
        } else {
            items(invoices, key = { it.client.id }) { inv ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(inv.client.name, style = MaterialTheme.typography.titleLarge)
                                Text(
                                    "Venc. dia ${inv.client.dueDay} • ${inv.horses.size} animal(is)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = formatBrl(inv.totalDue),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (inv.horses.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                inv.horses.forEach { h ->
                                    AssistChip(
                                        onClick = { onOpenHorseStatement(h) },
                                        label = { Text("Extrato: ${h.name}") },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Pensão + Treino: ${formatBrl(inv.baseFees)}", style = MaterialTheme.typography.bodySmall)
                            Text("Extras do mês: ${formatBrl(inv.extraExpenses)}", style = MaterialTheme.typography.bodySmall)
                        }
                        Button(
                            onClick = { onGenerateInvoice(inv) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ReceiptLong, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Gerar Fatura Mensal (Contas a Receber)")
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}

@Composable
fun AddFinancialEntryDialog(
    horses: List<Horse>,
    clients: List<BoardingClient>,
    onDismiss: () -> Unit,
    onSave: (FinancialEntry) -> Unit,
    onOpenAiReceipt: (() -> Unit)? = null
) {
    var entryType by remember { mutableStateOf(FinancialEntryType.DESPESA) }
    var category by remember { mutableStateOf(FinancialCategory.VETERINARIO) }
    var description by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var status by remember { mutableStateOf(FinancialStatus.PAGO) }
    var allocation by remember { mutableStateOf(AllocationType.CAVALO_UNICO) }
    var dateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val selectedHorseIds = remember { mutableStateListOf<String>().apply { horses.firstOrNull()?.let { add(it.id) } } }
    var selectedClient by remember { mutableStateOf<BoardingClient?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Lançamento com Rateio Inteligente") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (onOpenAiReceipt != null) {
                    FilledTonalButton(
                        onClick = onOpenAiReceipt,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("dialog_open_receipt_ocr_btn")
                    ) {
                        Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Preencher via Foto da Nota (OCR)")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FinancialEntryType.entries.forEach { t ->
                        FilterChip(selected = entryType == t, onClick = { entryType = t }, label = { Text(t.label) })
                    }
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FinancialCategory.entries.forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.label) })
                    }
                }
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Descrição *") }, singleLine = true)
                OutlinedTextField(value = amountText, onValueChange = { amountText = it }, label = { Text("Valor Total (R$) *") }, singleLine = true)
                DatePickerField(
                    label = "Data do Lançamento / Vencimento",
                    dateMillis = dateMillis,
                    onDateSelected = { dateMillis = it }
                )

                Text("Status", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FinancialStatus.entries.forEach { s ->
                        FilterChip(selected = status == s, onClick = { status = s }, label = { Text(s.label) })
                    }
                }

                Text("Rateio de Custo", style = MaterialTheme.typography.titleSmall)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AllocationType.entries.forEach { al ->
                        FilterChip(
                            selected = allocation == al,
                            onClick = {
                                allocation = al
                                if (al == AllocationType.CAVALO_UNICO && selectedHorseIds.size > 1) {
                                    val first = selectedHorseIds.first()
                                    selectedHorseIds.clear()
                                    selectedHorseIds.add(first)
                                }
                            },
                            label = { Text(al.label) }
                        )
                    }
                }

                if (allocation != AllocationType.CUSTO_GERAL && horses.isNotEmpty()) {
                    Text(
                        if (allocation == AllocationType.CAVALO_UNICO) "Selecione o Cavalo:" else "Selecione o Grupo (rateio automático):",
                        style = MaterialTheme.typography.bodySmall
                    )
                    horses.forEach { h ->
                        val checked = selectedHorseIds.contains(h.id)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    if (allocation == AllocationType.CAVALO_UNICO) {
                                        selectedHorseIds.clear()
                                        if (isChecked) selectedHorseIds.add(h.id)
                                    } else {
                                        if (isChecked && !checked) selectedHorseIds.add(h.id)
                                        else if (!isChecked) selectedHorseIds.remove(h.id)
                                    }
                                }
                            )
                            Text(h.name, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                if (clients.isNotEmpty()) {
                    Text("Vincular a Cliente CTE (opcional):", style = MaterialTheme.typography.bodySmall)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        clients.forEach { cl ->
                            FilterChip(
                                selected = selectedClient?.id == cl.id,
                                onClick = { selectedClient = if (selectedClient?.id == cl.id) null else cl },
                                label = { Text(cl.name) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            val amount = amountText.replace(",", ".").toDoubleOrNull() ?: 0.0
            Button(
                onClick = {
                    val linkedIds = if (allocation == AllocationType.CUSTO_GERAL) emptyList() else selectedHorseIds.toList()
                    val summaryNames = if (allocation == AllocationType.CUSTO_GERAL) {
                        "Custo Geral da Propriedade"
                    } else {
                        horses.filter { it.id in linkedIds }.joinToString(", ") { it.name }.ifBlank { "Sem vínculo" }
                    }
                    onSave(
                        FinancialEntry(
                            entryType = entryType.name,
                            category = category.name,
                            description = description.trim(),
                            totalAmount = amount,
                            status = status.name,
                            paymentMethod = "PIX",
                            allocationType = allocation.name,
                            horseIds = linkedIds,
                            horseNamesSummary = summaryNames,
                            clientId = selectedClient?.id,
                            clientName = selectedClient?.name,
                            monthKey = EquiRepository.currentMonthKey(dateMillis),
                            dateMillis = dateMillis
                        )
                    )
                },
                enabled = description.trim().isNotEmpty() && amount > 0.0
            ) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
private fun AddClientDialog(
    onDismiss: () -> Unit,
    onSave: (BoardingClient) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var boardingFee by remember { mutableStateOf("1800") }
    var trainingFee by remember { mutableStateOf("1100") }
    var dueDay by remember { mutableStateOf("10") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Novo Proprietário / Pensionista") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nome Completo *") }, singleLine = true)
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Telefone / WhatsApp") }, singleLine = true)
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("E-mail") }, singleLine = true)
                OutlinedTextField(value = boardingFee, onValueChange = { boardingFee = it }, label = { Text("Mensalidade Baia/Pensão (R$)") }, singleLine = true)
                OutlinedTextField(value = trainingFee, onValueChange = { trainingFee = it }, label = { Text("Mensalidade Treinamento (R$)") }, singleLine = true)
                OutlinedTextField(value = dueDay, onValueChange = { dueDay = it }, label = { Text("Dia de Vencimento (1-31)") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        BoardingClient(
                            name = name.trim(),
                            phone = phone.trim(),
                            email = email.trim(),
                            monthlyBoardingFee = boardingFee.replace(",", ".").toDoubleOrNull() ?: 0.0,
                            monthlyTrainingFee = trainingFee.replace(",", ".").toDoubleOrNull() ?: 0.0,
                            dueDay = (dueDay.toLongOrNull() ?: 10L).coerceIn(1L, 31L),
                            active = true
                        )
                    )
                },
                enabled = name.trim().isNotEmpty()
            ) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
