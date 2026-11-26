package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.AuthScreen
import com.example.auth.signOutFromApp
import com.example.data.CsvExportHelper
import com.example.data.EquiRepository
import com.example.data.ExportReportKind
import com.example.data.FeedStockNotificationHelper
import com.example.data.NetworkConnectivityObserver
import com.example.model.AppRole
import com.example.model.OrgType
import com.example.model.PendingSyncItem
import com.example.model.UiState
import com.example.ui.components.ExportReportDialog
import com.example.ui.components.RoleBadge
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.screens.*
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.OnAmberContainer
import com.example.ui.theme.SolarYellow
import com.example.ui.theme.SuccessEmerald
import com.example.ui.viewmodel.EquiViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private enum class MainTab(val icon: ImageVector) {
    DASHBOARD(Icons.Rounded.Dashboard),
    PLANTEL(Icons.Rounded.Pets),
    TRATO(Icons.Rounded.Inventory2),
    FINANCEIRO(Icons.Rounded.AccountBalanceWallet),
    MAIS(Icons.Rounded.Menu);

    fun label(strings: AppStrings, role: AppRole): String = when (this) {
        DASHBOARD -> strings.navDashboard
        PLANTEL -> strings.navHerd
        TRATO -> if (role == AppRole.TRATADOR) strings.navStable else strings.navFeed
        FINANCEIRO -> strings.navFinance
        MAIS -> strings.navMore
    }
}

@Composable
fun AppContent(
    isDarkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    appLanguage: AppLanguage,
    onChangeLanguage: (AppLanguage) -> Unit
) {
    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }
    var pendingInviteCode by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onPendingInviteCode = { code -> pendingInviteCode = code },
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            EquiAuthenticatedShell(
                currentUserId = user.uid,
                userName = user.displayName ?: "Gestor",
                userEmail = user.email ?: "",
                isDarkMode = isDarkMode,
                onToggleDarkMode = onToggleDarkMode,
                appLanguage = appLanguage,
                onChangeLanguage = onChangeLanguage,
                pendingInviteCode = pendingInviteCode,
                onConsumePendingInvite = { pendingInviteCode = null }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EquiAuthenticatedShell(
    currentUserId: String,
    userName: String,
    userEmail: String,
    isDarkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    appLanguage: AppLanguage,
    onChangeLanguage: (AppLanguage) -> Unit,
    pendingInviteCode: String?,
    onConsumePendingInvite: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: EquiViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val connectivity = NetworkConnectivityObserver(app)
                EquiViewModel(
                    repository = EquiRepository(app),
                    currentUserId = currentUserId,
                    isOnlineProvider = { connectivity.isCurrentlyOnline() }
                )
            }
        }
    )

    LaunchedEffect(pendingInviteCode) {
        val code = pendingInviteCode?.trim()
        if (!code.isNullOrEmpty()) {
            viewModel.redeemInviteCode(code)
            onConsumePendingInvite()
        }
    }

    val orgsState by viewModel.organizationsState.collectAsStateWithLifecycle()
    val activeOrg by viewModel.activeOrg.collectAsStateWithLifecycle()
    val effectiveRole by viewModel.effectiveRole.collectAsStateWithLifecycle()
    val previewRoleOverride by viewModel.previewRoleOverride.collectAsStateWithLifecycle()
    val isMutating by viewModel.isMutating.collectAsStateWithLifecycle()
    val generatedInviteCode by viewModel.generatedInviteCode.collectAsStateWithLifecycle()

    val members by viewModel.members.collectAsStateWithLifecycle()
    val horses by viewModel.horses.collectAsStateWithLifecycle()
    val healthRecords by viewModel.healthRecords.collectAsStateWithLifecycle()
    val feedItems by viewModel.feedItems.collectAsStateWithLifecycle()
    val diets by viewModel.diets.collectAsStateWithLifecycle()
    val feedLogs by viewModel.feedLogs.collectAsStateWithLifecycle()
    val reproductionRecords by viewModel.reproductionRecords.collectAsStateWithLifecycle()
    val trainingRecords by viewModel.trainingRecords.collectAsStateWithLifecycle()
    val incidents by viewModel.incidents.collectAsStateWithLifecycle()
    val horseMovements by viewModel.horseMovements.collectAsStateWithLifecycle()
    val maintenanceTasks by viewModel.maintenanceTasks.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val financialEntries by viewModel.financialEntries.collectAsStateWithLifecycle()
    val boardingClients by viewModel.boardingClients.collectAsStateWithLifecycle()
    val dashboardSummary by viewModel.dashboardSummary.collectAsStateWithLifecycle()
    val clientInvoices by viewModel.clientInvoices.collectAsStateWithLifecycle()
    val pendingSyncItems by viewModel.pendingSyncItems.collectAsStateWithLifecycle()
    val feedConsumptionInsights by viewModel.feedConsumptionInsights.collectAsStateWithLifecycle()
    val aiTaskState by viewModel.aiTaskState.collectAsStateWithLifecycle()

    val connectivityObserver = remember(context) { NetworkConnectivityObserver(context) }
    val isOnline by connectivityObserver.observeOnline().collectAsStateWithLifecycle(
        initialValue = connectivityObserver.isCurrentlyOnline()
    )

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(feedItems) {
        if (feedItems.isNotEmpty()) {
            val notified = FeedStockNotificationHelper.notifyNewlyLowStockItems(context, feedItems)
            if (notified.isNotEmpty()) {
                snackbarHostState.showSnackbar(
                    "Alerta de estoque baixo: ${notified.joinToString { it.name }}"
                )
            }
        }
    }

    var wasOffline by remember { mutableStateOf(false) }
    LaunchedEffect(isOnline) {
        if (!isOnline) {
            wasOffline = true
        } else if (wasOffline) {
            wasOffline = false
            snackbarHostState.showSnackbar("Conexão restaurada! Dados salvos offline sincronizam automaticamente.")
        }
    }

    var currentTab by remember { mutableStateOf(MainTab.DASHBOARD) }
    var managementInitialTab by remember { mutableIntStateOf(0) }
    var pendingJumpToHorseId by remember { mutableStateOf<String?>(null) }
    var aiDialogInitialTab by remember { mutableIntStateOf(0) }

    var showOrgSwitcherMenu by remember { mutableStateOf(false) }
    var showQuickAddPropertyDialog by remember { mutableStateOf(false) }
    var showSyncQueueDialog by remember { mutableStateOf(false) }
    var showAiAssistantDialog by remember { mutableStateOf(false) }
    var showQrLookupDialog by remember { mutableStateOf(false) }
    var exportDialogInitialKind by remember { mutableStateOf<ExportReportKind?>(null) }

    val visibleTabs = remember(effectiveRole) {
        when (effectiveRole) {
            AppRole.ADMIN -> listOf(MainTab.DASHBOARD, MainTab.PLANTEL, MainTab.TRATO, MainTab.FINANCEIRO, MainTab.MAIS)
            AppRole.TRATADOR -> listOf(MainTab.TRATO, MainTab.PLANTEL, MainTab.MAIS)
            else -> listOf(MainTab.DASHBOARD, MainTab.PLANTEL, MainTab.TRATO, MainTab.MAIS)
        }
    }

    LaunchedEffect(visibleTabs) {
        if (currentTab !in visibleTabs) {
            currentTab = visibleTabs.first()
        }
    }

    when (val state = orgsState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Text(strings.loadingProperty, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Não foi possível carregar os dados", style = MaterialTheme.typography.titleLarge)
                    Text(state.message, style = MaterialTheme.typography.bodyMedium)
                    Button(
                        onClick = { signOutFromApp(credentialManager, scope) }
                    ) {
                        Text(strings.signOutBtn)
                    }
                }
            }
        }

        is UiState.Success -> {
            val org = activeOrg
            if (org == null) {
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    contentWindowInsets = WindowInsets.safeDrawing
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        OnboardingOrgScreen(
                            isMutating = isMutating,
                            onCreateOrg = { name, type, city, withDemo ->
                                viewModel.createOrganization(name, type, city, withDemo)
                            },
                            onRedeemInviteCode = { code ->
                                viewModel.redeemInviteCode(code)
                            }
                        )
                    }
                }
            } else {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useNavRail = maxWidth >= 600.dp

                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        topBar = {
                            val headerContainer = MaterialTheme.colorScheme.surface
                            val headerContent = MaterialTheme.colorScheme.onSurface
                            Column {
                                TopAppBar(
                                    title = {
                                        Box {
                                            Surface(
                                                onClick = { showOrgSwitcherMenu = true },
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                                modifier = Modifier.testTag("top_org_selector")
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                ) {
                                                    Column(modifier = Modifier.weight(1f, fill = false)) {
                                                        Text(
                                                            text = "${strings.propertyLabel} • ${currentTab.label(strings, effectiveRole).uppercase()}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.primary,
                                                            fontWeight = FontWeight.Bold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                                            Text(
                                                                text = org.name,
                                                                style = MaterialTheme.typography.titleMedium,
                                                                fontWeight = FontWeight.Bold,
                                                                color = headerContent,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            Spacer(modifier = Modifier.width(2.dp))
                                                            Icon(
                                                                imageVector = Icons.Rounded.ArrowDropDown,
                                                                contentDescription = "Seletor de Propriedade",
                                                                tint = MaterialTheme.colorScheme.primary
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            DropdownMenu(
                                                expanded = showOrgSwitcherMenu,
                                                onDismissRequest = { showOrgSwitcherMenu = false }
                                            ) {
                                                state.data.forEach { itemOrg ->
                                                    DropdownMenuItem(
                                                        text = {
                                                            Column {
                                                                Text(
                                                                    itemOrg.name,
                                                                    fontWeight = if (itemOrg.id == org.id) FontWeight.Bold else FontWeight.Normal
                                                                )
                                                                Text(
                                                                    itemOrg.city.ifBlank { itemOrg.type },
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                                )
                                                            }
                                                        },
                                                        leadingIcon = {
                                                            Icon(
                                                                imageVector = if (itemOrg.id == org.id) Icons.Rounded.CheckCircle else Icons.Rounded.HomeWork,
                                                                contentDescription = null,
                                                                tint = MaterialTheme.colorScheme.primary
                                                            )
                                                        },
                                                        onClick = {
                                                            viewModel.selectOrganization(itemOrg.id)
                                                            showOrgSwitcherMenu = false
                                                        }
                                                    )
                                                }
                                                HorizontalDivider()
                                                DropdownMenuItem(
                                                    text = { Text("Nova propriedade ou código") },
                                                    leadingIcon = {
                                                        Icon(
                                                            Icons.Rounded.AddBusiness,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.primary
                                                        )
                                                    },
                                                    onClick = {
                                                        showOrgSwitcherMenu = false
                                                        showQuickAddPropertyDialog = true
                                                    }
                                                )
                                            }
                                        }
                                    },
                                    actions = {
                                        IconButton(
                                            onClick = {
                                                aiDialogInitialTab = if (effectiveRole == AppRole.ADMIN) 0 else 1
                                                showAiAssistantDialog = true
                                            },
                                            modifier = Modifier.testTag("top_ai_assistant_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.AutoAwesome,
                                                contentDescription = "Assistente IA de Campo",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        IconButton(
                                            onClick = { showQrLookupDialog = true },
                                            modifier = Modifier.testTag("top_qr_scanner_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.QrCodeScanner,
                                                contentDescription = "Ler QR da Baia",
                                                tint = headerContent
                                            )
                                        }
                                        Surface(
                                            onClick = {
                                                onChangeLanguage(
                                                    if (appLanguage == AppLanguage.PT) AppLanguage.EN else AppLanguage.PT
                                                )
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            modifier = Modifier
                                                .padding(end = 4.dp)
                                                .testTag("top_language_toggle")
                                        ) {
                                            Text(
                                                text = appLanguage.shortCode,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onToggleDarkMode(!isDarkMode) },
                                            modifier = Modifier.testTag("top_theme_toggle")
                                        ) {
                                            Icon(
                                                imageVector = if (isDarkMode) Icons.Rounded.WbSunny else Icons.Rounded.DarkMode,
                                                contentDescription = if (isDarkMode) "Modo Claro (Sol)" else "Modo Preto & Amarelo",
                                                tint = if (isDarkMode) SolarYellow else headerContent
                                            )
                                        }
                                        RoleBadge(
                                            role = effectiveRole,
                                            modifier = Modifier.padding(end = 10.dp)
                                        )
                                    },
                                    colors = TopAppBarDefaults.topAppBarColors(
                                        containerColor = headerContainer,
                                        titleContentColor = headerContent,
                                        actionIconContentColor = headerContent
                                    )
                                )
                                ConnectionSyncStrip(
                                    isOnline = isOnline,
                                    pendingCount = pendingSyncItems.size,
                                    headerBackground = headerContainer,
                                    onClick = { showSyncQueueDialog = true }
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
                            }
                        },
                        bottomBar = {
                            if (!useNavRail) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    windowInsets = WindowInsets.navigationBars
                                ) {
                                    visibleTabs.forEach { tab ->
                                        val label = tab.label(strings, effectiveRole)
                                        NavigationBarItem(
                                            selected = currentTab == tab,
                                            onClick = {
                                                if (tab == MainTab.TRATO) {
                                                    managementInitialTab = 0
                                                }
                                                currentTab = tab
                                            },
                                            icon = { Icon(tab.icon, contentDescription = label) },
                                            label = {
                                                Text(
                                                    text = label,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                                indicatorColor = MaterialTheme.colorScheme.primary
                                            ),
                                            modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (useNavRail) {
                                NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                                    visibleTabs.forEach { tab ->
                                        val label = tab.label(strings, effectiveRole)
                                        NavigationRailItem(
                                            selected = currentTab == tab,
                                            onClick = {
                                                if (tab == MainTab.TRATO) {
                                                    managementInitialTab = 0
                                                }
                                                currentTab = tab
                                            },
                                            icon = { Icon(tab.icon, contentDescription = label) },
                                            label = { Text(label) }
                                        )
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                Box(modifier = Modifier.widthIn(max = 960.dp).fillMaxSize()) {
                                    when (currentTab) {
                                        MainTab.DASHBOARD -> DashboardScreen(
                                            org = org,
                                            role = effectiveRole,
                                            userName = userName,
                                            summary = dashboardSummary,
                                            openIncidentsCount = incidents.count { !it.resolved },
                                            horses = horses,
                                            healthRecords = healthRecords,
                                            clients = boardingClients,
                                            diets = diets,
                                            onNavigateToHorses = { currentTab = MainTab.PLANTEL },
                                            onNavigateToManagement = { idx ->
                                                managementInitialTab = idx
                                                currentTab = MainTab.TRATO
                                            },
                                            onNavigateToFinance = {
                                                if (effectiveRole == AppRole.ADMIN) {
                                                    currentTab = MainTab.FINANCEIRO
                                                }
                                            },
                                            onOpenAiAssistant = { showAiAssistantDialog = true },
                                            onOpenQrScanner = { showQrLookupDialog = true },
                                            onQuickAddFinancialEntry = viewModel::addFinancialEntry,
                                            onQuickAddHealthRecord = viewModel::addHealthRecord,
                                            onCompleteHealthTask = { rec, boosterDays ->
                                                viewModel.completeHealthScheduleTask(rec, userName, boosterDays)
                                            },
                                            onQuickConfirmFeeding = viewModel::confirmFeeding,
                                            onQuickAddHorse = { h -> viewModel.addHorse(h, userName) }
                                        )

                                        MainTab.PLANTEL -> HorsesScreen(
                                            orgId = org.id,
                                            orgName = org.name,
                                            horses = horses,
                                            clients = boardingClients,
                                            healthRecords = healthRecords,
                                            trainingRecords = trainingRecords,
                                            diets = diets,
                                            feedLogs = feedLogs,
                                            horseMovements = horseMovements,
                                            role = effectiveRole,
                                            initialSelectedHorseId = pendingJumpToHorseId,
                                            onConsumeInitialHorse = { pendingJumpToHorseId = null },
                                            costBreakdownProvider = { horseId -> viewModel.costBreakdownForHorse(horseId) },
                                            travelReadinessProvider = { horseId -> viewModel.travelReadinessForHorse(horseId) },
                                            onAddHorse = { h -> viewModel.addHorse(h, userName) },
                                            onRecordMovement = { horse, type, loc, st, reason ->
                                                viewModel.recordHorseMovement(horse, type, loc, st, userName, reason)
                                            },
                                            onUpdatePhoto = viewModel::updateHorsePhoto,
                                            onOpenQrScanner = { showQrLookupDialog = true },
                                            onExportCsv = {
                                                CsvExportHelper.exportHorsesCsv(
                                                    context = context,
                                                    orgName = org.name,
                                                    horses = horses,
                                                    travelStatusProvider = { id -> viewModel.travelReadinessForHorse(id) }
                                                )
                                            }
                                        )

                                        MainTab.TRATO -> {
                                            if (effectiveRole == AppRole.TRATADOR) {
                                                TratadorModeScreen(
                                                    orgName = org.name,
                                                    userName = userName,
                                                    horses = horses,
                                                    diets = diets,
                                                    feedLogs = feedLogs,
                                                    incidents = incidents,
                                                    maintenanceTasks = maintenanceTasks,
                                                    onConfirmFeeding = viewModel::confirmFeeding,
                                                    onReportIncident = viewModel::reportIncident,
                                                    onResolveIncident = viewModel::resolveIncident,
                                                    onAddMaintenanceTask = viewModel::addMaintenanceTask,
                                                    onUpdateMaintenanceStatus = { task, newStatus ->
                                                        viewModel.updateMaintenanceStatus(task, newStatus, userName)
                                                    },
                                                    onOpenQrScanner = { showQrLookupDialog = true },
                                                    onOpenAiAssistant = { showAiAssistantDialog = true }
                                                )
                                            } else {
                                                ManagementHubScreen(
                                                    initialTab = managementInitialTab,
                                                    role = effectiveRole,
                                                    userName = userName,
                                                    horses = horses,
                                                    healthRecords = healthRecords,
                                                    feedItems = feedItems,
                                                    diets = diets,
                                                    feedLogs = feedLogs,
                                                    reproductionRecords = reproductionRecords,
                                                    trainingRecords = trainingRecords,
                                                    maintenanceTasks = maintenanceTasks,
                                                    consumptionInsights = feedConsumptionInsights,
                                                    onAddHealthRecord = viewModel::addHealthRecord,
                                                    onAddFeedItem = viewModel::addFeedItem,
                                                    onRecordFeedPurchase = { item, qty, price, supplier, invoice, batch, expiry, createExp ->
                                                        viewModel.recordFeedPurchase(item, qty, price, supplier, invoice, batch, expiry, createExp, userName)
                                                    },
                                                    onUpdateFeedThreshold = { item, newMin ->
                                                        viewModel.updateFeedItemThreshold(item, newMin, userName)
                                                    },
                                                    onAddDietPlan = viewModel::addDietPlan,
                                                    onConfirmFeeding = viewModel::confirmFeeding,
                                                    onReverseFeedLog = { log, reason ->
                                                        viewModel.reverseFeedLog(log, reason, userName)
                                                    },
                                                    onAddReproductionRecord = viewModel::addReproductionRecord,
                                                    onAddTrainingRecord = viewModel::addTrainingRecord,
                                                    onAddMaintenanceTask = viewModel::addMaintenanceTask,
                                                    onUpdateMaintenanceStatus = { task, newStatus ->
                                                        viewModel.updateMaintenanceStatus(task, newStatus, userName)
                                                    },
                                                    onOpenAiAssistant = { showAiAssistantDialog = true },
                                                    onExportInventoryCsv = {
                                                        exportDialogInitialKind = ExportReportKind.INVENTORY
                                                    }
                                                )
                                            }
                                        }

                                        MainTab.FINANCEIRO -> FinanceScreen(
                                            orgName = org.name,
                                            horses = horses,
                                            entries = financialEntries,
                                            clients = boardingClients,
                                            clientInvoices = clientInvoices,
                                            healthRecords = healthRecords,
                                            diets = diets,
                                            feedLogs = feedLogs,
                                            auditLogs = auditLogs,
                                            costBreakdownProvider = { horseId -> viewModel.costBreakdownForHorse(horseId) },
                                            travelReadinessProvider = { horseId -> viewModel.travelReadinessForHorse(horseId) },
                                            onAddEntry = viewModel::addFinancialEntry,
                                            onMarkPaid = viewModel::markFinancialEntryPaid,
                                            onReverseEntry = { entry, reason ->
                                                viewModel.reverseFinancialEntry(entry, reason, userName)
                                            },
                                            onAddClient = viewModel::addBoardingClient,
                                            onGenerateInvoice = viewModel::generateClientMonthlyInvoice,
                                            onExportFinanceCsv = {
                                                exportDialogInitialKind = ExportReportKind.FINANCE
                                            },
                                            onOpenAiReceipt = {
                                                aiDialogInitialTab = 0
                                                showAiAssistantDialog = true
                                            }
                                        )

                                        MainTab.MAIS -> SettingsScreen(
                                            userEmail = userEmail,
                                            userName = userName,
                                            organizations = state.data,
                                            activeOrg = org,
                                            members = members,
                                            effectiveRole = effectiveRole,
                                            previewRoleOverride = previewRoleOverride,
                                            isDarkMode = isDarkMode,
                                            appLanguage = appLanguage,
                                            auditLogs = auditLogs,
                                            generatedInviteCode = generatedInviteCode,
                                            onToggleDarkMode = onToggleDarkMode,
                                            onChangeLanguage = onChangeLanguage,
                                            onNavigateToManagement = { idx ->
                                                managementInitialTab = idx
                                                currentTab = MainTab.TRATO
                                            },
                                            onSelectOrg = viewModel::selectOrganization,
                                            onCreateOrg = viewModel::createOrganization,
                                            onRedeemInviteCode = viewModel::redeemInviteCode,
                                            onGenerateInviteCode = viewModel::generateInviteCode,
                                            onClearInviteCode = viewModel::clearGeneratedInviteCode,
                                            onSeedDemo = viewModel::seedDemoDataForActiveOrg,
                                            onAddMember = viewModel::addTeamMember,
                                            onSetPreviewRole = viewModel::setPreviewRole,
                                            onExportHerdCsv = {
                                                CsvExportHelper.exportHorsesCsv(
                                                    context = context,
                                                    orgName = org.name,
                                                    horses = horses,
                                                    travelStatusProvider = { id -> viewModel.travelReadinessForHorse(id) }
                                                )
                                            },
                                            onExportStockCsv = {
                                                exportDialogInitialKind = ExportReportKind.INVENTORY
                                            },
                                            onExportFinanceCsv = {
                                                exportDialogInitialKind = ExportReportKind.FINANCE
                                            },
                                            onSignOut = {
                                                signOutFromApp(credentialManager, scope)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (showAiAssistantDialog) {
                        AiFieldAssistantDialog(
                            aiState = aiTaskState,
                            canViewFinance = effectiveRole == AppRole.ADMIN,
                            horses = horses,
                            initialTab = aiDialogInitialTab,
                            onResetAiState = viewModel::resetAiState,
                            onAnalyzeReceipt = viewModel::analyzeReceipt,
                            onApplyReceipt = { result, alsoAddStock, selectedHorseId ->
                                viewModel.applyReceiptAnalysis(result, alsoAddStock, userName, selectedHorseId)
                            },
                            onParseCommand = viewModel::parseFieldCommand,
                            onApplyActions = { actions ->
                                viewModel.applyParsedFieldActions(actions, userName)
                            },
                            onDismiss = { showAiAssistantDialog = false }
                        )
                    }

                    if (showQrLookupDialog) {
                        QrStallQuickLookupDialog(
                            horses = horses,
                            diets = diets,
                            healthRecords = healthRecords,
                            travelReadinessProvider = { id -> viewModel.travelReadinessForHorse(id) },
                            autoNavigateToProfile = currentTab == MainTab.PLANTEL,
                            onQuickConfirmFeeding = { diet, period ->
                                viewModel.confirmFeeding(diet, period, userName)
                            },
                            onOpenFullHorse = { horse ->
                                pendingJumpToHorseId = horse.id
                                currentTab = MainTab.PLANTEL
                            },
                            onDismiss = { showQrLookupDialog = false }
                        )
                    }

                    if (showQuickAddPropertyDialog) {
                        QuickAddPropertyDialog(
                            onDismiss = { showQuickAddPropertyDialog = false },
                            onCreateOrg = { name, type, city, demo ->
                                viewModel.createOrganization(name, type, city, demo)
                                showQuickAddPropertyDialog = false
                            },
                            onRedeemInviteCode = { code ->
                                viewModel.redeemInviteCode(code)
                                showQuickAddPropertyDialog = false
                            }
                        )
                    }

                    if (showSyncQueueDialog) {
                        PendingSyncQueueDialog(
                            isOnline = isOnline,
                            items = pendingSyncItems,
                            onSyncNow = {
                                viewModel.syncPendingWritesNow()
                                showSyncQueueDialog = false
                            },
                            onDismiss = { showSyncQueueDialog = false }
                        )
                    }

                    val exportKind = exportDialogInitialKind
                    if (exportKind != null) {
                        ExportReportDialog(
                            orgName = org.name,
                            initialKind = exportKind,
                            allowFinanceReport = effectiveRole == AppRole.ADMIN,
                            financialEntries = financialEntries,
                            feedItems = feedItems,
                            onDismiss = { exportDialogInitialKind = null },
                            onFeedback = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectionSyncStrip(
    isOnline: Boolean,
    pendingCount: Int,
    headerBackground: Color,
    onClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    val bgColor = when {
        !isOnline -> AmberContainer
        pendingCount > 0 -> AmberContainer
        else -> headerBackground
    }
    val contentColor = when {
        !isOnline -> OnAmberContainer
        pendingCount > 0 -> OnAmberContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val dotColor = when {
        !isOnline -> CrimsonAlert
        pendingCount > 0 -> AmberGold
        else -> SuccessEmerald
    }
    val label = when {
        !isOnline && pendingCount > 0 -> "${strings.offlineSavedLocally} • $pendingCount"
        !isOnline -> strings.offlineSavedLocally
        pendingCount > 0 -> strings.syncingPending(pendingCount)
        else -> strings.onlineRealtime
    }

    Surface(
        onClick = onClick,
        color = bgColor,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("connection_sync_strip")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = CircleShape,
                    color = dotColor,
                    modifier = Modifier.size(8.dp)
                ) {}
                Icon(
                    imageVector = when {
                        !isOnline -> Icons.Rounded.CloudOff
                        pendingCount > 0 -> Icons.Rounded.CloudSync
                        else -> Icons.Rounded.CloudDone
                    },
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (pendingCount > 0 || !isOnline) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = contentColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = if (pendingCount > 0) strings.queueBadge(pendingCount) else strings.detailsBadge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = contentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PendingSyncQueueDialog(
    isOnline: Boolean,
    items: List<PendingSyncItem>,
    onSyncNow: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = if (isOnline) Icons.Rounded.CloudSync else Icons.Rounded.CloudOff,
                contentDescription = null,
                tint = if (isOnline) SuccessEmerald else AmberGold
            )
        },
        title = {
            Text(
                text = if (isOnline) "Sincronização e Cache" else "Modo Offline (Campo / Pasto)",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isOnline) SuccessEmerald.copy(alpha = 0.16f) else AmberContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (isOnline) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                            contentDescription = null,
                            tint = if (isOnline) SuccessEmerald else OnAmberContainer
                        )
                        Column {
                            Text(
                                text = if (isOnline) "Conectado (Online)" else "Sem conexão no momento",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (isOnline) MaterialTheme.colorScheme.onSurface else OnAmberContainer
                            )
                            Text(
                                text = if (isOnline) {
                                    "Os dados salvos localmente sincronizam automaticamente."
                                } else {
                                    "Pode registrar tratos, ocorrências e exames normalmente. Tudo fica salvo no aparelho até o sinal voltar."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isOnline) MaterialTheme.colorScheme.onSurfaceVariant else OnAmberContainer
                            )
                        }
                    }
                }

                Text(
                    text = "Fila pendente de envio (${items.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )

                if (items.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = SuccessEmerald
                            )
                            Text(
                                "Todos os registros já estão sincronizados na nuvem.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 240.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(items, key = { it.id }) { item ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = AmberGold,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.categoryLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = item.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = AmberContainer
                                    ) {
                                        Text(
                                            text = "Pendente",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = OnAmberContainer,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isOnline && items.isNotEmpty()) {
                    FilledTonalButton(
                        onClick = onSyncNow,
                        modifier = Modifier.testTag("sync_queue_now_btn")
                    ) {
                        Text("Sincronizar Agora")
                    }
                }
                Button(onClick = onDismiss) {
                    Text(strings.closeBtn)
                }
            }
        }
    )
}

@Composable
private fun QuickAddPropertyDialog(
    onDismiss: () -> Unit,
    onCreateOrg: (String, OrgType, String, Boolean) -> Unit,
    onRedeemInviteCode: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    var modeCreate by remember { mutableStateOf(true) }
    var name by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(OrgType.HARAS) }
    var demo by remember { mutableStateOf(false) }
    var inviteCode by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adicionar Propriedade") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = modeCreate,
                        onClick = { modeCreate = true },
                        label = { Text("Criar Nova") }
                    )
                    FilterChip(
                        selected = !modeCreate,
                        onClick = { modeCreate = false },
                        label = { Text("Código Convite") }
                    )
                }

                if (modeCreate) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Nome do Haras / CTE *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = city,
                        onValueChange = { city = it },
                        label = { Text("Cidade / UF") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OrgType.entries.forEach { t ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { type = t }
                        ) {
                            RadioButton(selected = type == t, onClick = { type = t })
                            Text(t.label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { demo = !demo }
                    ) {
                        Checkbox(checked = demo, onCheckedChange = { demo = it })
                        Text("Carregar dados de exemplo", style = MaterialTheme.typography.bodySmall)
                    }
                } else {
                    OutlinedTextField(
                        value = inviteCode,
                        onValueChange = { inviteCode = it.uppercase() },
                        label = { Text("Código do Haras (ex: EQG-1234)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "Peça ao proprietário ou administrador do Haras para gerar um código na aba Mais.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            if (modeCreate) {
                Button(
                    onClick = { onCreateOrg(name, type, city, demo) },
                    enabled = name.trim().length >= 2,
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Criar") }
            } else {
                Button(
                    onClick = { onRedeemInviteCode(inviteCode) },
                    enabled = inviteCode.trim().length >= 3,
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Entrar na Equipe") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancelBtn) }
        }
    )
}
