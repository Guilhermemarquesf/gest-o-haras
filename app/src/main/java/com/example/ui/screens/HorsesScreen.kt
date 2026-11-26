package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.QrCodeHelper
import com.example.model.*
import com.example.ui.components.DateIsoPickerField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PedigreeTreeCard
import com.example.ui.components.formatBrl
import com.example.ui.components.formatDateBr
import com.example.ui.components.formatIsoToBrWithAge
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.*

@Composable
fun HorsesScreen(
    orgId: String,
    orgName: String,
    horses: List<Horse>,
    clients: List<BoardingClient>,
    healthRecords: List<HealthRecord>,
    trainingRecords: List<TrainingRecord>,
    diets: List<DietPlan>,
    feedLogs: List<FeedLog>,
    horseMovements: List<HorseMovement>,
    role: AppRole,
    initialSelectedHorseId: String? = null,
    onConsumeInitialHorse: () -> Unit = {},
    costBreakdownProvider: (String) -> HorseCostBreakdown,
    travelReadinessProvider: (String) -> TravelReadinessStatus,
    onAddHorse: (Horse) -> Unit,
    onRecordMovement: (Horse, HorseMovementType, String, HorseStatus, String) -> Unit,
    onUpdatePhoto: (horseId: String, photoUri: String) -> Unit,
    onOpenQrScanner: () -> Unit,
    onExportCsv: () -> Unit
) {
    val strings = LocalAppStrings.current
    var selectedHorseId by remember(orgId) { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<HorseCategory?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    LaunchedEffect(initialSelectedHorseId) {
        if (!initialSelectedHorseId.isNullOrBlank()) {
            selectedHorseId = initialSelectedHorseId
            onConsumeInitialHorse()
        }
    }

    val selectedHorse = horses.firstOrNull { it.id == selectedHorseId }

    if (selectedHorse != null) {
        BackHandler { selectedHorseId = null }
        HorseDetailScreen(
            orgId = orgId,
            orgName = orgName,
            horse = selectedHorse,
            role = role,
            costBreakdown = costBreakdownProvider(selectedHorse.id),
            travelStatus = travelReadinessProvider(selectedHorse.id),
            healthRecords = healthRecords.filter { it.horseId == selectedHorse.id },
            trainingRecords = trainingRecords.filter { it.horseId == selectedHorse.id },
            diets = diets,
            feedLogs = feedLogs,
            movements = horseMovements
                .filter { it.horseId == selectedHorse.id }
                .sortedByDescending { it.movementDateMillis },
            onBack = { selectedHorseId = null },
            onRecordMovement = { type, loc, st, reason ->
                onRecordMovement(selectedHorse, type, loc, st, reason)
            },
            onUpdatePhoto = { uri -> onUpdatePhoto(selectedHorse.id, uri) }
        )
        return
    }

    val filteredHorses = remember(horses, searchQuery, selectedCategory) {
        horses.filter { h ->
            val matchQuery = searchQuery.isBlank() ||
                h.name.contains(searchQuery, ignoreCase = true) ||
                h.location.contains(searchQuery, ignoreCase = true) ||
                h.registrationNumber.contains(searchQuery, ignoreCase = true)
            val matchCat = selectedCategory == null || h.category == selectedCategory!!.name
            matchQuery && matchCat
        }.sortedBy { it.name }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            if (role != AppRole.TRATADOR) {
                ExtendedFloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_horse_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = strings.newHorseBtn)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.newHorseBtn, fontWeight = FontWeight.Bold)
                }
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(strings.searchHorseHint) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("horse_search_input")
                    )
                    FilledTonalIconButton(
                        onClick = onOpenQrScanner,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("open_qr_scanner_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCodeScanner,
                            contentDescription = "Ler QR da Baia",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    FilledTonalIconButton(
                        onClick = onExportCsv,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("export_horses_csv_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FileDownload,
                            contentDescription = strings.exportCsvBtn,
                            tint = MaterialTheme.colorScheme.primary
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
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("${strings.allFilter} (${horses.size})") }
                    )
                    HorseCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
            }

            if (filteredHorses.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Pets,
                        title = "Nenhum cavalo encontrado",
                        description = "Cadastre seu plantel com registro, microchip, localização em baias e genealogia.",
                        actionLabel = if (role != AppRole.TRATADOR) "Cadastrar Cavalo" else null,
                        onAction = { showAddDialog = true }
                    )
                }
            } else {
                items(filteredHorses, key = { it.id }) { horse ->
                    val breakdown = if (role == AppRole.ADMIN) costBreakdownProvider(horse.id) else null
                    val travel = travelReadinessProvider(horse.id)
                    HorseCard(
                        horse = horse,
                        totalCost = breakdown?.totalCost,
                        netBalance = breakdown?.netBalance,
                        travelStatus = travel,
                        onClick = { selectedHorseId = horse.id }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }

    if (showAddDialog) {
        AddHorseDialog(
            clients = clients,
            onDismiss = { showAddDialog = false },
            onSave = { newHorse ->
                onAddHorse(newHorse)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun HorseCard(
    horse: Horse,
    totalCost: Double?,
    netBalance: Double?,
    travelStatus: TravelReadinessStatus,
    onClick: () -> Unit
) {
    val status = HorseStatus.fromRaw(horse.status)
    val statusColor = when (status) {
        HorseStatus.ATIVO -> SuccessEmerald
        HorseStatus.TRATAMENTO -> CrimsonAlert
        HorseStatus.DESCANSO -> AmberGold
        HorseStatus.INATIVO -> TextMuted
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("horse_card_${horse.id}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!horse.photoUri.isNullOrBlank()) {
                AsyncImage(
                    model = horse.photoUri,
                    contentDescription = horse.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.img_horse_placeholder),
                    contentDescription = horse.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = horse.name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        color = statusColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = status.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(
                    text = "${horse.breed} • ${HorseSex.fromRaw(horse.sex).label} • ${horse.coat}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = horse.location.ifBlank { "Sem baia" },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    val gtaFg = when (travelStatus.state) {
                        TravelState.PRONTO -> SuccessEmerald
                        TravelState.ATENCAO -> AmberGold
                        TravelState.BLOQUEADO -> CrimsonAlert
                    }
                    Surface(color = gtaFg.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
                        Text(
                            text = travelStatus.summaryBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = gtaFg,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    if (totalCost != null && netBalance != null) {
                        Text(
                            text = if (netBalance >= 0) "+${formatBrl(netBalance)}" else formatBrl(netBalance),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (netBalance >= 0) SuccessEmerald else CrimsonAlert,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HorseDetailScreen(
    orgId: String,
    orgName: String,
    horse: Horse,
    role: AppRole,
    costBreakdown: HorseCostBreakdown,
    travelStatus: TravelReadinessStatus,
    healthRecords: List<HealthRecord>,
    trainingRecords: List<TrainingRecord>,
    diets: List<DietPlan>,
    feedLogs: List<FeedLog>,
    movements: List<HorseMovement>,
    onBack: () -> Unit,
    onRecordMovement: (HorseMovementType, String, HorseStatus, String) -> Unit,
    onUpdatePhoto: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var showEditLocationDialog by remember { mutableStateOf(false) }
    var showStatementDialog by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            onUpdatePhoto(uri.toString())
        }
    }

    val tabs = remember(role, strings.language) {
        if (role == AppRole.ADMIN) {
            listOf(strings.tabDossier, strings.tabPedigree, strings.tabCostCenter, strings.tabHealthTraining)
        } else {
            listOf(strings.tabDossier, strings.tabPedigree, strings.tabHealthTraining)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header bar
        Surface(color = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("horse_detail_back")) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Voltar",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(horse.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "${horse.registrationNumber.ifBlank { "Sem registro" }} • ${horse.location}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (role == AppRole.ADMIN) {
                        IconButton(
                            onClick = { showStatementDialog = true },
                            modifier = Modifier.testTag("horse_statement_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ReceiptLong,
                                contentDescription = "Extrato do Animal",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(onClick = {
                        photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Icon(
                            Icons.Rounded.AddAPhoto,
                            contentDescription = "Alterar foto",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            }
        }

        ScrollableTabRow(
            selectedTabIndex = selectedTab.coerceAtMost(tabs.lastIndex),
            edgePadding = 12.dp
        ) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(title) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val activeTabTitle = tabs.getOrElse(selectedTab) { strings.tabDossier }
            when (activeTabTitle) {
                strings.tabDossier -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                                .clip(RoundedCornerShape(20.dp))
                        ) {
                            if (!horse.photoUri.isNullOrBlank()) {
                                AsyncImage(
                                    model = horse.photoUri,
                                    contentDescription = horse.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Image(
                                    painter = painterResource(id = R.drawable.img_horse_placeholder),
                                    contentDescription = horse.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                    item {
                        TravelReadinessCard(travelStatus = travelStatus)
                    }
                    item {
                        HorseHealthSummaryCard(
                            healthRecords = healthRecords,
                            onViewFullHistory = {
                                val healthIdx = tabs.indexOf(strings.tabHealthTraining)
                                if (healthIdx >= 0) selectedTab = healthIdx
                            }
                        )
                    }
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Dados Zootécnicos & Baia", style = MaterialTheme.typography.titleLarge)
                                    TextButton(
                                        onClick = { showEditLocationDialog = true },
                                        modifier = Modifier.testTag("move_horse_button")
                                    ) {
                                        Icon(Icons.Rounded.EditLocationAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(strings.moveStallBtn)
                                    }
                                }
                                DetailRow("Raça / Pelagem", "${horse.breed} • ${horse.coat}")
                                DetailRow("Sexo / Categoria", "${HorseSex.fromRaw(horse.sex).label} • ${HorseCategory.fromRaw(horse.category).label}")
                                DetailRow("Nascimento", formatIsoToBrWithAge(horse.birthDate))
                                DetailRow("Registro", horse.registrationNumber.ifBlank { "—" })
                                DetailRow("Microchip", horse.microchip.ifBlank { "—" })
                                DetailRow("Localização Atual", horse.location.ifBlank { "—" })
                                DetailRow("Status", HorseStatus.fromRaw(horse.status).label)
                                if (!horse.clientName.isNullOrBlank()) {
                                    DetailRow("Proprietário (CTE)", horse.clientName)
                                }
                                if (horse.notes.isNotBlank()) {
                                    DetailRow("Observações", horse.notes)
                                }
                            }
                        }
                    }
                    item {
                        val qrPayload = remember(orgId, horse.id) {
                            QrCodeHelper.buildHorseQrPayload(orgId, horse.id)
                        }
                        val qrBitmap = remember(qrPayload) {
                            QrCodeHelper.generateQrBitmap(qrPayload, 320)
                        }
                        val horseDietSummary = remember(diets, horse.id) {
                            diets.filter { it.horseId == horse.id && it.active }
                                .joinToString(", ") { "${it.feedItemName} ${it.totalDailyQty}${it.unit}" }
                        }
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White
                                ) {
                                    Image(
                                        bitmap = qrBitmap.asImageBitmap(),
                                        contentDescription = "QR Code da baia de ${horse.name}",
                                        modifier = Modifier
                                            .size(88.dp)
                                            .padding(6.dp)
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Etiqueta QR da Baia",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Cole na porta da baia para abrir dieta, remédios e trato com 1 leitura.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    FilledTonalButton(
                                        onClick = {
                                            QrCodeHelper.shareHorseQrLabel(
                                                context = context,
                                                orgName = orgName,
                                                orgId = orgId,
                                                horse = horse,
                                                dietSummary = horseDietSummary
                                            )
                                        },
                                        modifier = Modifier.testTag("share_horse_qr_label")
                                    ) {
                                        Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Imprimir / Enviar Etiqueta")
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(strings.movementHistoryTitle, style = MaterialTheme.typography.titleLarge)
                                    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(8.dp)) {
                                        Text(
                                            text = "${movements.size}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (movements.isEmpty()) {
                                    Text(
                                        text = strings.noMovementYet,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    movements.forEach { mov ->
                                        val mType = HorseMovementType.fromRaw(mov.movementType)
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = strings.movementTypeLabel(mType),
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Text(
                                                        text = formatDateBr(mov.movementDateMillis),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Text(
                                                    text = buildString {
                                                        if (mov.fromLocation.isNotBlank()) {
                                                            append("${mov.fromLocation} → ")
                                                        }
                                                        append(mov.toLocation.ifBlank { "—" })
                                                        if (mov.statusLabel.isNotBlank()) {
                                                            append(" (${mov.statusLabel})")
                                                        }
                                                    },
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                if (mov.reason.isNotBlank()) {
                                                    Text(
                                                        text = mov.reason,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Text(
                                                    text = "Resp.: ${mov.responsibleName}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.secondary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                strings.tabPedigree -> {
                    item { PedigreeTreeCard(horse = horse) }
                }

                strings.tabCostCenter -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = ObsidianBlack,
                            contentColor = Color.White,
                            border = androidx.compose.foundation.BorderStroke(1.dp, SolarYellow.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Balanço Financeiro (Custo vs. Retorno)", style = MaterialTheme.typography.titleSmall, color = SolarYellow)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    Column {
                                        Text("Saldo Líquido do Animal", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f))
                                        Text(
                                            text = formatBrl(costBreakdown.netBalance),
                                            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                                            color = if (costBreakdown.netBalance >= 0) SuccessEmerald else SolarYellow
                                        )
                                    }
                                    FilledTonalButton(
                                        onClick = { showStatementDialog = true },
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Extrato")
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Total Gasto", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f))
                                        Text(formatBrl(costBreakdown.totalCost), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Retorno / Receitas", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f))
                                        Text(formatBrl(costBreakdown.totalRevenue), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = SolarYellow)
                                    }
                                }
                                Text(
                                    "Este animal já custou ${formatBrl(costBreakdown.totalCost)} e gerou ${formatBrl(costBreakdown.totalRevenue)}.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.84f)
                                )
                            }
                        }
                    }
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Composição de Custos", style = MaterialTheme.typography.titleLarge)
                                DetailRow("Ração & Suplementos", formatBrl(costBreakdown.feedCost))
                                DetailRow("Veterinário & Exames", formatBrl(costBreakdown.vetCost))
                                DetailRow("Ferrageamento & Casco", formatBrl(costBreakdown.farrierCost))
                                DetailRow("Provas & Fretes", formatBrl(costBreakdown.trainingAndCompetitionCost))
                                DetailRow("Outros Rateios", formatBrl(costBreakdown.otherCost))
                            }
                        }
                    }
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Retorno / Receitas Vinculadas", style = MaterialTheme.typography.titleLarge)
                                DetailRow("Pensão / Mensalidade CTE", formatBrl(costBreakdown.boardingAndFeeRevenue))
                                DetailRow("Premiações / Provas", formatBrl(costBreakdown.prizeAndBreedingRevenue))
                                DetailRow("Coberturas / Venda / Outros", formatBrl(costBreakdown.otherRevenue))
                            }
                        }
                    }
                    items(costBreakdown.allEntries, key = { it.id }) { entry ->
                        val isExpense = entry.entryType == FinancialEntryType.DESPESA.name
                        val share = if (isExpense) entry.amountForHorse(horse.id) else entry.revenueForHorse(horse.id)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (entry.reversed) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(entry.description, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f, fill = false))
                                        if (entry.reversed) {
                                            Surface(color = CrimsonContainer, shape = RoundedCornerShape(6.dp)) {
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
                                        "${FinancialCategory.fromRaw(entry.category).label} • ${formatDateBr(entry.dateMillis)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = if (entry.reversed) formatBrl(0.0) else ((if (isExpense) "- " else "+ ") + formatBrl(share)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when {
                                        entry.reversed -> MaterialTheme.colorScheme.onSurfaceVariant
                                        isExpense -> CrimsonAlert
                                        else -> SuccessEmerald
                                    },
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                strings.tabHealthTraining -> {
                    item { Text("Histórico Sanitário & Ferrageamento", style = MaterialTheme.typography.titleLarge) }
                    if (healthRecords.isEmpty()) {
                        item { Text("Nenhum registro sanitário para este animal.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        items(healthRecords, key = { it.id }) { rec ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 1.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(rec.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${HealthRecordType.fromRaw(rec.recordType).label} • Aplicado: ${formatDateBr(rec.appliedDateMillis)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (rec.batch.isNotBlank() || rec.invoiceRef.isNotBlank()) {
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
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SaddleLeather
                                        )
                                    }
                                    if (rec.nextDueDateMillis != null) {
                                        Text(
                                            "Próximo vencimento: ${formatDateBr(rec.nextDueDateMillis)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = AmberGold
                                        )
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Treinos & Competições", style = MaterialTheme.typography.titleLarge)
                    }
                    if (trainingRecords.isEmpty()) {
                        item { Text("Nenhum treino ou prova registrado.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        items(trainingRecords, key = { it.id }) { tr ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 1.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        if (tr.eventName.isNotBlank()) "${tr.eventName} (${tr.placement})" else "${tr.modality} • ${tr.durationMinutes} min",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        "${TrainingKind.fromRaw(tr.recordKind).label} • ${formatDateBr(tr.dateMillis)} • ${tr.trainerName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showStatementDialog) {
        HorseOwnerStatementDialog(
            orgName = orgName,
            horse = horse,
            costBreakdown = costBreakdown,
            travelStatus = travelStatus,
            healthRecords = healthRecords,
            diets = diets,
            feedLogs = feedLogs,
            onDismiss = { showStatementDialog = false }
        )
    }

    if (showEditLocationDialog) {
        var movementType by remember { mutableStateOf(HorseMovementType.BAIA_PIQUETE) }
        var newLoc by remember { mutableStateOf(horse.location) }
        var newStatus by remember { mutableStateOf(HorseStatus.fromRaw(horse.status)) }
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showEditLocationDialog = false },
            title = { Text(strings.moveStallBtn) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 430.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Tipo de Movimentação", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HorseMovementType.entries.forEach { t ->
                            FilterChip(
                                selected = movementType == t,
                                onClick = {
                                    movementType = t
                                    if (t == HorseMovementType.VENDA || t == HorseMovementType.SAIDA) {
                                        newStatus = HorseStatus.INATIVO
                                    } else if (t == HorseMovementType.ENTRADA) {
                                        newStatus = HorseStatus.ATIVO
                                    }
                                },
                                label = { Text(strings.movementTypeLabel(t)) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = newLoc,
                        onValueChange = { newLoc = it },
                        label = { Text("Destino (Baia / Piquete / Haras)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Motivo / Observação") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Status do Animal", style = MaterialTheme.typography.titleSmall)
                    HorseStatus.entries.forEach { st ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            RadioButton(selected = newStatus == st, onClick = { newStatus = st })
                            Text(st.label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRecordMovement(movementType, newLoc, newStatus, reason)
                        showEditLocationDialog = false
                    }
                ) { Text(strings.saveBtn) }
            },
            dismissButton = {
                TextButton(onClick = { showEditLocationDialog = false }) { Text(strings.cancelBtn) }
            }
        )
    }
}

@Composable
private fun TravelReadinessCard(travelStatus: TravelReadinessStatus) {
    val fg = when (travelStatus.state) {
        TravelState.PRONTO -> SuccessEmerald
        TravelState.ATENCAO -> AmberGold
        TravelState.BLOQUEADO -> CrimsonAlert
    }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = fg)
                    Text("Checklist Pronto para Viajar / GTA", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Surface(color = fg.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = travelStatus.summaryBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = fg,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            travelStatus.checks.forEach { item ->
                val itemColor = when {
                    !item.isOk -> CrimsonAlert
                    item.isWarning -> AmberGold
                    else -> SuccessEmerald
                }
                val itemIcon = when {
                    !item.isOk -> Icons.Rounded.Cancel
                    item.isWarning -> Icons.Rounded.WarningAmber
                    else -> Icons.Rounded.CheckCircle
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(itemIcon, contentDescription = null, tint = itemColor, modifier = Modifier.size(18.dp))
                        Text(item.label, style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(
                        text = item.detail,
                        style = MaterialTheme.typography.labelSmall,
                        color = itemColor,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun HorseHealthSummaryCard(
    healthRecords: List<HealthRecord>,
    onViewFullHistory: () -> Unit
) {
    val now = System.currentTimeMillis()
    val sorted = remember(healthRecords) {
        healthRecords.sortedByDescending { it.appliedDateMillis }
    }
    val overdueCount = remember(healthRecords, now) {
        healthRecords.count { it.nextDueDateMillis != null && it.nextDueDateMillis < now }
    }
    val upcomingCount = remember(healthRecords, now) {
        val thirtyDays = 30L * 86_400_000L
        healthRecords.count {
            it.nextDueDateMillis != null && it.nextDueDateMillis >= now && it.nextDueDateMillis <= now + thirtyDays
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("horse_health_summary_card")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        Icons.Rounded.MedicalServices,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "Resumo de Saúde & Procedimentos",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                TextButton(
                    onClick = onViewFullHistory,
                    modifier = Modifier.testTag("view_full_health_history_btn")
                ) {
                    Text("Histórico")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("Registros", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${sorted.size}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
                Surface(
                    color = if (overdueCount > 0) CrimsonContainer else SuccessEmerald.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("Vencidos", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "$overdueCount",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (overdueCount > 0) CrimsonAlert else SuccessEmerald
                        )
                    }
                }
                Surface(
                    color = if (upcomingCount > 0) AmberContainer else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("Próx. 30 dias", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "$upcomingCount",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (upcomingCount > 0) AmberGold else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (sorted.isEmpty()) {
                Text(
                    "Nenhum procedimento sanitário lançado ainda para este animal.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                sorted.take(3).forEach { rec ->
                    val isExpired = rec.nextDueDateMillis != null && rec.nextDueDateMillis < now
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = rec.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${HealthRecordType.fromRaw(rec.recordType).label} • ${formatDateBr(rec.appliedDateMillis)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        rec.nextDueDateMillis?.let { due ->
                            Text(
                                text = if (isExpired) "Venceu ${formatDateBr(due)}" else "Próx. ${formatDateBr(due)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isExpired) CrimsonAlert else AmberGold,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun AddHorseDialog(
    clients: List<BoardingClient>,
    onDismiss: () -> Unit,
    onSave: (Horse) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var reg by remember { mutableStateOf("") }
    var chip by remember { mutableStateOf("") }
    var breed by remember { mutableStateOf("Mangalarga Marchador") }
    var coat by remember { mutableStateOf("Castanha") }
    var birthDate by remember { mutableStateOf("2022-01-15") }
    var location by remember { mutableStateOf("Baia 02") }
    var sex by remember { mutableStateOf(HorseSex.GARANHAO) }
    var category by remember { mutableStateOf(HorseCategory.PISTA) }
    var sire by remember { mutableStateOf("") }
    var dam by remember { mutableStateOf("") }
    var selectedClient by remember { mutableStateOf<BoardingClient?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cadastrar Animal no Plantel") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome do Cavalo *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("horse_name_input")
                )
                OutlinedTextField(
                    value = reg,
                    onValueChange = { reg = it },
                    label = { Text("Registro (ABCCMM / ABQM)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = chip,
                    onValueChange = { chip = it },
                    label = { Text("Microchip") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = breed,
                    onValueChange = { breed = it },
                    label = { Text("Raça") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("horse_breed_input")
                )
                OutlinedTextField(
                    value = coat,
                    onValueChange = { coat = it },
                    label = { Text("Pelagem") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                DateIsoPickerField(
                    label = "Data de Nascimento",
                    isoDate = birthDate,
                    onIsoSelected = { birthDate = it },
                    modifier = Modifier.testTag("horse_birthdate_input")
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Baia / Piquete / Pasto") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Sexo", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HorseSex.entries.forEach { s ->
                        FilterChip(selected = sex == s, onClick = { sex = s }, label = { Text(s.label) })
                    }
                }

                Text("Categoria", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HorseCategory.entries.forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.label) })
                    }
                }

                if (category == HorseCategory.PENSIONISTA && clients.isNotEmpty()) {
                    Text("Proprietário Pensionista", style = MaterialTheme.typography.titleSmall)
                    clients.forEach { cl ->
                        FilterChip(
                            selected = selectedClient?.id == cl.id,
                            onClick = { selectedClient = if (selectedClient?.id == cl.id) null else cl },
                            label = { Text(cl.name) }
                        )
                    }
                }

                OutlinedTextField(value = sire, onValueChange = { sire = it }, label = { Text("Pai (Genealogia)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = dam, onValueChange = { dam = it }, label = { Text("Mãe (Genealogia)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        Horse(
                            name = name.trim(),
                            registrationNumber = reg.trim(),
                            microchip = chip.trim(),
                            coat = coat.trim(),
                            sex = sex.name,
                            birthDate = birthDate.trim(),
                            breed = breed.trim(),
                            category = category.name,
                            location = location.trim(),
                            status = HorseStatus.ATIVO.name,
                            sireName = sire.trim(),
                            damName = dam.trim(),
                            clientId = selectedClient?.id,
                            clientName = selectedClient?.name
                        )
                    )
                },
                enabled = name.trim().isNotEmpty(),
                modifier = Modifier.testTag("save_horse_button")
            ) { Text("Salvar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
