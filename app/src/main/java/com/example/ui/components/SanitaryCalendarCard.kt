package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.SanitaryCalendarHelper
import com.example.model.*
import com.example.ui.theme.*
import java.util.Calendar

@Composable
fun SanitaryCalendarCard(
    horses: List<Horse>,
    healthRecords: List<HealthRecord>,
    onCompleteTask: (HealthRecord, Int?) -> Unit,
    onOpenHealthTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val nowMillis = remember { System.currentTimeMillis() }
    val initialCal = remember { Calendar.getInstance() }
    var displayYear by remember { mutableIntStateOf(initialCal.get(Calendar.YEAR)) }
    var displayMonth by remember { mutableIntStateOf(initialCal.get(Calendar.MONTH)) }
    var selectedDayKey by remember { mutableStateOf(SanitaryCalendarHelper.toDayKey(nowMillis)) }
    var onlyVaccineAndDeworming by remember { mutableStateOf(true) }
    var selectedHorseIdFilter by remember { mutableStateOf<String?>(null) }
    var taskPendingConfirmation by remember { mutableStateOf<HealthScheduleTask?>(null) }

    val allTasks = remember(healthRecords, onlyVaccineAndDeworming, selectedHorseIdFilter) {
        SanitaryCalendarHelper.extractScheduleTasks(
            records = healthRecords,
            onlyVaccineAndDeworming = onlyVaccineAndDeworming,
            nowMillis = System.currentTimeMillis()
        ).filter { selectedHorseIdFilter == null || it.record.horseId == selectedHorseIdFilter }
    }

    val tasksByDay = remember(allTasks) {
        allTasks.groupBy { it.dayKey }
    }

    val cells = remember(displayYear, displayMonth) {
        SanitaryCalendarHelper.buildMonthGrid(displayYear, displayMonth)
    }

    val monthPrefix = remember(displayYear, displayMonth) {
        "%04d-%02d".format(displayYear, displayMonth + 1)
    }

    val dayTasks = remember(tasksByDay, selectedDayKey) {
        tasksByDay[selectedDayKey].orEmpty()
    }

    val upcomingMonthOrOverdue = remember(allTasks, monthPrefix) {
        allTasks.filter { !it.isCompleted && (it.isOverdue || it.dayKey.startsWith(monthPrefix)) }
            .take(8)
    }

    val pendingTotalCount = remember(allTasks) { allTasks.count { !it.isCompleted } }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        tonalElevation = 1.dp,
        shadowElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("sanitary_calendar_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column {
                        Text(
                            text = "Calendário Sanitário",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Vacinas, vermífugos e reforços por cavalo",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    color = if (pendingTotalCount > 0) AmberContainer else SuccessEmerald.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(50.dp)
                ) {
                    Text(
                        text = if (pendingTotalCount > 0) "$pendingTotalCount pendentes" else "Em dia",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (pendingTotalCount > 0) OnAmberContainer else SuccessEmerald,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Type + Horse Filters
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = onlyVaccineAndDeworming,
                    onClick = { onlyVaccineAndDeworming = true },
                    leadingIcon = { Icon(Icons.Rounded.Vaccines, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Vacinas & Vermífugos") },
                    modifier = Modifier.testTag("calendar_filter_vaccines")
                )
                FilterChip(
                    selected = !onlyVaccineAndDeworming,
                    onClick = { onlyVaccineAndDeworming = false },
                    leadingIcon = { Icon(Icons.Rounded.HealthAndSafety, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Todos Sanitários") },
                    modifier = Modifier.testTag("calendar_filter_all")
                )
                if (horses.size > 1) {
                    horses.take(8).forEach { horse ->
                        FilterChip(
                            selected = selectedHorseIdFilter == horse.id,
                            onClick = {
                                selectedHorseIdFilter = if (selectedHorseIdFilter == horse.id) null else horse.id
                            },
                            label = { Text(horse.name) }
                        )
                    }
                }
            }

            // Month Navigator
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = {
                            if (displayMonth == 0) {
                                displayMonth = 11
                                displayYear -= 1
                            } else {
                                displayMonth -= 1
                            }
                        },
                        modifier = Modifier.testTag("calendar_prev_month")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Mês anterior")
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = SanitaryCalendarHelper.monthTitle(displayYear, displayMonth),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        TextButton(
                            onClick = {
                                val todayCal = Calendar.getInstance()
                                displayYear = todayCal.get(Calendar.YEAR)
                                displayMonth = todayCal.get(Calendar.MONTH)
                                selectedDayKey = SanitaryCalendarHelper.toDayKey(todayCal.timeInMillis)
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("calendar_today_btn")
                        ) {
                            Text("Hoje", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    IconButton(
                        onClick = {
                            if (displayMonth == 11) {
                                displayMonth = 0
                                displayYear += 1
                            } else {
                                displayMonth += 1
                            }
                        },
                        modifier = Modifier.testTag("calendar_next_month")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Próximo mês")
                    }
                }
            }

            // Day of Week Headers
            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb").forEach { dow ->
                    Text(
                        text = dow,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 7-Column Calendar Grid
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                cells.chunked(7).forEach { week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        week.forEach { cell ->
                            if (cell.dayOfMonth == null || cell.dayKey == null) {
                                Spacer(modifier = Modifier.weight(1f).height(48.dp))
                            } else {
                                val cellTasks = tasksByDay[cell.dayKey].orEmpty()
                                val isSelected = cell.dayKey == selectedDayKey
                                val hasOverdue = cellTasks.any { !it.isCompleted && it.isOverdue }
                                val hasPendingVaccine = cellTasks.any {
                                    !it.isCompleted && !it.isOverdue &&
                                        it.record.recordType == HealthRecordType.VACINA.name
                                }
                                val hasPendingDeworm = cellTasks.any {
                                    !it.isCompleted && !it.isOverdue &&
                                        it.record.recordType == HealthRecordType.VERMIFUGO.name
                                }
                                val hasOtherPending = cellTasks.any {
                                    !it.isCompleted && !it.isOverdue &&
                                        it.record.recordType != HealthRecordType.VACINA.name &&
                                        it.record.recordType != HealthRecordType.VERMIFUGO.name
                                }
                                val hasCompletedOnly = cellTasks.isNotEmpty() && cellTasks.all { it.isCompleted }

                                val containerBg = when {
                                    isSelected -> MaterialTheme.colorScheme.primary
                                    cell.isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    cellTasks.any { !it.isCompleted && it.isOverdue } -> CrimsonContainer.copy(alpha = 0.55f)
                                    cellTasks.any { !it.isCompleted } -> AmberContainer.copy(alpha = 0.45f)
                                    else -> Color.Transparent
                                }
                                val textColor = when {
                                    isSelected -> MaterialTheme.colorScheme.onPrimary
                                    cell.isToday -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.onSurface
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(containerBg)
                                        .then(
                                            if (cell.isToday && !isSelected) {
                                                Modifier.border(
                                                    1.dp,
                                                    MaterialTheme.colorScheme.primary,
                                                    RoundedCornerShape(10.dp)
                                                )
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .clickable { selectedDayKey = cell.dayKey }
                                        .testTag("calendar_day_${cell.dayKey}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = "${cell.dayOfMonth}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isSelected || cell.isToday || cellTasks.isNotEmpty()) FontWeight.Bold else FontWeight.Normal,
                                            color = textColor
                                        )
                                        if (cellTasks.isNotEmpty()) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                                if (hasOverdue) {
                                                    Box(Modifier.size(6.dp).clip(CircleShape).background(if (isSelected) Color.White else CrimsonAlert))
                                                }
                                                if (hasPendingVaccine) {
                                                    Box(Modifier.size(6.dp).clip(CircleShape).background(if (isSelected) Color.White else AmberGold))
                                                }
                                                if (hasPendingDeworm) {
                                                    Box(Modifier.size(6.dp).clip(CircleShape).background(if (isSelected) Color.White else SuccessEmerald))
                                                }
                                                if (hasOtherPending) {
                                                    Box(Modifier.size(6.dp).clip(CircleShape).background(if (isSelected) Color.White else SaddleLeatherLight))
                                                }
                                                if (hasCompletedOnly) {
                                                    Box(Modifier.size(6.dp).clip(CircleShape).background(if (isSelected) Color.White else SuccessEmerald.copy(alpha = 0.7f)))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Legend Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendDot(color = AmberGold, label = "Vacina")
                LegendDot(color = SuccessEmerald, label = "Vermífugo / Concluída")
                LegendDot(color = CrimsonAlert, label = "Atrasada")
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

            // Selected Day Tasks
            val displayTasks = if (dayTasks.isNotEmpty()) dayTasks else upcomingMonthOrOverdue
            val sectionHeader = if (dayTasks.isNotEmpty()) {
                val formattedSelected = formatDateBr(
                    dayTasks.first().scheduledMillis
                )
                "Agenda do dia $formattedSelected (${dayTasks.size})"
            } else {
                "Próximas & Atrasadas por Cavalo"
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = sectionHeader,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                TextButton(
                    onClick = onOpenHealthTab,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text("Gerenciar", style = MaterialTheme.typography.labelMedium)
                }
            }

            if (displayTasks.isEmpty()) {
                Text(
                    text = "Nenhuma vacina ou vermífugo pendente para este período. Toque em 'Gerenciar' para agendar novas doses.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    displayTasks.forEach { task ->
                        val horseLocation = remember(horses, task.record.horseId) {
                            horses.firstOrNull { it.id == task.record.horseId }?.location.orEmpty()
                        }
                        CalendarHealthTaskRow(
                            task = task,
                            horseLocation = horseLocation,
                            onTapRow = {
                                if (!task.isCompleted) {
                                    taskPendingConfirmation = task
                                }
                            },
                            onQuickComplete = {
                                if (!task.isCompleted) {
                                    val defaultBooster = when (HealthRecordType.fromRaw(task.record.recordType)) {
                                        HealthRecordType.VACINA, HealthRecordType.VERMIFUGO -> 180
                                        HealthRecordType.EXAME_AIE, HealthRecordType.EXAME_MORMO -> 60
                                        HealthRecordType.FERRAGEAMENTO -> 35
                                        else -> null
                                    }
                                    onCompleteTask(task.record, defaultBooster)
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    val targetTask = taskPendingConfirmation
    if (targetTask != null) {
        val type = HealthRecordType.fromRaw(targetTask.record.recordType)
        val defaultDays = when (type) {
            HealthRecordType.VACINA, HealthRecordType.VERMIFUGO -> 180
            HealthRecordType.EXAME_AIE, HealthRecordType.EXAME_MORMO -> 60
            HealthRecordType.FERRAGEAMENTO -> 35
            else -> 0
        }
        var scheduleNext by remember(targetTask) { mutableStateOf(defaultDays > 0) }
        var boosterDays by remember(targetTask) { mutableIntStateOf(if (defaultDays > 0) defaultDays else 180) }

        AlertDialog(
            onDismissRequest = { taskPendingConfirmation = null },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.TaskAlt,
                    contentDescription = null,
                    tint = SuccessEmerald
                )
            },
            title = {
                Text("Concluir Tarefa Sanitária", fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${targetTask.record.horseName} • ${targetTask.record.title}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Tipo: ${type.label} • Previsto para ${formatDateBr(targetTask.scheduledMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (targetTask.record.productOrDetail.isNotBlank()) {
                        Text(
                            text = "Produto: ${targetTask.record.productOrDetail}${if (targetTask.record.dose.isNotBlank()) " (${targetTask.record.dose})" else ""}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = scheduleNext, onCheckedChange = { scheduleNext = it })
                        Text(
                            text = "Agendar próximo reforço automático",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (scheduleNext) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(35 to "35d", 60 to "60d", 90 to "90d", 180 to "6 meses", 365 to "1 ano").forEach { (days, label) ->
                                FilterChip(
                                    selected = boosterDays == days,
                                    onClick = { boosterDays = days },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCompleteTask(targetTask.record, if (scheduleNext) boosterDays else null)
                        taskPendingConfirmation = null
                    },
                    modifier = Modifier.testTag("confirm_complete_health_task_btn")
                ) {
                    Text("Marcar como Concluída")
                }
            },
            dismissButton = {
                TextButton(onClick = { taskPendingConfirmation = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CalendarHealthTaskRow(
    task: HealthScheduleTask,
    horseLocation: String,
    onTapRow: () -> Unit,
    onQuickComplete: () -> Unit
) {
    val rec = task.record
    val type = HealthRecordType.fromRaw(rec.recordType)
    val daysDiff = SanitaryCalendarHelper.daysUntil(task.scheduledMillis)

    val statusColor = when {
        task.isCompleted -> SuccessEmerald
        task.isOverdue -> CrimsonAlert
        daysDiff <= 7 -> AmberGold
        else -> MaterialTheme.colorScheme.primary
    }
    val statusBadge = when {
        task.isCompleted -> "CONCLUÍDA"
        daysDiff < 0 -> "ATRASADO ${-daysDiff}d"
        daysDiff == 0 -> "HOJE"
        else -> "Em ${daysDiff}d"
    }

    Surface(
        onClick = onTapRow,
        shape = RoundedCornerShape(14.dp),
        color = if (task.isCompleted) {
            SuccessEmerald.copy(alpha = 0.09f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        },
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.3f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("calendar_task_row_${rec.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = rec.horseName,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (horseLocation.isNotBlank()) {
                        Text(
                            text = "• $horseLocation",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        color = statusColor.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = statusBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "${type.label}: ${rec.title}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append(if (task.isCompleted) "Aplicado em ${formatDateBr(task.scheduledMillis)}" else "Previsto: ${formatDateBr(task.scheduledMillis)}")
                        if (rec.productOrDetail.isNotBlank()) append(" • ${rec.productOrDetail}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (task.isCompleted) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Concluída",
                    tint = SuccessEmerald,
                    modifier = Modifier.size(28.dp)
                )
            } else {
                FilledTonalIconButton(
                    onClick = onQuickComplete,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("complete_health_task_${rec.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircleOutline,
                        contentDescription = "Marcar como concluída",
                        tint = SuccessEmerald
                    )
                }
            }
        }
    }
}
