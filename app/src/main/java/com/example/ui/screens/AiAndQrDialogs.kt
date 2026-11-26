package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.ai.AiTaskState
import com.example.ai.EquiAiAssistant
import com.example.ai.ParsedFieldAction
import com.example.ai.ReceiptAnalysisResult
import com.example.data.QrCodeHelper
import com.example.model.*
import com.example.ui.components.DateIsoPickerField
import com.example.ui.components.LiveCameraQrScanner
import com.example.ui.components.formatBrl
import com.example.ui.components.formatDateBr
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.SuccessEmerald
import java.io.File
import java.util.Locale

private fun decodeBitmapFromUri(context: Context, uri: Uri): Bitmap {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, _, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = true
        }
    } else {
        @Suppress("DEPRECATION")
        MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
    }
}

private fun createTempReceiptPhotoUri(context: Context): Uri {
    val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
    val photoFile = File(dir, "receipt_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
}

@Composable
fun AiFieldAssistantDialog(
    aiState: AiTaskState,
    canViewFinance: Boolean,
    horses: List<Horse>,
    initialTab: Int = if (canViewFinance) 0 else 1,
    onResetAiState: () -> Unit,
    onAnalyzeReceipt: (Bitmap) -> Unit,
    onApplyReceipt: (ReceiptAnalysisResult, Boolean, String?) -> Unit,
    onParseCommand: (String) -> Unit,
    onApplyActions: (List<ParsedFieldAction>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember(initialTab, canViewFinance) {
        mutableIntStateOf(if (canViewFinance) initialTab else 1)
    }
    var commandText by remember { mutableStateOf("") }
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pendingPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var speechError by remember { mutableStateOf<String?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingPhotoUri
        if (success && uri != null) {
            runCatching {
                val bmp = decodeBitmapFromUri(context, uri)
                capturedBitmap = bmp
                onAnalyzeReceipt(bmp)
            }.onFailure {
                speechError = "Não foi possível processar a foto capturada da nota."
            }
        }
    }

    val launchReceiptCamera = {
        speechError = null
        runCatching {
            val uri = createTempReceiptPhotoUri(context)
            pendingPhotoUri = uri
            cameraLauncher.launch(uri)
        }.onFailure {
            speechError = "Câmera indisponível neste dispositivo. Use 'Galeria' para enviar a nota."
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchReceiptCamera()
        } else {
            speechError = "Permissão de câmera negada. Use 'Galeria' para ler a nota fiscal."
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            speechError = null
            runCatching {
                val bmp = decodeBitmapFromUri(context, uri)
                capturedBitmap = bmp
                onAnalyzeReceipt(bmp)
            }.onFailure {
                speechError = "Não foi possível abrir a imagem selecionada."
            }
        }
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val matches = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull().orEmpty()
            if (spoken.isNotBlank()) {
                commandText = spoken
                onParseCommand(spoken)
            }
        }
    }

    AlertDialog(
        onDismissRequest = {
            onResetAiState()
            onDismiss()
        },
        icon = {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                if (selectedTab == 0 && canViewFinance) "Leitor de Nota / Recibo (OCR)" else "Assistente IA de Campo",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (canViewFinance) {
                        FilterChip(
                            selected = selectedTab == 0,
                            onClick = {
                                selectedTab = 0
                                onResetAiState()
                            },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Foto Nota (OCR)") },
                            modifier = Modifier.weight(1f).testTag("ai_tab_receipt")
                        )
                    }
                    FilterChip(
                        selected = selectedTab == 1,
                        onClick = {
                            selectedTab = 1
                            onResetAiState()
                        },
                        leadingIcon = { Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Voz / Texto") },
                        modifier = Modifier.weight(1f).testTag("ai_tab_command")
                    )
                }

                if (selectedTab == 0 && canViewFinance) {
                    Text(
                        "Capture ou envie a foto nítida da nota fiscal ou recibo. O OCR extrai valor, fornecedor, data e insumo para revisão.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    launchReceiptCamera()
                                } else {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("ai_receipt_camera_btn")
                        ) {
                            Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Câmera")
                        }
                        OutlinedButton(
                            onClick = {
                                galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.weight(1f).testTag("ai_receipt_gallery_btn")
                        ) {
                            Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Galeria")
                        }
                    }

                    capturedBitmap?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Foto da nota fiscal",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }
                } else {
                    Text(
                        "Dite por voz ou digite o que aconteceu na cocheira, pasto ou treino.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = commandText,
                        onValueChange = { commandText = it },
                        label = { Text("Ex: Apliquei vermífugo no Trovão e dei 2kg ração") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth().testTag("ai_command_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                speechError = null
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.forLanguageTag("pt-BR").toLanguageTag())
                                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Fale o lançamento do haras...")
                                }
                                runCatching {
                                    voiceLauncher.launch(intent)
                                }.onFailure {
                                    speechError = "Ditado por voz indisponível neste aparelho. Digite o texto acima."
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("ai_voice_btn")
                        ) {
                            Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Falar")
                        }
                        Button(
                            onClick = { onParseCommand(commandText.trim()) },
                            enabled = commandText.trim().length >= 4 && aiState !is AiTaskState.Loading,
                            modifier = Modifier.weight(1f).testTag("ai_parse_command_btn")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Interpretar")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val sampleHorse = horses.firstOrNull()?.name ?: "Trovão"
                        listOf(
                            "Vermífugo aplicado no $sampleHorse hoje",
                            "Dei 2kg de ração extra pro $sampleHorse",
                            "Cerca do piquete 2 quebrada urgente"
                        ).forEach { example ->
                            AssistChip(
                                onClick = { commandText = example },
                                label = { Text(example, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }
                }

                if (speechError != null) {
                    Text(speechError!!, style = MaterialTheme.typography.bodySmall, color = AmberGold)
                }

                when (aiState) {
                    is AiTaskState.Loading -> {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Lendo nota / interpretando...", style = MaterialTheme.typography.bodyMedium)
                        }
                    }

                    is AiTaskState.Error -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = aiState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    is AiTaskState.ReceiptSuccess -> {
                        val r = aiState.result
                        var editDesc by remember(r) { mutableStateOf(r.description) }
                        var editAmount by remember(r) { mutableStateOf(if (r.totalAmount > 0) r.totalAmount.toString() else "") }
                        var editSupplier by remember(r) { mutableStateOf(r.supplier) }
                        var editDateIso by remember(r) { mutableStateOf(r.receiptDateIso.ifBlank { EquiAiAssistant.todayIsoDate() }) }
                        var editCategory by remember(r) { mutableStateOf(FinancialCategory.fromRaw(r.category)) }
                        var selectedHorseId by remember(r, horses) {
                            mutableStateOf(
                                horses.firstOrNull {
                                    r.suggestedHorseName.isNotBlank() &&
                                        it.name.equals(r.suggestedHorseName.trim(), ignoreCase = true)
                                }?.id
                            )
                        }
                        var alsoStock by remember(r) { mutableStateOf(r.itemName.isNotBlank() && r.quantity > 0.0) }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(r.summary, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                OutlinedTextField(
                                    value = editDesc,
                                    onValueChange = { editDesc = it },
                                    label = { Text("Descrição *") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("ocr_description_input")
                                )
                                OutlinedTextField(
                                    value = editAmount,
                                    onValueChange = { editAmount = it },
                                    label = { Text("Valor Total (R$) *") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("ocr_amount_input")
                                )
                                OutlinedTextField(
                                    value = editSupplier,
                                    onValueChange = { editSupplier = it },
                                    label = { Text("Fornecedor / Agropecuária") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("ocr_supplier_input")
                                )
                                DateIsoPickerField(
                                    label = "Data da Nota / Recibo",
                                    isoDate = editDateIso,
                                    onIsoSelected = { editDateIso = it },
                                    modifier = Modifier.testTag("ocr_date_input")
                                )
                                Text("Categoria", style = MaterialTheme.typography.labelMedium)
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FinancialCategory.entries.forEach { cat ->
                                        FilterChip(
                                            selected = editCategory == cat,
                                            onClick = { editCategory = cat },
                                            label = { Text(cat.label) }
                                        )
                                    }
                                }
                                if (horses.isNotEmpty()) {
                                    Text("Vincular a Cavalo (opcional)", style = MaterialTheme.typography.labelMedium)
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        FilterChip(
                                            selected = selectedHorseId == null,
                                            onClick = { selectedHorseId = null },
                                            label = { Text("Custo Geral") }
                                        )
                                        horses.forEach { h ->
                                            FilterChip(
                                                selected = selectedHorseId == h.id,
                                                onClick = { selectedHorseId = if (selectedHorseId == h.id) null else h.id },
                                                label = { Text(h.name) }
                                            )
                                        }
                                    }
                                }
                                if (r.invoiceNumber.isNotBlank()) {
                                    Text(
                                        "Número da NF / Recibo: ${r.invoiceNumber}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (r.itemName.isNotBlank() && r.quantity > 0.0) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(checked = alsoStock, onCheckedChange = { alsoStock = it })
                                        Text(
                                            "Dar entrada de ${r.quantity} ${r.unit} (${r.itemName}) no estoque",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                                Button(
                                    onClick = {
                                        val finalAmt = editAmount.replace(",", ".").toDoubleOrNull() ?: r.totalAmount
                                        onApplyReceipt(
                                            r.copy(
                                                description = editDesc.trim(),
                                                totalAmount = finalAmt,
                                                supplier = editSupplier.trim(),
                                                receiptDateIso = editDateIso.trim(),
                                                category = editCategory.name
                                            ),
                                            alsoStock,
                                            selectedHorseId
                                        )
                                        onResetAiState()
                                        onDismiss()
                                    },
                                    enabled = editDesc.isNotBlank() && (editAmount.replace(",", ".").toDoubleOrNull() ?: 0.0) > 0.0,
                                    modifier = Modifier.fillMaxWidth().testTag("ai_apply_receipt_btn")
                                ) {
                                    Text("Confirmar Lançamento da Nota")
                                }
                            }
                        }
                    }

                    is AiTaskState.CommandSuccess -> {
                        if (aiState.actions.isEmpty()) {
                            Text("Nenhuma ação identificada. Tente detalhar o nome do cavalo ou tarefa.", style = MaterialTheme.typography.bodySmall)
                        } else {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        "${aiState.actions.size} ação(ões) identificada(s):",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    aiState.actions.forEach { act ->
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    "${act.kind.name} • ${act.horseName.ifBlank { "Geral" }}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(act.title, style = MaterialTheme.typography.titleSmall)
                                                if (act.detail.isNotBlank()) {
                                                    Text(act.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                                if (act.quantity > 0.0) {
                                                    Text("Qtd: ${act.quantity} ${act.unit} ${act.feedItemName}", style = MaterialTheme.typography.labelSmall)
                                                }
                                                if (act.amount > 0.0) {
                                                    Text("Valor: ${formatBrl(act.amount)}", style = MaterialTheme.typography.labelSmall, color = SuccessEmerald)
                                                }
                                            }
                                        }
                                    }
                                    Button(
                                        onClick = {
                                            onApplyActions(aiState.actions)
                                            onResetAiState()
                                            onDismiss()
                                        },
                                        modifier = Modifier.fillMaxWidth().testTag("ai_apply_actions_btn")
                                    ) {
                                        Text("Aplicar Lançamentos (${aiState.actions.size})")
                                    }
                                }
                            }
                        }
                    }

                    AiTaskState.Idle -> {}
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = {
                    onResetAiState()
                    onDismiss()
                }
            ) {
                Text("Fechar")
            }
        }
    )
}

@Composable
fun QrStallQuickLookupDialog(
    horses: List<Horse>,
    diets: List<DietPlan>,
    healthRecords: List<HealthRecord>,
    travelReadinessProvider: (String) -> TravelReadinessStatus,
    autoNavigateToProfile: Boolean = false,
    onQuickConfirmFeeding: (DietPlan, FeedingPeriod) -> Unit,
    onOpenFullHorse: (Horse) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var manualQuery by remember { mutableStateOf("") }
    var matchedHorse by remember { mutableStateOf<Horse?>(null) }
    var qrError by remember { mutableStateOf<String?>(null) }
    var autoJumpOnScan by remember(autoNavigateToProfile) { mutableStateOf(autoNavigateToProfile) }

    val handleDecodedPayload: (String, Boolean) -> Unit = { raw, autoJump ->
        val found = QrCodeHelper.findHorseByQrPayload(raw, horses)
        if (found != null) {
            qrError = null
            if (autoJump) {
                onOpenFullHorse(found)
                onDismiss()
            } else {
                matchedHorse = found
            }
        } else {
            qrError = "QR lido ($raw), mas nenhum cavalo encontrado nesta propriedade."
        }
    }

    val galQrLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val bmp = decodeBitmapFromUri(context, uri)
                val decoded = QrCodeHelper.decodeQrFromBitmap(bmp)
                if (decoded != null) handleDecodedPayload(decoded, autoJumpOnScan)
                else qrError = "Nenhum QR Code encontrado na imagem selecionada."
            }.onFailure {
                qrError = "Erro ao ler imagem da galeria."
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("Leitura de QR da Baia", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 500.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val horse = matchedHorse
                if (horse == null) {
                    LiveCameraQrScanner(
                        onQrDetected = { raw -> handleDecodedPayload(raw, autoJumpOnScan) }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Abrir ficha completa automaticamente",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = autoJumpOnScan,
                            onCheckedChange = { autoJumpOnScan = it },
                            modifier = Modifier.testTag("qr_auto_navigate_switch")
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            galQrLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.fillMaxWidth().testTag("qr_gallery_scan_btn")
                    ) {
                        Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ler QR de Imagem / Galeria")
                    }

                    OutlinedTextField(
                        value = manualQuery,
                        onValueChange = { manualQuery = it },
                        label = { Text("Buscar baia, cavalo, registro ou código QR") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("qr_manual_search_input")
                    )

                    if (qrError != null) {
                        Text(qrError!!, style = MaterialTheme.typography.bodySmall, color = CrimsonAlert)
                    }

                    val quickList = horses.filter {
                        manualQuery.isBlank() ||
                            it.name.contains(manualQuery, ignoreCase = true) ||
                            it.location.contains(manualQuery, ignoreCase = true) ||
                            it.registrationNumber.contains(manualQuery, ignoreCase = true) ||
                            it.id.equals(manualQuery.trim(), ignoreCase = true)
                    }.take(6)

                    quickList.forEach { h ->
                        Surface(
                            onClick = {
                                if (autoJumpOnScan) {
                                    onOpenFullHorse(h)
                                    onDismiss()
                                } else {
                                    matchedHorse = h
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth().testTag("qr_quick_horse_${h.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(h.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        h.location.ifBlank { "Sem baia" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                            }
                        }
                    }
                } else {
                    val travel = travelReadinessProvider(horse.id)
                    val horseDiets = diets.filter { it.horseId == horse.id && it.active }
                    val horseAlerts = healthRecords.filter { it.horseId == horse.id }.sortedByDescending { it.appliedDateMillis }.take(3)

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    horse.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                TextButton(onClick = { matchedHorse = null }) {
                                    Text("Trocar")
                                }
                            }
                            Text(
                                "${horse.location.ifBlank { "Sem baia" }} • ${HorseStatus.fromRaw(horse.status).label} • ${travel.summaryBadge}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    Text("Dieta & Trato Rápido", style = MaterialTheme.typography.titleSmall)
                    if (horseDiets.isEmpty()) {
                        Text("Nenhuma dieta ativa para este animal.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        horseDiets.forEach { d ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("${d.feedItemName} (${d.totalDailyQty} ${d.unit}/dia)", style = MaterialTheme.typography.titleSmall)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (d.morningQty > 0) {
                                            OutlinedButton(onClick = { onQuickConfirmFeeding(d, FeedingPeriod.MANHA) }, modifier = Modifier.weight(1f)) {
                                                Text("Manhã", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                        if (d.afternoonQty > 0) {
                                            OutlinedButton(onClick = { onQuickConfirmFeeding(d, FeedingPeriod.TARDE) }, modifier = Modifier.weight(1f)) {
                                                Text("Tarde", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                        if (d.nightQty > 0) {
                                            OutlinedButton(onClick = { onQuickConfirmFeeding(d, FeedingPeriod.NOITE) }, modifier = Modifier.weight(1f)) {
                                                Text("Noite", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Text("Resumo Sanitário / Remédios", style = MaterialTheme.typography.titleSmall)
                    if (horseAlerts.isEmpty()) {
                        Text("Nenhum procedimento sanitário registrado.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        horseAlerts.forEach { hr ->
                            val dueStr = hr.nextDueDateMillis?.let { " • Próx: ${formatDateBr(it)}" } ?: ""
                            Text(
                                "• ${hr.title}${if (hr.dose.isNotBlank()) " (${hr.dose})" else ""}$dueStr",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Button(
                        onClick = {
                            onOpenFullHorse(horse)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth().testTag("qr_open_full_horse_btn")
                    ) {
                        Text("Abrir Ficha & Resumo de Saúde")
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
