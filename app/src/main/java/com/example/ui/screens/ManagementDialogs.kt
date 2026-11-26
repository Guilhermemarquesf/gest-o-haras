package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.*
import com.example.ui.components.DatePickerField
import com.example.ui.components.formatDateBr
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CrimsonAlert

@Composable
fun AddHealthRecordDialog(
    horses: List<Horse>,
    showPrices: Boolean,
    onDismiss: () -> Unit,
    onSave: (HealthRecord, Boolean) -> Unit
) {
    var selectedHorse by remember { mutableStateOf(horses.first()) }
    var recordType by remember { mutableStateOf(HealthRecordType.VACINA) }
    var title by remember { mutableStateOf("") }
    var product by remember { mutableStateOf("") }
    var batch by remember { mutableStateOf("") }
    var hasBatchExpiry by remember { mutableStateOf(false) }
    var batchExpiryMillis by remember { mutableLongStateOf(System.currentTimeMillis() + 180L * 86_400_000L) }
    var invoiceRef by remember { mutableStateOf("") }
    var supplier by remember { mutableStateOf("") }
    var dose by remember { mutableStateOf("") }
    var professional by remember { mutableStateOf("") }
    var appliedDateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var hasNextDue by remember { mutableStateOf(true) }
    var nextDueMillis by remember { mutableLongStateOf(System.currentTimeMillis() + 180L * 86_400_000L) }
    var costText by remember { mutableStateOf("0") }
    var alsoCreateExpense by remember { mutableStateOf(showPrices) }

    val applyDefaultDueDays: (HealthRecordType, Long) -> Unit = { type, baseMillis ->
        when (type) {
            HealthRecordType.EXAME_AIE, HealthRecordType.EXAME_MORMO -> {
                hasNextDue = true
                nextDueMillis = baseMillis + 60L * 86_400_000L
            }
            HealthRecordType.FERRAGEAMENTO -> {
                hasNextDue = true
                nextDueMillis = baseMillis + 35L * 86_400_000L
            }
            HealthRecordType.VACINA, HealthRecordType.VERMIFUGO -> {
                hasNextDue = true
                nextDueMillis = baseMillis + 180L * 86_400_000L
            }
            else -> hasNextDue = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Novo Registro Sanitário") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Animal", style = MaterialTheme.typography.titleSmall)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    horses.forEach { h ->
                        FilterChip(selected = selectedHorse.id == h.id, onClick = { selectedHorse = h }, label = { Text(h.name) })
                    }
                }
                Text("Tipo", style = MaterialTheme.typography.titleSmall)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HealthRecordType.entries.forEach { t ->
                        FilterChip(
                            selected = recordType == t,
                            onClick = {
                                recordType = t
                                applyDefaultDueDays(t, appliedDateMillis)
                            },
                            label = { Text(t.label) }
                        )
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Título * (ex: Exame AIE / Reforço)") }, singleLine = true)
                OutlinedTextField(value = product, onValueChange = { product = it }, label = { Text("Produto / Ferradura / Lab") }, singleLine = true)
                OutlinedTextField(value = batch, onValueChange = { batch = it }, label = { Text("Lote do Produto") }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = hasBatchExpiry, onCheckedChange = { hasBatchExpiry = it })
                    Text("Informar validade do lote", style = MaterialTheme.typography.bodySmall)
                }
                if (hasBatchExpiry) {
                    DatePickerField(
                        label = "Validade do Lote",
                        dateMillis = batchExpiryMillis,
                        onDateSelected = { batchExpiryMillis = it }
                    )
                }
                OutlinedTextField(value = invoiceRef, onValueChange = { invoiceRef = it }, label = { Text("Nota Fiscal / Documento") }, singleLine = true)
                OutlinedTextField(value = supplier, onValueChange = { supplier = it }, label = { Text("Fornecedor / Laboratório") }, singleLine = true)
                OutlinedTextField(value = dose, onValueChange = { dose = it }, label = { Text("Dose / Aprumos") }, singleLine = true)
                OutlinedTextField(value = professional, onValueChange = { professional = it }, label = { Text("Veterinário / Ferrador") }, singleLine = true)
                DatePickerField(
                    label = "Data da Aplicação / Coleta",
                    dateMillis = appliedDateMillis,
                    onDateSelected = { picked ->
                        appliedDateMillis = picked
                        applyDefaultDueDays(recordType, picked)
                    }
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = hasNextDue, onCheckedChange = { hasNextDue = it })
                    Text("Agendar próximo vencimento / reforço", style = MaterialTheme.typography.bodySmall)
                }
                if (hasNextDue) {
                    DatePickerField(
                        label = "Data do Próximo Vencimento",
                        dateMillis = nextDueMillis,
                        onDateSelected = { nextDueMillis = it }
                    )
                }
                if (showPrices) {
                    OutlinedTextField(value = costText, onValueChange = { costText = it }, label = { Text("Custo (R$)") }, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = alsoCreateExpense, onCheckedChange = { alsoCreateExpense = it })
                        Text("Lançar custo na ficha financeira do cavalo", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cost = costText.replace(",", ".").toDoubleOrNull() ?: 0.0
                    onSave(
                        HealthRecord(
                            horseId = selectedHorse.id,
                            horseName = selectedHorse.name,
                            recordType = recordType.name,
                            title = title.trim().ifBlank { recordType.label },
                            productOrDetail = product.trim(),
                            batch = batch.trim(),
                            batchExpiryMillis = if (hasBatchExpiry) batchExpiryMillis else null,
                            invoiceRef = invoiceRef.trim(),
                            supplier = supplier.trim(),
                            dose = dose.trim(),
                            professional = professional.trim(),
                            appliedDateMillis = appliedDateMillis,
                            nextDueDateMillis = if (hasNextDue) nextDueMillis else null,
                            cost = cost,
                            completed = true
                        ),
                        alsoCreateExpense
                    )
                }) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
fun AddFeedItemDialog(
    onDismiss: () -> Unit,
    onSave: (FeedItem) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(FeedCategory.RACAO) }
    var subType by remember { mutableStateOf("Manutenção") }
    var unit by remember { mutableStateOf("kg") }
    var qtyText by remember { mutableStateOf("100") }
    var minText by remember { mutableStateOf("40") }
    var priceText by remember { mutableStateOf("3.50") }
    var batchNumber by remember { mutableStateOf("") }
    var hasExpiry by remember { mutableStateOf(false) }
    var expiryDateMillis by remember { mutableLongStateOf(System.currentTimeMillis() + 90L * 86_400_000L) }
    var supplier by remember { mutableStateOf("") }
    var invoice by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cadastrar Insumo") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 430.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Marca / Nome do Insumo *") }, singleLine = true)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FeedCategory.entries.forEach { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat.label) })
                    }
                }
                OutlinedTextField(value = subType, onValueChange = { subType = it }, label = { Text("Linha / Subtipo (Atleta, Potro, etc.)") }, singleLine = true)
                OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Unidade (kg, saca, fardo, dose)") }, singleLine = true)
                OutlinedTextField(value = qtyText, onValueChange = { qtyText = it }, label = { Text("Saldo Inicial") }, singleLine = true)
                OutlinedTextField(value = minText, onValueChange = { minText = it }, label = { Text("Limite Mínimo para Alerta Push") }, singleLine = true)
                OutlinedTextField(value = priceText, onValueChange = { priceText = it }, label = { Text("Preço Médio Unitário (R$)") }, singleLine = true)
                OutlinedTextField(value = batchNumber, onValueChange = { batchNumber = it }, label = { Text("Número do Lote") }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = hasExpiry, onCheckedChange = { hasExpiry = it })
                    Text("Controlar data de validade", style = MaterialTheme.typography.bodySmall)
                }
                if (hasExpiry) {
                    DatePickerField(
                        label = "Data de Validade",
                        dateMillis = expiryDateMillis,
                        onDateSelected = { expiryDateMillis = it }
                    )
                }
                OutlinedTextField(value = supplier, onValueChange = { supplier = it }, label = { Text("Fornecedor") }, singleLine = true)
                OutlinedTextField(value = invoice, onValueChange = { invoice = it }, label = { Text("Nota Fiscal / Documento") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        FeedItem(
                            name = name.trim(),
                            category = category.name,
                            subType = subType.trim(),
                            unit = unit.trim().ifBlank { "kg" },
                            stockQty = qtyText.replace(",", ".").toDoubleOrNull() ?: 0.0,
                            minStockQty = minText.replace(",", ".").toDoubleOrNull() ?: 0.0,
                            avgUnitPrice = priceText.replace(",", ".").toDoubleOrNull() ?: 0.0,
                            lastSupplier = supplier.trim(),
                            lastInvoice = invoice.trim(),
                            batchNumber = batchNumber.trim(),
                            expiryDateMillis = if (hasExpiry) expiryDateMillis else null
                        )
                    )
                },
                enabled = name.trim().isNotEmpty()) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
fun FeedPurchaseDialog(
    item: FeedItem,
    showPrices: Boolean,
    onDismiss: () -> Unit,
    onSave: (Double, Double, String, String, String, Long?, Boolean) -> Unit
) {
    var qtyText by remember { mutableStateOf("200") }
    var unitPriceText by remember { mutableStateOf(item.avgUnitPrice.toString()) }
    var supplier by remember { mutableStateOf(item.lastSupplier) }
    var invoice by remember { mutableStateOf("") }
    var batchNumber by remember { mutableStateOf(item.batchNumber) }
    var hasExpiry by remember { mutableStateOf(item.expiryDateMillis != null) }
    var expiryMillis by remember {
        mutableLongStateOf(item.expiryDateMillis ?: (System.currentTimeMillis() + 90L * 86_400_000L))
    }
    var registerExpense by remember { mutableStateOf(showPrices) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Entrada de Estoque • ${item.name}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 430.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = qtyText, onValueChange = { qtyText = it }, label = { Text("Quantidade (${item.unit})") }, singleLine = true)
                OutlinedTextField(value = unitPriceText, onValueChange = { unitPriceText = it }, label = { Text("Preço Unitário Compra (R$/${item.unit})") }, singleLine = true)
                OutlinedTextField(value = supplier, onValueChange = { supplier = it }, label = { Text("Fornecedor") }, singleLine = true)
                OutlinedTextField(value = invoice, onValueChange = { invoice = it }, label = { Text("Nota Fiscal") }, singleLine = true)
                OutlinedTextField(value = batchNumber, onValueChange = { batchNumber = it }, label = { Text("Lote do Produto") }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = hasExpiry, onCheckedChange = { hasExpiry = it })
                    Text("Atualizar data de validade", style = MaterialTheme.typography.bodySmall)
                }
                if (hasExpiry) {
                    DatePickerField(
                        label = "Validade do Lote",
                        dateMillis = expiryMillis,
                        onDateSelected = { expiryMillis = it }
                    )
                }
                if (showPrices) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = registerExpense, onCheckedChange = { registerExpense = it })
                        Text("Lançar compra no Financeiro", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qty = qtyText.replace(",", ".").toDoubleOrNull() ?: 0.0
                    val price = unitPriceText.replace(",", ".").toDoubleOrNull() ?: 0.0
                    onSave(qty, price, supplier, invoice, batchNumber, if (hasExpiry) expiryMillis else null, registerExpense)
                },
                enabled = (qtyText.replace(",", ".").toDoubleOrNull() ?: 0.0) > 0.0) { Text("Confirmar Entrada") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
fun EditFeedThresholdDialog(
    item: FeedItem,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit
) {
    val initialText = remember(item.id, item.minStockQty) {
        if (item.minStockQty % 1.0 == 0.0) {
            item.minStockQty.toInt().toString()
        } else {
            "%.1f".format(item.minStockQty)
        }
    }
    var thresholdText by remember(item.id) { mutableStateOf(initialText) }
    val parsed = thresholdText.replace(",", ".").toDoubleOrNull()
    val isValid = parsed != null && parsed >= 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Limite de Alerta • ${item.name}", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Saldo atual: ${"%.1f".format(item.stockQty)} ${item.unit}. Você receberá uma notificação push sempre que o estoque ficar abaixo do limite definido.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = thresholdText,
                    onValueChange = { thresholdText = it },
                    label = { Text("Limite Mínimo (${item.unit})") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("feed_threshold_input")
                )
                Text("Atalhos rápidos (${item.unit}):", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(25, 50, 100, 200, 500).forEach { preset ->
                        FilterChip(
                            selected = parsed != null && parsed.toInt() == preset,
                            onClick = { thresholdText = preset.toString() },
                            label = { Text("$preset ${item.unit}") }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(parsed ?: 0.0) },
                enabled = isValid,
                modifier = Modifier.testTag("save_feed_threshold_btn")
            ) {
                Text("Salvar Limite")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun AddDietPlanDialog(
    horses: List<Horse>,
    feedItems: List<FeedItem>,
    onDismiss: () -> Unit,
    onSave: (DietPlan) -> Unit
) {
    var selectedHorse by remember { mutableStateOf(horses.first()) }
    var selectedFeed by remember { mutableStateOf(feedItems.first()) }
    var morning by remember { mutableStateOf("2.0") }
    var afternoon by remember { mutableStateOf("1.5") }
    var night by remember { mutableStateOf("2.0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Definir Dieta Individual") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Cavalo", style = MaterialTheme.typography.titleSmall)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    horses.forEach { h -> FilterChip(selected = selectedHorse.id == h.id, onClick = { selectedHorse = h }, label = { Text(h.name) }) }
                }
                Text("Insumo", style = MaterialTheme.typography.titleSmall)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    feedItems.forEach { f -> FilterChip(selected = selectedFeed.id == f.id, onClick = { selectedFeed = f }, label = { Text(f.name) }) }
                }
                OutlinedTextField(value = morning, onValueChange = { morning = it }, label = { Text("Trato Manhã (${selectedFeed.unit})") }, singleLine = true)
                OutlinedTextField(value = afternoon, onValueChange = { afternoon = it }, label = { Text("Trato Tarde (${selectedFeed.unit})") }, singleLine = true)
                OutlinedTextField(value = night, onValueChange = { night = it }, label = { Text("Trato Noite (${selectedFeed.unit})") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        DietPlan(
                            horseId = selectedHorse.id,
                            horseName = selectedHorse.name,
                            feedItemId = selectedFeed.id,
                            feedItemName = selectedFeed.name,
                            unit = selectedFeed.unit,
                            morningQty = morning.replace(",", ".").toDoubleOrNull() ?: 0.0,
                            afternoonQty = afternoon.replace(",", ".").toDoubleOrNull() ?: 0.0,
                            nightQty = night.replace(",", ".").toDoubleOrNull() ?: 0.0,
                            active = true
                        )
                    )
                }) { Text("Salvar Dieta") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
fun AddReproductionDialog(
    horses: List<Horse>,
    onDismiss: () -> Unit,
    onSave: (ReproductionRecord) -> Unit
) {
    val mares = remember(horses) { horses.filter { it.sex == HorseSex.EGUA.name }.ifEmpty { horses } }
    var selectedMare by remember { mutableStateOf(mares.first()) }
    var stallionName by remember { mutableStateOf("Imperador da Serra") }
    var eventType by remember { mutableStateOf(ReproductionEventType.ULTRASSOM) }
    var result by remember { mutableStateOf("Prenhez Positiva") }
    var vet by remember { mutableStateOf("Dra. Camila Borges") }
    var eventDateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var hasExpectedFoaling by remember { mutableStateOf(true) }
    var expectedFoalingMillis by remember { mutableLongStateOf(System.currentTimeMillis() + 335L * 86_400_000L) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Novo Evento Reprodutivo") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Matriz / Égua", style = MaterialTheme.typography.titleSmall)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    mares.forEach { m -> FilterChip(selected = selectedMare.id == m.id, onClick = { selectedMare = m }, label = { Text(m.name) }) }
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ReproductionEventType.entries.forEach { t ->
                        FilterChip(
                            selected = eventType == t,
                            onClick = {
                                eventType = t
                                hasExpectedFoaling = t == ReproductionEventType.INSEMINACAO || t == ReproductionEventType.TRANSFERENCIA_EMBRIAO || t == ReproductionEventType.ULTRASSOM
                            },
                            label = { Text(t.label) }
                        )
                    }
                }
                OutlinedTextField(value = stallionName, onValueChange = { stallionName = it }, label = { Text("Garanhão / Doador") }, singleLine = true)
                OutlinedTextField(value = result, onValueChange = { result = it }, label = { Text("Diagnóstico / Resultado") }, singleLine = true)
                OutlinedTextField(value = vet, onValueChange = { vet = it }, label = { Text("Veterinário") }, singleLine = true)
                DatePickerField(
                    label = "Data do Evento",
                    dateMillis = eventDateMillis,
                    onDateSelected = { picked ->
                        eventDateMillis = picked
                        expectedFoalingMillis = picked + 335L * 86_400_000L
                    }
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = hasExpectedFoaling, onCheckedChange = { hasExpectedFoaling = it })
                    Text("Definir previsão de parto", style = MaterialTheme.typography.bodySmall)
                }
                if (hasExpectedFoaling) {
                    DatePickerField(
                        label = "Previsão de Parto (335 dias)",
                        dateMillis = expectedFoalingMillis,
                        onDateSelected = { expectedFoalingMillis = it }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        ReproductionRecord(
                            mareId = selectedMare.id,
                            mareName = selectedMare.name,
                            stallionName = stallionName.trim(),
                            eventType = eventType.name,
                            eventDateMillis = eventDateMillis,
                            expectedFoalingMillis = if (hasExpectedFoaling) expectedFoalingMillis else null,
                            result = result.trim(),
                            veterinarian = vet.trim()
                        )
                    )
                }) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
fun AddTrainingDialog(
    horses: List<Horse>,
    showPrices: Boolean,
    onDismiss: () -> Unit,
    onSave: (TrainingRecord, Boolean) -> Unit
) {
    var selectedHorse by remember { mutableStateOf(horses.first()) }
    var kind by remember { mutableStateOf(TrainingKind.TREINO) }
    var modality by remember { mutableStateOf("Pista") }
    var intensity by remember { mutableStateOf("Moderada") }
    var duration by remember { mutableStateOf("45") }
    var eventName by remember { mutableStateOf("") }
    var placement by remember { mutableStateOf("") }
    var prize by remember { mutableStateOf("0") }
    var entryCost by remember { mutableStateOf("0") }
    var trainer by remember { mutableStateOf("Lucas Andrade") }
    var dateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var alsoCreateExpense by remember { mutableStateOf(showPrices) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Registrar Treino / Competição") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    horses.forEach { h -> FilterChip(selected = selectedHorse.id == h.id, onClick = { selectedHorse = h }, label = { Text(h.name) }) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TrainingKind.entries.forEach { k -> FilterChip(selected = kind == k, onClick = { kind = k }, label = { Text(k.label) }) }
                }
                DatePickerField(
                    label = "Data da Atividade / Prova",
                    dateMillis = dateMillis,
                    onDateSelected = { dateMillis = it }
                )
                OutlinedTextField(value = modality, onValueChange = { modality = it }, label = { Text("Modalidade (Pista, Redondel, Tambores...)") }, singleLine = true)
                OutlinedTextField(value = intensity, onValueChange = { intensity = it }, label = { Text("Intensidade (Leve, Moderada, Intensa)") }, singleLine = true)
                OutlinedTextField(value = duration, onValueChange = { duration = it }, label = { Text("Duração (min)") }, singleLine = true)
                if (kind == TrainingKind.COMPETICAO) {
                    OutlinedTextField(value = eventName, onValueChange = { eventName = it }, label = { Text("Nome da Prova / Copa") }, singleLine = true)
                    OutlinedTextField(value = placement, onValueChange = { placement = it }, label = { Text("Colocação / Marca") }, singleLine = true)
                    if (showPrices) {
                        OutlinedTextField(value = prize, onValueChange = { prize = it }, label = { Text("Premiação (R$)") }, singleLine = true)
                        OutlinedTextField(value = entryCost, onValueChange = { entryCost = it }, label = { Text("Inscrição + Frete (R$)") }, singleLine = true)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = alsoCreateExpense, onCheckedChange = { alsoCreateExpense = it })
                            Text("Lançar inscrição no Centro de Custo", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                OutlinedTextField(value = trainer, onValueChange = { trainer = it }, label = { Text("Treinador") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        TrainingRecord(
                            horseId = selectedHorse.id,
                            horseName = selectedHorse.name,
                            recordKind = kind.name,
                            modality = modality.trim().ifBlank { "Pista" },
                            intensity = intensity.trim(),
                            durationMinutes = duration.toLongOrNull() ?: 30L,
                            eventName = eventName.trim(),
                            placement = placement.trim(),
                            prizeAmount = prize.replace(",", ".").toDoubleOrNull() ?: 0.0,
                            entryCost = entryCost.replace(",", ".").toDoubleOrNull() ?: 0.0,
                            trainerName = trainer.trim(),
                            dateMillis = dateMillis
                        ),
                        alsoCreateExpense
                    )
                }) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
fun QuickFeedingDialog(
    diets: List<DietPlan>,
    userName: String,
    onDismiss: () -> Unit,
    onConfirmFeeding: (DietPlan, FeedingPeriod, String) -> Unit
) {
    val activeDiets = remember(diets) { diets.filter { it.active } }
    var selectedPeriod by remember { mutableStateOf(FeedingPeriod.MANHA) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Confirmar Trato Rápido") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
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

                val periodDiets = activeDiets.filter { d ->
                    when (selectedPeriod) {
                        FeedingPeriod.MANHA -> d.morningQty > 0
                        FeedingPeriod.TARDE -> d.afternoonQty > 0
                        FeedingPeriod.NOITE -> d.nightQty > 0
                    }
                }
                if (periodDiets.isEmpty()) {
                    Text(
                        "Nenhuma dieta configurada para o período da ${selectedPeriod.label}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    periodDiets.forEach { d ->
                        val qty = when (selectedPeriod) {
                            FeedingPeriod.MANHA -> d.morningQty
                            FeedingPeriod.TARDE -> d.afternoonQty
                            FeedingPeriod.NOITE -> d.nightQty
                        }
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(d.horseName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "$qty ${d.unit} • ${d.feedItemName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(
                                    onClick = {
                                        onConfirmFeeding(d, selectedPeriod, userName)
                                        onDismiss()
                                    }
                                ) {
                                    Text("Dar Baixa")
                                }
                            }
                        }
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

@Composable
fun AddMaintenanceTaskDialog(
    reportedBy: String,
    onDismiss: () -> Unit,
    onSave: (MaintenanceTask) -> Unit
) {
    val strings = LocalAppStrings.current
    var title by remember { mutableStateOf("") }
    var area by remember { mutableStateOf(MaintenanceArea.CERCA) }
    var priority by remember { mutableStateOf(MaintenancePriority.MEDIA) }
    var description by remember { mutableStateOf("") }
    var assignedTo by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.newMaintenanceBtn) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 430.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título da Demanda *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Área / Estrutura", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MaintenanceArea.entries.forEach { a ->
                        FilterChip(
                            selected = area == a,
                            onClick = { area = a },
                            label = { Text(strings.maintenanceAreaLabel(a)) }
                        )
                    }
                }
                Text("Prioridade", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MaintenancePriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(strings.maintenancePriorityLabel(p)) }
                        )
                    }
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Descrição / Local exato") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = assignedTo,
                    onValueChange = { assignedTo = it },
                    label = { Text("Responsável / Equipe") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        MaintenanceTask(
                            title = title.trim(),
                            area = area.name,
                            priority = priority.name,
                            status = MaintenanceStatus.ABERTO.name,
                            description = description.trim(),
                            reportedBy = reportedBy.ifBlank { "Equipe" },
                            assignedTo = assignedTo.trim()
                        )
                    )
                },
                enabled = title.trim().isNotEmpty()) { Text(strings.saveBtn) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancelBtn) }
        }
    )
}

@Composable
fun ReversalReasonDialog(
    title: String,
    itemSummary: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    var reason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = itemSummary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text(strings.reversalReasonLabel) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(reason.trim()) },
                enabled = reason.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert)
            ) { Text(strings.confirmReverse) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancelBtn) }
        }
    )
}

@Composable
fun AuditLogDialog(
    logs: List<AuditLogEntry>,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val sorted = remember(logs) { logs.sortedByDescending { it.eventDateMillis } }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text(strings.auditDialogTitle, fontWeight = FontWeight.Bold) },
        text = {
            if (sorted.isEmpty()) {
                Text(
                    text = strings.auditEmpty,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(sorted, key = { it.id }) { entry ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = entry.actionType,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = formatDateBr(entry.eventDateMillis),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(entry.entityLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(entry.summary, style = MaterialTheme.typography.bodySmall)
                                if (entry.reason.isNotBlank()) {
                                    Text(
                                        text = "Motivo: ${entry.reason}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AmberGold
                                    )
                                }
                                Text(
                                    text = "Por: ${entry.actorName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(strings.closeBtn) }
        }
    )
}
