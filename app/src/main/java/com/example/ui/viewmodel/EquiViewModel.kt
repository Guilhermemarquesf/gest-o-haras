package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiTaskState
import com.example.ai.EquiAiAssistant
import com.example.ai.ParsedFieldAction
import com.example.ai.ParsedFieldActionKind
import com.example.ai.ReceiptAnalysisResult
import com.example.data.EquiRepository
import com.example.data.FeedStockNotificationHelper
import com.example.model.*
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ForestGreenMedium
import com.example.ui.theme.SaddleLeather
import com.example.ui.theme.SolarYellow
import com.example.ui.theme.SuccessEmerald
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class DashboardSummary(
    val activeHorsesCount: Int = 0,
    val totalHorsesCount: Int = 0,
    val monthlyExpense: Double = 0.0,
    val monthlyRevenue: Double = 0.0,
    val netBalance: Double = 0.0,
    val avgCostPerHorse: Double = 0.0,
    val alerts: List<DashboardAlert> = emptyList(),
    val expenseSlices: List<ExpenseSlice> = emptyList(),
    val monthlyCostBars: List<MonthlyCostBar> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
class EquiViewModel(
    private val repository: EquiRepository,
    val currentUserId: String,
    private val isOnlineProvider: () -> Boolean = { true }
) : ViewModel() {

    private val _selectedOrgId = MutableStateFlow<String?>(null)
    private val _previewRoleOverride = MutableStateFlow<AppRole?>(null)
    val previewRoleOverride: StateFlow<AppRole?> = _previewRoleOverride.asStateFlow()

    private val _isMutating = MutableStateFlow(false)
    val isMutating: StateFlow<Boolean> = _isMutating.asStateFlow()

    private val _generatedInviteCode = MutableStateFlow<String?>(null)
    val generatedInviteCode: StateFlow<String?> = _generatedInviteCode.asStateFlow()

    private val _aiTaskState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val aiTaskState: StateFlow<AiTaskState> = _aiTaskState.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    val organizationsState: StateFlow<UiState<List<Organization>>> = repository.observeOrganizations()
        .map<List<Organization>, UiState<List<Organization>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = unwrapFirestoreException(error)
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing organizations", root)
            emit(UiState.Error(root.localizedMessage ?: "Erro ao carregar propriedades"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val activeOrg: StateFlow<Organization?> = combine(organizationsState, _selectedOrgId) { state, selectedId ->
        val list = (state as? UiState.Success)?.data ?: return@combine null
        list.firstOrNull { it.id == selectedId } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val members: StateFlow<List<TeamMember>> = orgStream { org -> repository.observeMembers(org.id) }
    val horses: StateFlow<List<Horse>> = orgStream { org -> repository.observeHorses(org.id) }
    val healthRecords: StateFlow<List<HealthRecord>> = orgStream { org -> repository.observeHealthRecords(org.id) }
    val feedItems: StateFlow<List<FeedItem>> = orgStream { org -> repository.observeFeedItems(org.id) }
    val diets: StateFlow<List<DietPlan>> = orgStream { org -> repository.observeDiets(org.id) }
    val feedLogs: StateFlow<List<FeedLog>> = orgStream { org -> repository.observeFeedLogs(org.id) }
    val reproductionRecords: StateFlow<List<ReproductionRecord>> = orgStream { org -> repository.observeReproductionRecords(org.id) }
    val trainingRecords: StateFlow<List<TrainingRecord>> = orgStream { org -> repository.observeTrainingRecords(org.id) }
    val incidents: StateFlow<List<StableIncident>> = orgStream { org -> repository.observeIncidents(org.id) }
    val horseMovements: StateFlow<List<HorseMovement>> = orgStream { org -> repository.observeHorseMovements(org.id) }
    val maintenanceTasks: StateFlow<List<MaintenanceTask>> = orgStream { org -> repository.observeMaintenanceTasks(org.id) }
    val auditLogs: StateFlow<List<AuditLogEntry>> = orgStream { org -> repository.observeAuditLogs(org.id) }

    val financialEntries: StateFlow<List<FinancialEntry>> = activeOrg
        .flatMapLatest { org ->
            if (org == null || !org.financeViewerUids.contains(currentUserId)) {
                flowOf(emptyList())
            } else {
                repository.observeFinancialEntries(org.id).safeListCatch("financial_entries")
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val boardingClients: StateFlow<List<BoardingClient>> = activeOrg
        .flatMapLatest { org ->
            if (org == null || !org.financeViewerUids.contains(currentUserId)) {
                flowOf(emptyList())
            } else {
                repository.observeBoardingClients(org.id).safeListCatch("clients")
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val pendingSyncItems: StateFlow<List<PendingSyncItem>> = activeOrg
        .flatMapLatest { org ->
            if (org == null) flowOf(emptyList())
            else repository.observePendingSyncItems(org.id, org.financeViewerUids.contains(currentUserId))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val feedConsumptionInsights: StateFlow<List<FeedConsumptionInsight>> = combine(
        feedItems,
        diets,
        feedLogs
    ) { items, dietList, logList ->
        computeFeedConsumptionInsights(items, dietList, logList)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val effectiveRole: StateFlow<AppRole> = combine(activeOrg, members, _previewRoleOverride) { org, memberList, override ->
        if (override != null) return@combine override
        val member = memberList.firstOrNull { it.memberUid == currentUserId }
        when {
            member != null -> AppRole.fromRaw(member.role)
            org?.ownerId == currentUserId -> AppRole.ADMIN
            else -> AppRole.TRATADOR
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AppRole.ADMIN)

    private val operationsFlow = combine(incidents, maintenanceTasks) { incList, maintList ->
        incList to maintList
    }

    val dashboardSummary: StateFlow<DashboardSummary> = combine(
        horses,
        healthRecords,
        feedItems,
        financialEntries,
        operationsFlow
    ) { horseList, healthList, feedList, finList, (incList, maintList) ->
        computeDashboardSummary(horseList, healthList, feedList, finList, incList, maintList)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DashboardSummary())

    val clientInvoices: StateFlow<List<ClientInvoiceSummary>> = combine(
        boardingClients,
        horses,
        financialEntries
    ) { clientsList, horseList, finList ->
        val currentMonth = EquiRepository.currentMonthKey()
        clientsList.filter { it.active }.map { client ->
            val clientHorses = horseList.filter { it.clientId == client.id }
            val clientHorseIds = clientHorses.map { it.id }.toSet()
            val extraExpenses = finList
                .filter { entry ->
                    !entry.reversed &&
                        entry.monthKey == currentMonth &&
                        entry.entryType == FinancialEntryType.DESPESA.name &&
                        (entry.clientId == client.id || entry.horseIds.any { it in clientHorseIds })
                }
                .sumOf { entry ->
                    if (entry.horseIds.isEmpty()) entry.totalAmount
                    else {
                        val matchingCount = entry.horseIds.count { it in clientHorseIds }
                        if (matchingCount > 0) (entry.totalAmount / entry.horseIds.size) * matchingCount
                        else entry.totalAmount
                    }
                }
            val baseFees = client.monthlyBoardingFee + client.monthlyTrainingFee
            ClientInvoiceSummary(
                client = client,
                horses = clientHorses,
                baseFees = baseFees,
                extraExpenses = extraExpenses,
                totalDue = baseFees + extraExpenses
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val horseCostBreakdowns: StateFlow<Map<String, HorseCostBreakdown>> = combine(
        horses,
        financialEntries
    ) { horseList, finList ->
        horseList.associate { h ->
            h.id to computeCostBreakdownForHorse(h.id, finList)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyMap())

    val travelReadinessMap: StateFlow<Map<String, TravelReadinessStatus>> = combine(
        horses,
        healthRecords
    ) { horseList, healthList ->
        val now = System.currentTimeMillis()
        horseList.associate { h ->
            h.id to computeTravelReadinessForHorse(h.id, healthList, now)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyMap())

    val lowStockFeedItems: StateFlow<List<FeedItem>> = feedItems
        .map { FeedStockNotificationHelper.findLowStockFeedItems(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    fun costBreakdownForHorse(horseId: String): HorseCostBreakdown =
        horseCostBreakdowns.value[horseId] ?: computeCostBreakdownForHorse(horseId, financialEntries.value)

    private fun computeCostBreakdownForHorse(
        horseId: String,
        finList: List<FinancialEntry>
    ): HorseCostBreakdown {
        val horseEntries = finList
            .filter { it.horseIds.contains(horseId) }
            .sortedByDescending { it.dateMillis }

        val expenseEntries = horseEntries.filter { it.entryType == FinancialEntryType.DESPESA.name }
        val revenueEntries = horseEntries.filter { it.entryType == FinancialEntryType.RECEITA.name }

        var feed = 0.0
        var vet = 0.0
        var farrier = 0.0
        var training = 0.0
        var other = 0.0

        expenseEntries.forEach { entry ->
            val share = entry.amountForHorse(horseId)
            when (FinancialCategory.fromRaw(entry.category)) {
                FinancialCategory.RACAO, FinancialCategory.SUPLEMENTOS -> feed += share
                FinancialCategory.VETERINARIO -> vet += share
                FinancialCategory.FERRAGEAMENTO -> farrier += share
                FinancialCategory.PROVA_FRETE -> training += share
                else -> other += share
            }
        }

        var boardingRev = 0.0
        var prizeRev = 0.0
        var otherRev = 0.0

        revenueEntries.forEach { entry ->
            val share = entry.revenueForHorse(horseId)
            when (FinancialCategory.fromRaw(entry.category)) {
                FinancialCategory.PENSAO -> boardingRev += share
                FinancialCategory.PROVA_FRETE -> prizeRev += share
                else -> otherRev += share
            }
        }

        val totalCost = feed + vet + farrier + training + other
        val totalRevenue = boardingRev + prizeRev + otherRev
        return HorseCostBreakdown(
            horseId = horseId,
            totalCost = totalCost,
            totalRevenue = totalRevenue,
            netBalance = totalRevenue - totalCost,
            feedCost = feed,
            vetCost = vet,
            farrierCost = farrier,
            trainingAndCompetitionCost = training,
            otherCost = other,
            boardingAndFeeRevenue = boardingRev,
            prizeAndBreedingRevenue = prizeRev,
            otherRevenue = otherRev,
            entries = expenseEntries,
            allEntries = horseEntries
        )
    }

    fun travelReadinessForHorse(horseId: String): TravelReadinessStatus =
        travelReadinessMap.value[horseId] ?: computeTravelReadinessForHorse(
            horseId = horseId,
            allHealth = healthRecords.value,
            now = System.currentTimeMillis()
        )

    private fun computeTravelReadinessForHorse(
        horseId: String,
        allHealth: List<HealthRecord>,
        now: Long
    ): TravelReadinessStatus {
        val dayMs = 86_400_000L
        val fmtBr = SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("pt-BR"))
        val horseHealth = allHealth.filter { it.horseId == horseId }

        fun evaluateCheck(label: String, vararg types: HealthRecordType): TravelCheckItem {
            val latest = horseHealth
                .filter { rec -> types.any { it.name == rec.recordType } }
                .maxByOrNull { it.nextDueDateMillis ?: it.appliedDateMillis }

            if (latest == null) {
                return TravelCheckItem(
                    label = label,
                    isOk = false,
                    isWarning = false,
                    detail = "Não registrado",
                    daysRemaining = null
                )
            }
            val due = latest.nextDueDateMillis
            if (due == null) {
                return TravelCheckItem(
                    label = label,
                    isOk = true,
                    isWarning = false,
                    detail = "Aplicado em ${fmtBr.format(Date(latest.appliedDateMillis))}",
                    daysRemaining = null
                )
            }
            val days = ((due - now) / dayMs).toInt()
            val dueStr = fmtBr.format(Date(due))
            return when {
                days < 0 -> TravelCheckItem(
                    label = label,
                    isOk = false,
                    isWarning = false,
                    detail = "Vencido há ${-days}d ($dueStr)",
                    daysRemaining = days
                )
                days <= 15 -> TravelCheckItem(
                    label = label,
                    isOk = true,
                    isWarning = true,
                    detail = "Vence em ${days}d ($dueStr)",
                    daysRemaining = days
                )
                else -> TravelCheckItem(
                    label = label,
                    isOk = true,
                    isWarning = false,
                    detail = "Válido até $dueStr (${days}d)",
                    daysRemaining = days
                )
            }
        }

        val checks = listOf(
            evaluateCheck("Exame AIE (60d)", HealthRecordType.EXAME_AIE),
            evaluateCheck("Exame Mormo (60d)", HealthRecordType.EXAME_MORMO),
            evaluateCheck("Vacinação Obrigatória", HealthRecordType.VACINA)
        )

        val hasBlocked = checks.any { !it.isOk }
        val hasWarning = checks.any { it.isWarning }
        val minDays = checks.mapNotNull { it.daysRemaining }.minOrNull()

        val state = when {
            hasBlocked -> TravelState.BLOQUEADO
            hasWarning -> TravelState.ATENCAO
            else -> TravelState.PRONTO
        }

        val badge = when (state) {
            TravelState.BLOQUEADO -> "GTA Bloqueada"
            TravelState.ATENCAO -> "GTA ${minDays ?: 0}d"
            TravelState.PRONTO -> if (minDays != null) "GTA OK (${minDays}d)" else "Pronto p/ GTA"
        }

        return TravelReadinessStatus(
            state = state,
            summaryBadge = badge,
            minDaysRemaining = minDays,
            checks = checks
        )
    }

    private fun computeFeedConsumptionInsights(
        items: List<FeedItem>,
        dietList: List<DietPlan>,
        logList: List<FeedLog>
    ): List<FeedConsumptionInsight> {
        val now = System.currentTimeMillis()
        val fmtDate = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val validDates = (0..6).map { offset ->
            val c = Calendar.getInstance().apply {
                timeInMillis = now
                add(Calendar.DAY_OF_YEAR, -offset)
            }
            fmtDate.format(c.time)
        }.toSet()

        val activeDietsByItem = dietList.filter { it.active }.groupBy { it.feedItemId }
        val logsLast7dByItem = logList.filter { !it.reversed && it.logDateStr in validDates }.groupBy { it.feedItemId }

        return items.mapNotNull { item ->
            val itemDiets = activeDietsByItem[item.id].orEmpty()
            val dailyExpected = itemDiets.sumOf { it.totalDailyQty }
            val expectedWeekly = dailyExpected * 7.0
            val actualWeekly = logsLast7dByItem[item.id].orEmpty().sumOf { it.quantity }

            if (expectedWeekly <= 0.0 && actualWeekly <= 0.0) return@mapNotNull null

            val deviationPct = if (expectedWeekly > 0.0) {
                (((actualWeekly - expectedWeekly) / expectedWeekly) * 100.0).toInt()
            } else {
                100
            }
            val kind = when {
                expectedWeekly > 0.0 && deviationPct >= 15 -> ConsumptionDeviationKind.EXCESSO
                expectedWeekly > 0.0 && actualWeekly > 0.0 && deviationPct <= -30 -> ConsumptionDeviationKind.SUBDOSAGEM
                expectedWeekly == 0.0 && actualWeekly > 0.0 -> ConsumptionDeviationKind.EXCESSO
                else -> ConsumptionDeviationKind.NORMAL
            }
            val autonomyDays = if (dailyExpected > 0.0) (item.stockQty / dailyExpected).toInt().coerceAtLeast(0) else null

            FeedConsumptionInsight(
                feedItemId = item.id,
                feedItemName = item.name,
                unit = item.unit,
                expectedWeeklyQty = expectedWeekly,
                actualWeeklyQty = actualWeekly,
                deviationPercent = deviationPct,
                deviationKind = kind,
                autonomyDays = autonomyDays
            )
        }.sortedByDescending { kotlin.math.abs(it.deviationPercent) }
    }

    init {
        viewModelScope.launch {
            repository.syncCurrentUserProfile()
        }
    }

    fun selectOrganization(orgId: String) {
        _selectedOrgId.value = orgId
        _previewRoleOverride.value = null
        viewModelScope.launch {
            repository.syncCurrentUserProfile(activeOrgId = orgId)
        }
    }

    fun setPreviewRole(role: AppRole?) {
        _previewRoleOverride.value = role
    }

    fun createOrganization(name: String, type: OrgType, city: String, withDemoData: Boolean) {
        launchMutation("Propriedade criada com sucesso!") {
            val res = repository.createOrganization(name, type, city, withDemoData)
            res.onSuccess { newId -> _selectedOrgId.value = newId }
            res.map { }
        }
    }

    fun seedDemoDataForActiveOrg() {
        val org = activeOrg.value ?: return
        launchMutation("Dados de exemplo do Haras carregados!") {
            repository.seedDemoForOrg(org)
        }
    }

    fun addTeamMember(name: String, email: String, role: AppRole) {
        val org = activeOrg.value ?: return
        launchMutation("Membro adicionado à equipe.") {
            repository.saveTeamMember(org, name, email, role)
        }
    }

    fun updateTeamMemberRole(memberId: String, role: AppRole) {
        val org = activeOrg.value ?: return
        launchMutation("Papel atualizado para ${role.shortLabel}.") {
            repository.updateTeamMemberRole(org.id, memberId, role)
        }
    }

    fun generateInviteCode(role: AppRole) {
        val org = activeOrg.value ?: return
        viewModelScope.launch {
            _isMutating.value = true
            try {
                repository.createTeamInviteCode(org, role)
                    .onSuccess { code ->
                        _generatedInviteCode.value = code
                        _snackbarEvents.emit("Código $code criado para ${role.shortLabel}!")
                    }
                    .onFailure { err ->
                        _snackbarEvents.emit(err.localizedMessage ?: "Erro ao gerar código.")
                    }
            } finally {
                _isMutating.value = false
            }
        }
    }

    fun clearGeneratedInviteCode() {
        _generatedInviteCode.value = null
    }

    fun redeemInviteCode(code: String) {
        launchMutation("Você entrou na equipe com sucesso!") {
            repository.redeemInviteCode(code).map { }
        }
    }

    fun addHorse(horse: Horse, responsibleName: String = "Equipe") {
        val org = activeOrg.value ?: return
        launchMutation("${horse.name} cadastrado no plantel!") {
            repository.addHorse(org, horse, responsibleName).map { }
        }
    }

    fun recordHorseMovement(
        horse: Horse,
        movementType: HorseMovementType,
        toLocation: String,
        newStatus: HorseStatus,
        responsibleName: String,
        reason: String
    ) {
        val org = activeOrg.value ?: return
        launchMutation("Movimentação de ${horse.name} registrada!") {
            repository.recordHorseMovement(org, horse, movementType, toLocation, newStatus, responsibleName, reason)
        }
    }

    fun updateHorseLocation(horseId: String, location: String, status: HorseStatus) {
        val org = activeOrg.value ?: return
        val horse = horses.value.firstOrNull { it.id == horseId }
        if (horse != null) {
            recordHorseMovement(
                horse = horse,
                movementType = HorseMovementType.BAIA_PIQUETE,
                toLocation = location,
                newStatus = status,
                responsibleName = "Equipe",
                reason = "Atualização rápida de baia / status"
            )
        } else {
            launchMutation("Localização e status atualizados.") {
                repository.updateHorseLocationAndStatus(org.id, horseId, location, status)
            }
        }
    }

    fun updateHorsePhoto(horseId: String, photoUri: String) {
        val org = activeOrg.value ?: return
        launchMutation("Foto do animal atualizada.") {
            repository.updateHorsePhoto(org.id, horseId, photoUri)
        }
    }

    fun addHealthRecord(record: HealthRecord, alsoCreateExpense: Boolean) {
        val org = activeOrg.value ?: return
        launchMutation("Registro sanitário salvo!") {
            repository.addHealthRecord(org, record, alsoCreateExpense)
        }
    }

    fun addFeedItem(item: FeedItem) {
        val org = activeOrg.value ?: return
        launchMutation("Insumo adicionado ao estoque.") {
            repository.addFeedItem(org, item)
        }
    }

    fun recordFeedPurchase(
        item: FeedItem,
        addedQty: Double,
        unitPrice: Double,
        supplier: String,
        invoice: String,
        batchNumber: String = "",
        expiryDateMillis: Long? = null,
        registerExpense: Boolean,
        actorName: String = "Equipe"
    ) {
        val org = activeOrg.value ?: return
        launchMutation("Entrada registrada e preço médio atualizado!") {
            repository.recordFeedPurchase(
                org = org,
                item = item,
                addedQty = addedQty,
                unitPrice = unitPrice,
                supplier = supplier,
                invoice = invoice,
                batchNumber = batchNumber,
                expiryDateMillis = expiryDateMillis,
                registerExpense = registerExpense,
                actorName = actorName
            )
        }
    }

    fun addDietPlan(diet: DietPlan) {
        val org = activeOrg.value ?: return
        launchMutation("Dieta diária vinculada ao animal.") {
            repository.addDietPlan(org, diet)
        }
    }

    fun confirmFeeding(diet: DietPlan, period: FeedingPeriod, confirmedBy: String) {
        val org = activeOrg.value ?: return
        val item = feedItems.value.firstOrNull { it.id == diet.feedItemId }
        launchMutation("Trato ${period.label} confirmado com baixa e rateio!") {
            repository.confirmFeeding(org, diet, item, period, confirmedBy)
        }
    }

    fun addFinancialEntry(entry: FinancialEntry) {
        val org = activeOrg.value ?: return
        launchMutation("Lançamento financeiro salvo!") {
            repository.addFinancialEntry(org, entry)
        }
    }

    fun markFinancialEntryPaid(entryId: String) {
        val org = activeOrg.value ?: return
        launchMutation("Baixa de pagamento confirmada!") {
            repository.markFinancialEntryPaid(org.id, entryId)
        }
    }

    fun reverseFinancialEntry(entry: FinancialEntry, reason: String, actorName: String) {
        val org = activeOrg.value ?: return
        launchMutation("Lançamento estornado com registro em auditoria.") {
            repository.reverseFinancialEntry(org, entry, reason, actorName)
        }
    }

    fun reverseFeedLog(log: FeedLog, reason: String, actorName: String) {
        val org = activeOrg.value ?: return
        val feedItem = feedItems.value.firstOrNull { it.id == log.feedItemId }
        launchMutation("Baixa de trato estornada e estoque recomposto.") {
            repository.reverseFeedLog(org, log, feedItem, reason, actorName)
        }
    }

    fun completeHealthScheduleTask(
        record: HealthRecord,
        actorName: String,
        nextBoosterDays: Int? = null
    ) {
        val org = activeOrg.value ?: return
        launchMutation("Tarefa concluída para ${record.horseName}!") {
            repository.completeHealthScheduleTask(org, record, actorName, nextBoosterDays)
        }
    }

    fun updateFeedItemThreshold(
        item: FeedItem,
        newMinStockQty: Double,
        actorName: String
    ) {
        val org = activeOrg.value ?: return
        launchMutation("Limite de alerta atualizado para ${item.name}!") {
            repository.updateFeedItemMinThreshold(org, item, newMinStockQty, actorName)
        }
    }

    fun addBoardingClient(client: BoardingClient) {
        val org = activeOrg.value ?: return
        launchMutation("Proprietário/cliente cadastrado.") {
            repository.addBoardingClient(org, client)
        }
    }

    fun generateClientMonthlyInvoice(summary: ClientInvoiceSummary) {
        val org = activeOrg.value ?: return
        val now = System.currentTimeMillis()
        val mKey = EquiRepository.currentMonthKey(now)
        val entry = FinancialEntry(
            entryType = FinancialEntryType.RECEITA.name,
            category = FinancialCategory.PENSAO.name,
            description = "Fatura Pensão + Extras ($mKey) - ${summary.client.name}",
            totalAmount = summary.totalDue,
            status = FinancialStatus.PENDENTE.name,
            paymentMethod = "Boleto/PIX",
            allocationType = if (summary.horses.size == 1) AllocationType.CAVALO_UNICO.name else AllocationType.GRUPO_CAVALOS.name,
            horseIds = summary.horses.map { it.id },
            horseNamesSummary = summary.horses.joinToString(", ") { it.name }.ifBlank { summary.client.name },
            clientId = summary.client.id,
            clientName = summary.client.name,
            monthKey = mKey,
            dateMillis = now,
            notes = "Base R$ ${"%.2f".format(summary.baseFees)} + Extras R$ ${"%.2f".format(summary.extraExpenses)}"
        )
        launchMutation("Fatura mensal gerada em Contas a Receber!") {
            repository.addFinancialEntry(org, entry)
        }
    }

    fun addReproductionRecord(record: ReproductionRecord) {
        val org = activeOrg.value ?: return
        launchMutation("Evento reprodutivo registrado.") {
            repository.addReproductionRecord(org, record)
        }
    }

    fun addTrainingRecord(record: TrainingRecord, alsoCreateExpense: Boolean) {
        val org = activeOrg.value ?: return
        launchMutation("Treino/prova registrado!") {
            repository.addTrainingRecord(org, record, alsoCreateExpense)
        }
    }

    fun reportIncident(incident: StableIncident, updateHorseLocation: Boolean) {
        val org = activeOrg.value ?: return
        val fromLoc = horses.value.firstOrNull { it.id == incident.horseId }?.location ?: ""
        launchMutation("Ocorrência registrada na cocheira.") {
            repository.reportIncident(org, incident, updateHorseLocation, fromLoc)
        }
    }

    fun resolveIncident(incidentId: String) {
        val org = activeOrg.value ?: return
        launchMutation("Ocorrência marcada como resolvida.") {
            repository.resolveIncident(org.id, incidentId)
        }
    }

    fun addMaintenanceTask(task: MaintenanceTask) {
        val org = activeOrg.value ?: return
        launchMutation("Demanda de manutenção registrada!") {
            repository.addMaintenanceTask(org, task)
        }
    }

    fun updateMaintenanceStatus(task: MaintenanceTask, newStatus: MaintenanceStatus, actorName: String) {
        val org = activeOrg.value ?: return
        launchMutation("Manutenção atualizada para ${newStatus.label}.") {
            repository.updateMaintenanceStatus(org, task, newStatus, actorName)
        }
    }

    fun resetAiState() {
        _aiTaskState.value = AiTaskState.Idle
    }

    fun analyzeReceipt(bitmap: Bitmap) {
        viewModelScope.launch {
            _aiTaskState.value = AiTaskState.Loading
            try {
                val res = EquiAiAssistant.analyzeReceiptImage(
                    bitmap = bitmap,
                    horseNames = horses.value.map { it.name },
                    feedNames = feedItems.value.map { it.name }
                )
                _aiTaskState.value = AiTaskState.ReceiptSuccess(res)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "analyzeReceipt failed", e)
                _aiTaskState.value = AiTaskState.Error(e.localizedMessage ?: "Falha ao analisar nota fiscal.")
            }
        }
    }

    fun parseFieldCommand(text: String) {
        viewModelScope.launch {
            _aiTaskState.value = AiTaskState.Loading
            try {
                val actions = EquiAiAssistant.parseNaturalFieldCommand(
                    commandText = text,
                    horseNames = horses.value.map { it.name },
                    feedNames = feedItems.value.map { it.name }
                )
                _aiTaskState.value = AiTaskState.CommandSuccess(actions)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "parseFieldCommand failed", e)
                _aiTaskState.value = AiTaskState.Error(e.localizedMessage ?: "Falha ao interpretar comando.")
            }
        }
    }

    fun applyReceiptAnalysis(
        result: ReceiptAnalysisResult,
        alsoAddStock: Boolean,
        actorName: String,
        selectedHorseId: String? = null
    ) {
        val org = activeOrg.value ?: return
        launchMutation("Nota lançada no Financeiro!") {
            val matchedHorse = if (!selectedHorseId.isNullOrBlank()) {
                horses.value.firstOrNull { it.id == selectedHorseId }
            } else {
                horses.value.firstOrNull {
                    result.suggestedHorseName.isNotBlank() && it.name.equals(result.suggestedHorseName.trim(), ignoreCase = true)
                }
            }
            val receiptMillis = EquiAiAssistant.parseIsoDateToMillis(result.receiptDateIso)
                ?: System.currentTimeMillis()
            val entry = FinancialEntry(
                entryType = result.entryType,
                category = result.category,
                description = buildString {
                    append(result.description)
                    if (result.invoiceNumber.isNotBlank()) append(" (NF ${result.invoiceNumber})")
                },
                totalAmount = result.totalAmount,
                status = FinancialStatus.PAGO.name,
                paymentMethod = "Nota/Recibo OCR",
                allocationType = if (matchedHorse != null) AllocationType.CAVALO_UNICO.name else AllocationType.CUSTO_GERAL.name,
                horseIds = if (matchedHorse != null) listOf(matchedHorse.id) else emptyList(),
                horseNamesSummary = matchedHorse?.name ?: result.supplier.ifBlank { "Custo Geral" },
                monthKey = EquiRepository.currentMonthKey(receiptMillis),
                dateMillis = receiptMillis,
                notes = buildString {
                    if (result.supplier.isNotBlank()) append("Fornecedor: ${result.supplier}")
                    if (result.receiptDateIso.isNotBlank()) {
                        if (isNotEmpty()) append(" • ")
                        append("Emissão: ${result.receiptDateIso}")
                    }
                }
            )
            val finRes = repository.addFinancialEntry(org, entry)
            if (finRes.isFailure) return@launchMutation finRes

            if (alsoAddStock && result.itemName.isNotBlank() && result.quantity > 0.0) {
                val matchedFeed = feedItems.value.firstOrNull {
                    it.name.contains(result.itemName, ignoreCase = true) ||
                        result.itemName.contains(it.name, ignoreCase = true)
                }
                val unitPrice = if (result.quantity > 0.0) result.totalAmount / result.quantity else 0.0
                if (matchedFeed != null) {
                    repository.recordFeedPurchase(
                        org = org,
                        item = matchedFeed,
                        addedQty = result.quantity,
                        unitPrice = unitPrice,
                        supplier = result.supplier,
                        invoice = result.invoiceNumber,
                        batchNumber = result.batchNumber,
                        expiryDateMillis = null,
                        registerExpense = false,
                        actorName = actorName
                    )
                } else {
                    val cat = when (result.category) {
                        FinancialCategory.SUPLEMENTOS.name -> FeedCategory.SUPLEMENTO.name
                        FinancialCategory.VETERINARIO.name -> FeedCategory.MEDICAMENTO.name
                        else -> FeedCategory.RACAO.name
                    }
                    repository.addFeedItem(
                        org,
                        FeedItem(
                            name = result.itemName,
                            category = cat,
                            unit = result.unit,
                            stockQty = result.quantity,
                            minStockQty = (result.quantity * 0.25).coerceAtLeast(1.0),
                            avgUnitPrice = unitPrice,
                            lastSupplier = result.supplier,
                            lastInvoice = result.invoiceNumber,
                            batchNumber = result.batchNumber
                        )
                    )
                }
            }
            Result.success(Unit)
        }
    }

    fun applyParsedFieldActions(actions: List<ParsedFieldAction>, actorName: String) {
        val org = activeOrg.value ?: return
        if (actions.isEmpty()) return
        launchMutation("${actions.size} registro(s) aplicado(s) via IA!") {
            val now = System.currentTimeMillis()
            actions.forEach { act ->
                val horse = horses.value.firstOrNull {
                    act.horseName.isNotBlank() && (
                        it.name.equals(act.horseName.trim(), ignoreCase = true) ||
                            it.name.contains(act.horseName.trim(), ignoreCase = true)
                        )
                } ?: horses.value.firstOrNull()

                when (act.kind) {
                    ParsedFieldActionKind.HEALTH_RECORD -> {
                        if (horse != null) {
                            val rType = when {
                                act.category.contains("VERM", ignoreCase = true) -> HealthRecordType.VERMIFUGO
                                act.category.contains("AIE", ignoreCase = true) -> HealthRecordType.EXAME_AIE
                                act.category.contains("MORMO", ignoreCase = true) -> HealthRecordType.EXAME_MORMO
                                act.category.contains("FERR", ignoreCase = true) -> HealthRecordType.FERRAGEAMENTO
                                else -> HealthRecordType.VACINA
                            }
                            repository.addHealthRecord(
                                org,
                                HealthRecord(
                                    horseId = horse.id,
                                    horseName = horse.name,
                                    recordType = rType.name,
                                    title = act.title,
                                    productOrDetail = act.detail,
                                    professional = actorName,
                                    appliedDateMillis = now,
                                    cost = act.amount
                                ),
                                alsoCreateExpense = act.amount > 0.0
                            )
                        }
                    }

                    ParsedFieldActionKind.FEED_EXTRA -> {
                        if (horse != null) {
                            val feed = feedItems.value.firstOrNull {
                                act.feedItemName.isNotBlank() && it.name.contains(act.feedItemName, ignoreCase = true)
                            } ?: feedItems.value.firstOrNull()
                            val qty = act.quantity.takeIf { it > 0.0 } ?: 1.0
                            if (feed != null) {
                                val syntheticDiet = DietPlan(
                                    horseId = horse.id,
                                    horseName = horse.name,
                                    feedItemId = feed.id,
                                    feedItemName = feed.name,
                                    unit = feed.unit,
                                    morningQty = qty,
                                    afternoonQty = qty,
                                    nightQty = qty,
                                    active = true
                                )
                                repository.confirmFeeding(org, syntheticDiet, feed, FeedingPeriod.TARDE, actorName)
                            }
                        }
                    }

                    ParsedFieldActionKind.FINANCIAL_ENTRY -> {
                        val finCat = runCatching { FinancialCategory.valueOf(act.category) }
                            .getOrDefault(FinancialCategory.OUTROS)
                        repository.addFinancialEntry(
                            org,
                            FinancialEntry(
                                entryType = FinancialEntryType.DESPESA.name,
                                category = finCat.name,
                                description = act.title + if (act.detail.isNotBlank()) " - ${act.detail}" else "",
                                totalAmount = act.amount.coerceAtLeast(1.0),
                                status = FinancialStatus.PAGO.name,
                                allocationType = if (horse != null && act.horseName.isNotBlank()) AllocationType.CAVALO_UNICO.name else AllocationType.CUSTO_GERAL.name,
                                horseIds = if (horse != null && act.horseName.isNotBlank()) listOf(horse.id) else emptyList(),
                                horseNamesSummary = horse?.name ?: "Custo Geral",
                                monthKey = EquiRepository.currentMonthKey(now),
                                dateMillis = now
                            )
                        )
                    }

                    ParsedFieldActionKind.MAINTENANCE -> {
                        val area = runCatching { MaintenanceArea.valueOf(act.category) }
                            .getOrDefault(MaintenanceArea.CERCA)
                        repository.addMaintenanceTask(
                            org,
                            MaintenanceTask(
                                title = act.title,
                                area = area.name,
                                priority = MaintenancePriority.ALTA.name,
                                status = MaintenanceStatus.ABERTO.name,
                                description = act.detail,
                                reportedBy = actorName
                            )
                        )
                    }

                    ParsedFieldActionKind.INCIDENT -> {
                        if (horse != null) {
                            repository.reportIncident(
                                org,
                                StableIncident(
                                    horseId = horse.id,
                                    horseName = horse.name,
                                    incidentType = IncidentType.OBSERVACAO.name,
                                    description = "${act.title}: ${act.detail}".trim(':', ' '),
                                    reportedBy = actorName,
                                    resolved = false
                                ),
                                updateHorseLocation = false
                            )
                        }
                    }
                }
            }
            Result.success(Unit)
        }
    }

    fun syncPendingWritesNow() {
        launchMutation("Todos os registros pendentes foram sincronizados!") {
            repository.waitForPendingSync()
        }
    }

    private fun launchMutation(successMsg: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _isMutating.value = true
            try {
                val result = block()
                result.onSuccess {
                    val finalMsg = if (isOnlineProvider()) {
                        successMsg
                    } else {
                        "$successMsg (Salvo offline — sincronizará ao reconectar)"
                    }
                    _snackbarEvents.emit(finalMsg)
                }.onFailure { err ->
                    _snackbarEvents.emit(err.localizedMessage ?: "Erro ao salvar operação.")
                }
            } finally {
                _isMutating.value = false
            }
        }
    }

    private fun <T> orgStream(provider: (Organization) -> Flow<List<T>>): StateFlow<List<T>> =
        activeOrg
            .flatMapLatest { org ->
                if (org == null) flowOf(emptyList())
                else provider(org).safeListCatch("org_subcollection")
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private fun <T> Flow<List<T>>.safeListCatch(label: String): Flow<List<T>> =
        this.catch { error ->
            val firestoreError = unwrapFirestoreException(error)
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing $label", firestoreError ?: error)
            emit(emptyList())
        }

    private fun unwrapFirestoreException(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    private fun computeDashboardSummary(
        horseList: List<Horse>,
        healthList: List<HealthRecord>,
        feedList: List<FeedItem>,
        finList: List<FinancialEntry>,
        incList: List<StableIncident>,
        maintList: List<MaintenanceTask>
    ): DashboardSummary {
        val now = System.currentTimeMillis()
        val dayMs = 86_400_000L
        val activeHorses = horseList.filter { it.status != HorseStatus.INATIVO.name }
        val activeCount = activeHorses.size

        val activeFinList = finList.filter { !it.reversed }
        val currentMonth = EquiRepository.currentMonthKey(now)
        val currentMonthEntries = activeFinList.filter { it.monthKey == currentMonth }
        val monthlyExpense = currentMonthEntries
            .filter { it.entryType == FinancialEntryType.DESPESA.name }
            .sumOf { it.totalAmount }
        val monthlyRevenue = currentMonthEntries
            .filter { it.entryType == FinancialEntryType.RECEITA.name }
            .sumOf { it.totalAmount }
        val avgPerHorse = if (activeCount > 0) monthlyExpense / activeCount else 0.0

        // Alerts engine
        val alerts = mutableListOf<DashboardAlert>()
        val fmtBr = SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("pt-BR"))
        healthList.forEach { rec ->
            val due = rec.nextDueDateMillis ?: return@forEach
            val daysRemaining = ((due - now) / dayMs).toInt()
            val dueStr = fmtBr.format(Date(due))
            val type = HealthRecordType.fromRaw(rec.recordType)
            when (type) {
                HealthRecordType.EXAME_AIE, HealthRecordType.EXAME_MORMO -> {
                    if (daysRemaining <= 15) {
                        val sev = if (daysRemaining <= 0) AlertSeverity.CRITICAL else AlertSeverity.WARNING
                        val badge = if (daysRemaining < 0) "VENCIDO ${-daysRemaining}d" else if (daysRemaining == 0) "HOJE" else "${daysRemaining}d"
                        alerts += DashboardAlert(
                            id = "gta_${rec.id}",
                            kind = AlertKind.GTA_AIE_MORMO,
                            severity = sev,
                            title = "${type.label} • ${rec.horseName}",
                            subtitle = if (daysRemaining <= 0) "Vencido em $dueStr! Trânsito/GTA bloqueado." else "Vence em $dueStr (validade 60 dias).",
                            badgeText = badge
                        )
                    }
                }
                HealthRecordType.VACINA, HealthRecordType.VERMIFUGO -> {
                    if (daysRemaining <= 15) {
                        val sev = if (daysRemaining <= 0) AlertSeverity.CRITICAL else AlertSeverity.WARNING
                        val badge = if (daysRemaining < 0) "ATRASADO ${-daysRemaining}d" else "${daysRemaining}d"
                        alerts += DashboardAlert(
                            id = "vac_${rec.id}",
                            kind = AlertKind.VACINA_VERMIFUGO,
                            severity = sev,
                            title = "${rec.title} • ${rec.horseName}",
                            subtitle = "Reforço em $dueStr (${rec.productOrDetail.ifBlank { type.label }})",
                            badgeText = badge
                        )
                    }
                }
                HealthRecordType.FERRAGEAMENTO -> {
                    if (daysRemaining <= 7) {
                        val sev = if (daysRemaining <= 0) AlertSeverity.CRITICAL else AlertSeverity.WARNING
                        val badge = if (daysRemaining < 0) "ATRASADO ${-daysRemaining}d" else "${daysRemaining}d"
                        alerts += DashboardAlert(
                            id = "fer_${rec.id}",
                            kind = AlertKind.FERRAGEAMENTO,
                            severity = sev,
                            title = "Ferrageamento • ${rec.horseName}",
                            subtitle = "Previsto para $dueStr • ${rec.professional.ifBlank { "Ferrador" }}",
                            badgeText = badge
                        )
                    }
                }
                else -> {}
            }
        }

        feedList.filter { it.stockQty <= it.minStockQty }.forEach { item ->
            val pct = if (item.minStockQty > 0) ((item.stockQty / item.minStockQty) * 100).toInt().coerceAtMost(100) else 0
            alerts += DashboardAlert(
                id = "stk_${item.id}",
                kind = AlertKind.ESTOQUE_CRITICO,
                severity = AlertSeverity.CRITICAL,
                title = "Estoque Crítico • ${item.name}",
                subtitle = "Saldo: ${"%.1f".format(item.stockQty)} ${item.unit} ($pct% do mín. de ${"%.0f".format(item.minStockQty)})",
                badgeText = "REPOR"
            )
        }

        feedList.forEach { item ->
            val exp = item.expiryDateMillis ?: return@forEach
            val days = ((exp - now) / dayMs).toInt()
            if (days <= 30) {
                val sev = if (days <= 0) AlertSeverity.CRITICAL else AlertSeverity.WARNING
                val badge = if (days < 0) "VENCIDO ${-days}d" else if (days == 0) "HOJE" else "${days}d"
                alerts += DashboardAlert(
                    id = "exp_feed_${item.id}",
                    kind = AlertKind.VALIDADE_INSUMO,
                    severity = sev,
                    title = "Validade • ${item.name}",
                    subtitle = "Lote ${item.batchNumber.ifBlank { "-" }} • Validade: ${fmtBr.format(Date(exp))}",
                    badgeText = badge
                )
            }
        }

        healthList.forEach { rec ->
            val exp = rec.batchExpiryMillis ?: return@forEach
            val days = ((exp - now) / dayMs).toInt()
            if (days <= 30) {
                val sev = if (days <= 0) AlertSeverity.CRITICAL else AlertSeverity.WARNING
                val badge = if (days < 0) "VENCIDO ${-days}d" else if (days == 0) "HOJE" else "${days}d"
                alerts += DashboardAlert(
                    id = "exp_hr_${rec.id}",
                    kind = AlertKind.VALIDADE_INSUMO,
                    severity = sev,
                    title = "Lote ${rec.batch.ifBlank { rec.productOrDetail }} • ${rec.title}",
                    subtitle = "Validade do produto: ${fmtBr.format(Date(exp))}",
                    badgeText = badge
                )
            }
        }

        incList.filter { !it.resolved }.forEach { inc ->
            alerts += DashboardAlert(
                id = "inc_${inc.id}",
                kind = AlertKind.OCORRENCIA_BAIA,
                severity = AlertSeverity.INFO,
                title = "Cocheira • ${inc.horseName}",
                subtitle = inc.description,
                badgeText = "ABERTO"
            )
        }

        maintList.filter { it.status != MaintenanceStatus.RESOLVIDO.name }.forEach { task ->
            val priority = MaintenancePriority.fromRaw(task.priority)
            val sev = when (priority) {
                MaintenancePriority.URGENTE -> AlertSeverity.CRITICAL
                MaintenancePriority.ALTA -> AlertSeverity.WARNING
                else -> AlertSeverity.INFO
            }
            alerts += DashboardAlert(
                id = "maint_${task.id}",
                kind = AlertKind.MANUTENCAO_ESTRUTURA,
                severity = sev,
                title = "${MaintenanceArea.fromRaw(task.area).label} • ${task.title}",
                subtitle = task.description.ifBlank { "Responsável: ${task.assignedTo.ifBlank { task.reportedBy }}" },
                badgeText = priority.label.uppercase()
            )
        }

        val sortedAlerts = alerts.sortedBy { it.severity.ordinal }

        // Donut Slices for current month expenses
        val expenseByCategory = currentMonthEntries
            .filter { it.entryType == FinancialEntryType.DESPESA.name }
            .groupBy { FinancialCategory.fromRaw(it.category) }
            .mapValues { (_, list) -> list.sumOf { it.totalAmount } }
            .filterValues { it > 0.0 }

        val palette = mapOf(
            FinancialCategory.RACAO to SolarYellow,
            FinancialCategory.VETERINARIO to CrimsonAlert,
            FinancialCategory.FERRAGEAMENTO to SaddleLeather,
            FinancialCategory.SUPLEMENTOS to SuccessEmerald,
            FinancialCategory.PROVA_FRETE to AmberGold,
            FinancialCategory.MANUTENCAO to Color(0xFF38BDF8),
            FinancialCategory.PENSAO to Color(0xFFA855F7),
            FinancialCategory.OUTROS to Color(0xFF9CA3AF)
        )
        val totalCat = expenseByCategory.values.sum().coerceAtLeast(1.0)
        val slices = expenseByCategory.entries
            .sortedByDescending { it.value }
            .map { (cat, amount) ->
                ExpenseSlice(
                    category = cat,
                    amount = amount,
                    percentage = (amount / totalCat).toFloat(),
                    color = palette[cat] ?: SolarYellow
                )
            }

        // 6-month Bar Chart
        val fmtKey = SimpleDateFormat("yyyy-MM", Locale.US)
        val fmtLabel = SimpleDateFormat("MMM", Locale.forLanguageTag("pt-BR"))
        val cal = Calendar.getInstance()
        val divisor = activeCount.coerceAtLeast(1)
        val bars = (5 downTo 0).map { ago ->
            cal.timeInMillis = now
            cal.add(Calendar.MONTH, -ago)
            val mKey = fmtKey.format(cal.time)
            val mLabel = fmtLabel.format(cal.time).replaceFirstChar { it.uppercase() }.take(3)
            val exp = activeFinList
                .filter { it.monthKey == mKey && it.entryType == FinancialEntryType.DESPESA.name }
                .sumOf { it.totalAmount }
            MonthlyCostBar(
                monthKey = mKey,
                label = mLabel,
                totalExpense = exp,
                costPerHorse = exp / divisor
            )
        }

        return DashboardSummary(
            activeHorsesCount = activeCount,
            totalHorsesCount = horseList.size,
            monthlyExpense = monthlyExpense,
            monthlyRevenue = monthlyRevenue,
            netBalance = monthlyRevenue - monthlyExpense,
            avgCostPerHorse = avgPerHorse,
            alerts = sortedAlerts,
            expenseSlices = slices,
            monthlyCostBars = bars
        )
    }

    private companion object {
        const val TAG = "EquiViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
