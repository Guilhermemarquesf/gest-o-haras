package com.example.ui.screens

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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.*
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TratadorModeScreen(
    orgName: String,
    userName: String,
    horses: List<Horse>,
    diets: List<DietPlan>,
    feedLogs: List<FeedLog>,
    incidents: List<StableIncident>,
    maintenanceTasks: List<MaintenanceTask>,
    onConfirmFeeding: (DietPlan, FeedingPeriod, String) -> Unit,
    onReportIncident: (StableIncident, Boolean) -> Unit,
    onResolveIncident: (String) -> Unit,
    onAddMaintenanceTask: (MaintenanceTask) -> Unit,
    onUpdateMaintenanceStatus: (MaintenanceTask, MaintenanceStatus) -> Unit,
    onOpenQrScanner: () -> Unit,
    onOpenAiAssistant: () -> Unit
) {
    val strings = LocalAppStrings.current
    var selectedPeriod by remember { mutableStateOf(FeedingPeriod.MANHA) }
    var showIncidentDialog by remember { mutableStateOf(false) }
    var showMaintenanceDialog by remember { mutableStateOf(false) }

    val todayStr = remember {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    val confirmedTodaySet = remember(feedLogs, selectedPeriod, todayStr) {
        feedLogs
            .filter { !it.reversed && it.logDateStr == todayStr && it.period == selectedPeriod.name }
            .map { "${it.horseId}_${it.feedItemId}" }
            .toSet()
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showIncidentDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("tratador_incident_fab")
            ) {
                Icon(Icons.Rounded.ReportProblem, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Ocorrência / Baia")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "MODO TRATADOR (COCHEIRA)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(orgName, style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "Confirme o trato diário, leia o QR da baia, fale com a IA ou registre ocorrências.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
                        onClick = onOpenQrScanner,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("tratador_qr_button")
                    ) {
                        Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ler QR Baia")
                    }
                    FilledTonalButton(
                        onClick = onOpenAiAssistant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("tratador_ai_button")
                    ) {
                        Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Voz / Texto IA")
                    }
                    OutlinedButton(
                        onClick = { showMaintenanceDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("tratador_maintenance_button")
                    ) {
                        Icon(Icons.Rounded.Handyman, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.structureMaintenance)
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FeedingPeriod.entries.forEach { period ->
                        FilterChip(
                            selected = selectedPeriod == period,
                            onClick = { selectedPeriod = period },
                            label = { Text(period.label) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item {
                Text("Trato Diário (${selectedPeriod.label})", style = MaterialTheme.typography.titleLarge)
            }

            val activeDiets = diets.filter { diet ->
                diet.active && when (selectedPeriod) {
                    FeedingPeriod.MANHA -> diet.morningQty > 0
                    FeedingPeriod.TARDE -> diet.afternoonQty > 0
                    FeedingPeriod.NOITE -> diet.nightQty > 0
                }
            }

            if (activeDiets.isEmpty()) {
                item {
                    Text(
                        "Nenhuma dieta configurada para o período da ${selectedPeriod.label}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(activeDiets, key = { it.id }) { diet ->
                    val horse = horses.firstOrNull { it.id == diet.horseId }
                    val qty = when (selectedPeriod) {
                        FeedingPeriod.MANHA -> diet.morningQty
                        FeedingPeriod.TARDE -> diet.afternoonQty
                        FeedingPeriod.NOITE -> diet.nightQty
                    }
                    val alreadyDone = confirmedTodaySet.contains("${diet.horseId}_${diet.feedItemId}")
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        shadowElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(diet.horseName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${horse?.location ?: "Sem baia"} • $qty ${diet.unit} de ${diet.feedItemName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (alreadyDone) {
                                Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = RoundedCornerShape(10.dp)) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = SuccessEmerald, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Feito", style = MaterialTheme.typography.labelMedium, color = SuccessEmerald)
                                    }
                                }
                            } else {
                                Button(
                                    onClick = { onConfirmFeeding(diet, selectedPeriod, userName) },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Confirmar")
                                }
                            }
                        }
                    }
                }
            }

            if (maintenanceTasks.any { it.status != MaintenanceStatus.RESOLVIDO.name }) {
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(strings.maintenanceTitle, style = MaterialTheme.typography.titleLarge)
                }
                items(
                    maintenanceTasks.filter { it.status != MaintenanceStatus.RESOLVIDO.name },
                    key = { "maint_${it.id}" }
                ) { task ->
                    val status = MaintenanceStatus.fromRaw(task.status)
                    val area = MaintenanceArea.fromRaw(task.area)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${strings.maintenanceAreaLabel(area)} • ${task.title}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                if (task.description.isNotBlank()) {
                                    Text(task.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (status == MaintenanceStatus.ABERTO) {
                                OutlinedButton(onClick = { onUpdateMaintenanceStatus(task, MaintenanceStatus.EM_ANDAMENTO) }) {
                                    Text(strings.startWorkBtn)
                                }
                            }
                            Button(onClick = { onUpdateMaintenanceStatus(task, MaintenanceStatus.RESOLVIDO) }) {
                                Text(strings.markResolvedBtn)
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text("Ocorrências & Movimentações Recentes", style = MaterialTheme.typography.titleLarge)
            }

            items(incidents.sortedBy { it.resolved }, key = { it.id }) { inc ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (inc.resolved) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f) else MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${inc.horseName} • ${IncidentType.fromRaw(inc.incidentType).label}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(inc.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (!inc.newLocation.isNullOrBlank()) {
                                Text("Nova baia/piquete: ${inc.newLocation}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        if (!inc.resolved) {
                            OutlinedButton(onClick = { onResolveIncident(inc.id) }) {
                                Text("Resolver")
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }

    if (showIncidentDialog && horses.isNotEmpty()) {
        var selectedHorse by remember { mutableStateOf(horses.first()) }
        var type by remember { mutableStateOf(IncidentType.MANQUEIRA) }
        var description by remember { mutableStateOf("") }
        var newLoc by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showIncidentDialog = false },
            title = { Text("Registrar Ocorrência / Baia") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        horses.forEach { h -> FilterChip(selected = selectedHorse.id == h.id, onClick = { selectedHorse = h }, label = { Text(h.name) }) }
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IncidentType.entries.forEach { t -> FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) }) }
                    }
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Observação rápida *") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (type == IncidentType.MOVIMENTACAO_BAIA) {
                        OutlinedTextField(
                            value = newLoc,
                            onValueChange = { newLoc = it },
                            label = { Text("Nova Baia / Piquete") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReportIncident(
                            StableIncident(
                                horseId = selectedHorse.id,
                                horseName = selectedHorse.name,
                                incidentType = type.name,
                                description = description.trim(),
                                newLocation = newLoc.trim().takeIf { it.isNotBlank() },
                                reportedBy = userName,
                                resolved = false
                            ),
                            type == IncidentType.MOVIMENTACAO_BAIA && newLoc.isNotBlank()
                        )
                        showIncidentDialog = false
                    },
                    enabled = description.trim().isNotEmpty()
                ) { Text("Registrar") }
            },
            dismissButton = { TextButton(onClick = { showIncidentDialog = false }) { Text("Cancelar") } }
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
}
