package com.example.data

import android.content.Context
import com.example.R
import com.example.model.*
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class EquiRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val isNetworkOnline: () -> Boolean = { true }
) {
    constructor(context: Context) : this(
        db = provideFirestore(context),
        isNetworkOnline = NetworkConnectivityObserver(context)::isCurrentlyOnline
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "Usuário precisa estar autenticado com Google." }
        return uid
    }

    /**
     * Firestore writes persist synchronously into the local disk cache (PersistentCacheSettings)
     * before the returned Task resolves on the server. When offline or on a weak rural signal,
     * bounding the server-ack wait prevents the UI from hanging while keeping the write queued
     * for automatic synchronization as soon as connectivity returns.
     */
    private suspend fun awaitWriteTask(task: Task<Void>) {
        val timeoutMs = if (isNetworkOnline()) 3500L else 250L
        withTimeoutOrNull(timeoutMs) {
            task.await()
        }
    }

    suspend fun waitForPendingSync(): Result<Unit> = try {
        requireUserId()
        val synced = withTimeoutOrNull(12_000L) {
            db.waitForPendingWrites().await()
            true
        } ?: false
        if (synced) Result.success(Unit)
        else Result.failure(IllegalStateException("Sem sinal estável no momento. Os dados continuam salvos no cache offline."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun syncCurrentUserProfile(activeOrgId: String? = null): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Não autenticado"))
        val docRef = db.collection(COL_USUARIOS).document(user.uid)
        return try {
            val snap = docRef.get().await()
            val safeName = (user.displayName?.takeIf { it.isNotBlank() } ?: "Gestor").take(100)
            val safeEmail = (user.email ?: "").take(150)
            if (snap.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!activeOrgId.isNullOrBlank()) {
                    updates["activeOrgId"] = activeOrgId.take(128)
                }
                docRef.update(updates).await()
            } else {
                val profile = UserProfile(
                    userId = user.uid,
                    displayName = safeName,
                    email = safeEmail,
                    activeOrgId = activeOrgId
                )
                docRef.set(profile.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    private fun <T> observeMemberCollection(
        orgId: String,
        collectionName: String,
        clazz: Class<T>,
        filterField: String = "memberUids"
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        require(orgId.isNotBlank()) { "orgId obrigatório" }
        val path = "$COL_ORGANIZACOES/$orgId/$collectionName"
        emitAll(
            db.collection(COL_ORGANIZACOES).document(orgId).collection(collectionName)
                .whereArrayContains(filterField, uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeOrganizations(): Flow<List<Organization>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection(COL_ORGANIZACOES)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Organization::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, COL_ORGANIZACOES)
                    }
                    throw error
                }
        )
    }

    fun observeMembers(orgId: String): Flow<List<TeamMember>> =
        observeMemberCollection(orgId, COL_USUARIOS, TeamMember::class.java)

    fun observeHorses(orgId: String): Flow<List<Horse>> =
        observeMemberCollection(orgId, COL_CAVALOS, Horse::class.java)

    fun observeHealthRecords(orgId: String): Flow<List<HealthRecord>> =
        observeMemberCollection(orgId, COL_REGISTROS_SAUDE, HealthRecord::class.java)

    fun observeFeedItems(orgId: String): Flow<List<FeedItem>> =
        observeMemberCollection(orgId, COL_ESTOQUE_INSUMOS, FeedItem::class.java)

    fun observeDiets(orgId: String): Flow<List<DietPlan>> =
        observeMemberCollection(orgId, COL_DIETAS, DietPlan::class.java)

    fun observeFeedLogs(orgId: String): Flow<List<FeedLog>> =
        observeMemberCollection(orgId, COL_REGISTROS_TRATO, FeedLog::class.java)

    fun observeFinancialEntries(orgId: String): Flow<List<FinancialEntry>> =
        observeMemberCollection(orgId, COL_MOVIMENTACOES_FINANCEIRAS, FinancialEntry::class.java, filterField = "financeViewerUids")

    fun observeBoardingClients(orgId: String): Flow<List<BoardingClient>> =
        observeMemberCollection(orgId, COL_CLIENTES_PENSAO, BoardingClient::class.java, filterField = "financeViewerUids")

    fun observeReproductionRecords(orgId: String): Flow<List<ReproductionRecord>> =
        observeMemberCollection(orgId, COL_REPRODUCAO, ReproductionRecord::class.java)

    fun observeTrainingRecords(orgId: String): Flow<List<TrainingRecord>> =
        observeMemberCollection(orgId, COL_TREINOS, TrainingRecord::class.java)

    fun observeIncidents(orgId: String): Flow<List<StableIncident>> =
        observeMemberCollection(orgId, COL_OCORRENCIAS, StableIncident::class.java)

    fun observeHorseMovements(orgId: String): Flow<List<HorseMovement>> =
        observeMemberCollection(orgId, COL_MOVIMENTACOES_CAVALOS, HorseMovement::class.java)

    fun observeMaintenanceTasks(orgId: String): Flow<List<MaintenanceTask>> =
        observeMemberCollection(orgId, COL_MANUTENCAO, MaintenanceTask::class.java)

    fun observeAuditLogs(orgId: String): Flow<List<AuditLogEntry>> =
        observeMemberCollection(orgId, COL_AUDITORIA, AuditLogEntry::class.java)

    private fun observeCollectionPendingWrites(
        orgId: String,
        collectionName: String,
        categoryLabel: String,
        filterField: String = "memberUids",
        labelExtractor: (DocumentSnapshot) -> String
    ): Flow<List<PendingSyncItem>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection(COL_ORGANIZACOES).document(orgId).collection(collectionName)
                .whereArrayContains(filterField, uid)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    snapshot.documents
                        .filter { it.metadata.hasPendingWrites() }
                        .map { doc ->
                            PendingSyncItem(
                                id = "${collectionName}_${doc.id}",
                                categoryLabel = categoryLabel,
                                description = labelExtractor(doc).ifBlank { doc.id }
                            )
                        }
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    emit(emptyList())
                }
        )
    }

    fun observePendingSyncItems(orgId: String, includeFinance: Boolean): Flow<List<PendingSyncItem>> {
        val horsesPending = observeCollectionPendingWrites(orgId, COL_CAVALOS, "Plantel") { doc ->
            doc.getString("name") ?: "Cavalo"
        }
        val healthPending = observeCollectionPendingWrites(orgId, COL_REGISTROS_SAUDE, "Saúde") { doc ->
            "${doc.getString("title") ?: "Registro"} (${doc.getString("horseName") ?: ""})"
        }
        val feedPending = observeCollectionPendingWrites(orgId, COL_REGISTROS_TRATO, "Trato") { doc ->
            "${doc.getString("horseName") ?: ""} • ${doc.getString("feedItemName") ?: ""}"
        }
        val incidentsPending = observeCollectionPendingWrites(orgId, COL_OCORRENCIAS, "Ocorrência") { doc ->
            "${doc.getString("horseName") ?: ""}: ${doc.getString("description") ?: ""}"
        }
        val maintenancePending = observeCollectionPendingWrites(orgId, COL_MANUTENCAO, "Estrutura") { doc ->
            doc.getString("title") ?: "Manutenção"
        }
        val movementsPending = observeCollectionPendingWrites(orgId, COL_MOVIMENTACOES_CAVALOS, "Movimentação") { doc ->
            "${doc.getString("horseName") ?: ""} -> ${doc.getString("toLocation") ?: ""}"
        }
        val financePending = if (includeFinance) {
            observeCollectionPendingWrites(orgId, COL_MOVIMENTACOES_FINANCEIRAS, "Financeiro", "financeViewerUids") { doc ->
                doc.getString("description") ?: "Movimentação"
            }
        } else {
            flowOf(emptyList())
        }
        return combine(
            horsesPending,
            healthPending,
            feedPending,
            incidentsPending,
            maintenancePending,
            movementsPending,
            financePending
        ) { arrays ->
            arrays.flatMap { it }
        }
    }

    suspend fun createOrganization(
        name: String,
        type: OrgType,
        city: String,
        withDemoData: Boolean
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Não autenticado"))
        val user = auth.currentUser
        val docRef = db.collection(COL_ORGANIZACOES).document()
        return try {
            val cleanName = name.trim().take(100)
            require(cleanName.length >= 2) { "Informe o nome da propriedade (mín. 2 caracteres)." }
            val org = Organization(
                ownerId = uid,
                name = cleanName,
                type = type.name,
                city = city.trim().take(80),
                memberUids = listOf(uid),
                financeViewerUids = listOf(uid)
            )
            docRef.set(org.toCreateMap()).await()

            val memberDoc = db.collection(COL_ORGANIZACOES).document(docRef.id)
                .collection(COL_USUARIOS).document(uid)
            val ownerMember = TeamMember(
                orgId = docRef.id,
                ownerId = uid,
                memberUid = uid,
                displayName = (user?.displayName?.takeIf { it.isNotBlank() } ?: "Proprietário").take(100),
                email = (user?.email ?: "").take(150),
                role = AppRole.ADMIN.name,
                memberUids = listOf(uid)
            )
            memberDoc.set(ownerMember.toCreateMap()).await()

            syncCurrentUserProfile(activeOrgId = docRef.id)

            if (withDemoData) {
                EquiSeedData.seedRealisticHaras(
                    db = db,
                    orgId = docRef.id,
                    ownerId = uid,
                    memberUids = listOf(uid),
                    financeViewerUids = listOf(uid)
                )
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun seedDemoForOrg(org: Organization): Result<Unit> {
        return try {
            val uid = requireUserId()
            EquiSeedData.seedRealisticHaras(
                db = db,
                orgId = org.id,
                ownerId = org.ownerId.ifBlank { uid },
                memberUids = org.memberUids.ifEmpty { listOf(uid) },
                financeViewerUids = org.financeViewerUids.ifEmpty { listOf(uid) }
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$COL_ORGANIZACOES/${org.id}")
            Result.failure(e)
        }
    }

    suspend fun saveTeamMember(org: Organization, displayName: String, email: String, role: AppRole): Result<Unit> {
        val docRef = db.collection(COL_ORGANIZACOES).document(org.id).collection(COL_USUARIOS).document()
        return try {
            requireUserId()
            require(displayName.trim().isNotEmpty()) { "Nome do membro obrigatório." }
            val member = TeamMember(
                orgId = org.id,
                ownerId = org.ownerId,
                memberUid = docRef.id,
                displayName = displayName.trim().take(100),
                email = email.trim().take(150),
                role = role.name,
                memberUids = org.memberUids
            )
            docRef.set(member.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateTeamMemberRole(orgId: String, memberId: String, role: AppRole): Result<Unit> {
        val docRef = db.collection(COL_ORGANIZACOES).document(orgId).collection(COL_USUARIOS).document(memberId)
        return try {
            requireUserId()
            docRef.update(
                mapOf(
                    "role" to role.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun createTeamInviteCode(org: Organization, role: AppRole): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Não autenticado"))
        val code = "EQG-${(1000..9999).random()}"
        val docRef = db.collection(COL_CONVITES).document(code)
        return try {
            val invite = OrgInvite(
                orgId = org.id,
                orgName = org.name,
                ownerId = org.ownerId.ifBlank { uid },
                role = role.name,
                active = true
            )
            docRef.set(invite.toCreateMap()).await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun redeemInviteCode(rawCode: String): Result<String> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Faça login com Google antes de usar o código."))
        val uid = user.uid
        val code = rawCode.trim().uppercase()
        if (!code.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) {
            return Result.failure(IllegalArgumentException("Código de convite inválido (use letras, números ou hífen)."))
        }
        val inviteRef = db.collection(COL_CONVITES).document(code)
        return try {
            val inviteSnap = inviteRef.get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalStateException("Código '$code' não encontrado ou expirado."))
            }
            val invite = inviteSnap.toObject(OrgInvite::class.java)
                ?: return Result.failure(IllegalStateException("Convite inválido."))
            if (!invite.active || invite.orgId.isBlank()) {
                return Result.failure(IllegalStateException("Este código de convite não está mais ativo."))
            }

            val orgRef = db.collection(COL_ORGANIZACOES).document(invite.orgId)
            val inviteRole = AppRole.fromRaw(invite.role)
            val updateMap = mutableMapOf<String, Any>(
                "memberUids" to FieldValue.arrayUnion(uid),
                "lastInviteCode" to code,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (inviteRole == AppRole.ADMIN) {
                updateMap["financeViewerUids"] = FieldValue.arrayUnion(uid)
            }
            orgRef.update(updateMap).await()

            val orgSnap = orgRef.get().await()
            val org = orgSnap.toObject(Organization::class.java)
                ?: return Result.failure(IllegalStateException("Propriedade vinculada não encontrada."))

            val memberDoc = orgRef.collection(COL_USUARIOS).document(uid)
            val memberSnap = memberDoc.get().await()
            if (!memberSnap.exists()) {
                val newMember = TeamMember(
                    orgId = invite.orgId,
                    ownerId = org.ownerId.ifBlank { invite.ownerId },
                    memberUid = uid,
                    displayName = (user.displayName?.takeIf { it.isNotBlank() } ?: "Colaborador").take(100),
                    email = (user.email ?: "").take(150),
                    role = inviteRole.name,
                    memberUids = org.memberUids.ifEmpty { listOf(uid) }
                )
                memberDoc.set(newMember.toCreateMap()).await()
            }
            syncCurrentUserProfile(activeOrgId = invite.orgId)
            Result.success(invite.orgName)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, inviteRef.path)
            Result.failure(e)
        }
    }

    suspend fun addHorse(
        org: Organization,
        horse: Horse,
        responsibleName: String = "Equipe"
    ): Result<String> {
        val orgRef = db.collection(COL_ORGANIZACOES).document(org.id)
        val docRef = orgRef.collection(COL_CAVALOS).document()
        return try {
            val uid = requireUserId()
            require(horse.name.trim().isNotEmpty()) { "Nome do animal é obrigatório." }
            val safeActor = responsibleName.trim().ifBlank { auth.currentUser?.displayName ?: "Equipe" }.take(100)
            val now = System.currentTimeMillis()
            val batch = db.batch()
            val payload = horse.copy(
                orgId = org.id,
                organization_id = org.id,
                ownerId = org.ownerId,
                memberUids = org.memberUids
            ).toCreateMap()
            batch.set(docRef, payload)

            val movementRef = orgRef.collection(COL_MOVIMENTACOES_CAVALOS).document()
            val movement = HorseMovement(
                orgId = org.id,
                ownerId = org.ownerId,
                memberUids = org.memberUids,
                horseId = docRef.id,
                horseName = horse.name.trim().take(80),
                movementType = HorseMovementType.ENTRADA.name,
                fromLocation = "",
                toLocation = horse.location.trim().take(80),
                statusLabel = HorseStatus.fromRaw(horse.status).label,
                responsibleName = safeActor,
                reason = "Cadastro inicial no plantel",
                movementDateMillis = now
            )
            batch.set(movementRef, movement.toCreateMap())

            val auditRef = orgRef.collection(COL_AUDITORIA).document()
            val audit = AuditLogEntry(
                orgId = org.id,
                ownerId = org.ownerId,
                memberUids = org.memberUids,
                actionType = "CADASTRO_CAVALO",
                entityLabel = horse.name.trim().take(80),
                summary = "Entrada no plantel • Local: ${horse.location.ifBlank { "Sem baia" }}",
                actorName = safeActor,
                actorUid = uid,
                reason = "Cadastro inicial",
                eventDateMillis = now
            )
            batch.set(auditRef, audit.toCreateMap())
            awaitWriteTask(batch.commit())
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun recordHorseMovement(
        org: Organization,
        horse: Horse,
        movementType: HorseMovementType,
        toLocation: String,
        newStatus: HorseStatus,
        responsibleName: String,
        reason: String
    ): Result<Unit> {
        val orgRef = db.collection(COL_ORGANIZACOES).document(org.id)
        val horseRef = orgRef.collection(COL_CAVALOS).document(horse.id)
        return try {
            val uid = requireUserId()
            val safeLoc = toLocation.trim().take(80)
            val safeActor = responsibleName.trim().ifBlank { auth.currentUser?.displayName ?: "Equipe" }.take(100)
            val safeReason = reason.trim().ifBlank { movementType.label }.take(300)
            val now = System.currentTimeMillis()
            val batch = db.batch()

            batch.update(
                horseRef,
                mapOf(
                    "location" to safeLoc,
                    "status" to newStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            val movRef = orgRef.collection(COL_MOVIMENTACOES_CAVALOS).document()
            val mov = HorseMovement(
                orgId = org.id,
                ownerId = org.ownerId,
                memberUids = org.memberUids,
                horseId = horse.id,
                horseName = horse.name.take(80),
                movementType = movementType.name,
                fromLocation = horse.location.take(80),
                toLocation = safeLoc,
                statusLabel = newStatus.label,
                responsibleName = safeActor,
                reason = safeReason,
                movementDateMillis = now
            )
            batch.set(movRef, mov.toCreateMap())

            val auditRef = orgRef.collection(COL_AUDITORIA).document()
            val audit = AuditLogEntry(
                orgId = org.id,
                ownerId = org.ownerId,
                memberUids = org.memberUids,
                actionType = "MOVIMENTACAO",
                entityLabel = horse.name.take(80),
                summary = "${movementType.label}: ${horse.location.ifBlank { "-" }} -> ${safeLoc.ifBlank { "-" }} (${newStatus.label})",
                actorName = safeActor,
                actorUid = uid,
                reason = safeReason.take(200),
                eventDateMillis = now
            )
            batch.set(auditRef, audit.toCreateMap())
            awaitWriteTask(batch.commit())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, horseRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateHorseLocationAndStatus(
        orgId: String,
        horseId: String,
        location: String,
        status: HorseStatus
    ): Result<Unit> {
        val docRef = db.collection(COL_ORGANIZACOES).document(orgId).collection(COL_CAVALOS).document(horseId)
        return try {
            requireUserId()
            awaitWriteTask(
                docRef.update(
                    mapOf(
                        "location" to location.trim().take(80),
                        "status" to status.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateHorsePhoto(orgId: String, horseId: String, photoUri: String): Result<Unit> {
        val docRef = db.collection(COL_ORGANIZACOES).document(orgId).collection(COL_CAVALOS).document(horseId)
        return try {
            requireUserId()
            awaitWriteTask(
                docRef.update(
                    mapOf(
                        "photoUri" to photoUri.take(500),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun addHealthRecord(
        org: Organization,
        record: HealthRecord,
        alsoCreateExpense: Boolean
    ): Result<Unit> {
        val orgRef = db.collection(COL_ORGANIZACOES).document(org.id)
        val recRef = orgRef.collection(COL_REGISTROS_SAUDE).document()
        return try {
            requireUserId()
            require(record.title.trim().isNotEmpty()) { "Título do registro obrigatório." }
            val batch = db.batch()
            val payload = record.copy(
                orgId = org.id,
                ownerId = org.ownerId,
                memberUids = org.memberUids
            ).toCreateMap()
            batch.set(recRef, payload)

            if (alsoCreateExpense && record.cost > 0.0) {
                val finRef = orgRef.collection(COL_MOVIMENTACOES_FINANCEIRAS).document()
                val category = if (record.recordType == HealthRecordType.FERRAGEAMENTO.name) {
                    FinancialCategory.FERRAGEAMENTO.name
                } else {
                    FinancialCategory.VETERINARIO.name
                }
                val entry = FinancialEntry(
                    orgId = org.id,
                    organization_id = org.id,
                    ownerId = org.ownerId,
                    memberUids = org.memberUids,
                    financeViewerUids = org.financeViewerUids,
                    entryType = FinancialEntryType.DESPESA.name,
                    category = category,
                    description = "${record.title} (${record.horseName})",
                    totalAmount = record.cost,
                    status = FinancialStatus.PAGO.name,
                    paymentMethod = "PIX",
                    allocationType = AllocationType.CAVALO_UNICO.name,
                    horseIds = listOf(record.horseId),
                    horseNamesSummary = record.horseName,
                    monthKey = currentMonthKey(record.appliedDateMillis),
                    dateMillis = record.appliedDateMillis,
                    notes = record.professional
                )
                batch.set(finRef, entry.toCreateMap())
            }
            awaitWriteTask(batch.commit())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, recRef.path)
            Result.failure(e)
        }
    }

    suspend fun completeHealthScheduleTask(
        org: Organization,
        record: HealthRecord,
        actorName: String,
        nextBoosterDays: Int? = null
    ): Result<Unit> {
        val orgRef = db.collection(COL_ORGANIZACOES).document(org.id)
        val recRef = orgRef.collection(COL_REGISTROS_SAUDE).document(record.id)
        return try {
            val uid = requireUserId()
            val safeActor = actorName.trim().ifBlank { auth.currentUser?.displayName ?: "Equipe" }.take(100)
            val now = System.currentTimeMillis()
            val nextDueMillis = nextBoosterDays?.takeIf { it > 0 }?.let { now + it.toLong() * 86_400_000L }
            val batch = db.batch()

            if (!record.completed) {
                val updates = mutableMapOf<String, Any>(
                    "completed" to true,
                    "appliedDateMillis" to now,
                    "professional" to record.professional.ifBlank { safeActor }.take(80),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (nextDueMillis != null) {
                    updates["nextDueDateMillis"] = nextDueMillis
                } else {
                    updates["nextDueDateMillis"] = FieldValue.delete()
                }
                batch.update(recRef, updates)
            } else {
                batch.update(
                    recRef,
                    mapOf(
                        "nextDueDateMillis" to FieldValue.delete(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val newRef = orgRef.collection(COL_REGISTROS_SAUDE).document()
                val newRec = record.copy(
                    id = "",
                    orgId = org.id,
                    ownerId = org.ownerId,
                    memberUids = org.memberUids,
                    professional = record.professional.ifBlank { safeActor },
                    appliedDateMillis = now,
                    nextDueDateMillis = nextDueMillis,
                    cost = 0.0,
                    completed = true,
                    notes = "Concluído via Agenda Sanitária"
                )
                batch.set(newRef, newRec.toCreateMap())
            }

            val auditRef = orgRef.collection(COL_AUDITORIA).document()
            val audit = AuditLogEntry(
                orgId = org.id,
                ownerId = org.ownerId,
                memberUids = org.memberUids,
                actionType = "SANIDADE_CONCLUIDA",
                entityLabel = "${record.horseName} • ${record.title}".take(80),
                summary = if (nextDueMillis != null) {
                    "Aplicação concluída (próx. reforço em $nextBoosterDays dias)"
                } else {
                    "Aplicação sanitária marcada como concluída"
                },
                actorName = safeActor,
                actorUid = uid,
                reason = HealthRecordType.fromRaw(record.recordType).label,
                eventDateMillis = now
            )
            batch.set(auditRef, audit.toCreateMap())
            awaitWriteTask(batch.commit())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, recRef.path)
            Result.failure(e)
        }
    }

    suspend fun addFeedItem(org: Organization, item: FeedItem): Result<Unit> {
        val docRef = db.collection(COL_ORGANIZACOES).document(org.id).collection(COL_ESTOQUE_INSUMOS).document()
        return try {
            requireUserId()
            require(item.name.trim().isNotEmpty()) { "Nome do insumo obrigatório." }
            val payload = item.copy(
                orgId = org.id,
                ownerId = org.ownerId,
                memberUids = org.memberUids
            ).toCreateMap()
            awaitWriteTask(docRef.set(payload))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateFeedItemMinThreshold(
        org: Organization,
        item: FeedItem,
        newMinStockQty: Double,
        actorName: String
    ): Result<Unit> {
        val orgRef = db.collection(COL_ORGANIZACOES).document(org.id)
        val itemRef = orgRef.collection(COL_ESTOQUE_INSUMOS).document(item.id)
        return try {
            val uid = requireUserId()
            val safeMin = newMinStockQty.coerceAtLeast(0.0)
            val safeActor = actorName.trim().ifBlank { auth.currentUser?.displayName ?: "Equipe" }.take(100)
            val now = System.currentTimeMillis()
            val batch = db.batch()
            batch.update(
                itemRef,
                mapOf(
                    "minStockQty" to safeMin,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val auditRef = orgRef.collection(COL_AUDITORIA).document()
            val audit = AuditLogEntry(
                orgId = org.id,
                ownerId = org.ownerId,
                memberUids = org.memberUids,
                actionType = "LIMITE_ESTOQUE",
                entityLabel = item.name.take(80),
                summary = "Limite de alerta mínimo definido para ${"%.1f".format(safeMin)} ${item.unit}",
                actorName = safeActor,
                actorUid = uid,
                reason = "Alerta de estoque baixo por marca",
                eventDateMillis = now
            )
            batch.set(auditRef, audit.toCreateMap())
            awaitWriteTask(batch.commit())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, itemRef.path)
            Result.failure(e)
        }
    }

    suspend fun recordFeedPurchase(
        org: Organization,
        item: FeedItem,
        addedQty: Double,
        unitPrice: Double,
        supplier: String,
        invoice: String,
        batchNumber: String = "",
        expiryDateMillis: Long? = null,
        registerExpense: Boolean,
        actorName: String = "Equipe"
    ): Result<Unit> {
        val orgRef = db.collection(COL_ORGANIZACOES).document(org.id)
        val itemRef = orgRef.collection(COL_ESTOQUE_INSUMOS).document(item.id)
        return try {
            val uid = requireUserId()
            require(addedQty > 0.0 && unitPrice >= 0.0) { "Quantidade e valor inválidos." }
            val newTotalQty = item.stockQty + addedQty
            val newAvgPrice = if (newTotalQty > 0.0) {
                ((item.stockQty * item.avgUnitPrice) + (addedQty * unitPrice)) / newTotalQty
            } else {
                unitPrice
            }
            val now = System.currentTimeMillis()
            val safeActor = actorName.trim().ifBlank { auth.currentUser?.displayName ?: "Equipe" }.take(100)
            val batch = db.batch()
            val updates = mutableMapOf<String, Any>(
                "stockQty" to newTotalQty,
                "avgUnitPrice" to newAvgPrice,
                "lastSupplier" to supplier.trim().take(100),
                "lastInvoice" to invoice.trim().take(60),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (batchNumber.isNotBlank()) {
                updates["batchNumber"] = batchNumber.trim().take(60)
            }
            if (expiryDateMillis != null && expiryDateMillis >= 0L) {
                updates["expiryDateMillis"] = expiryDateMillis
            }
            batch.update(itemRef, updates)

            if (registerExpense && addedQty * unitPrice > 0.0) {
                val finRef = orgRef.collection(COL_MOVIMENTACOES_FINANCEIRAS).document()
                val category = when (FeedCategory.fromRaw(item.category)) {
                    FeedCategory.SUPLEMENTO -> FinancialCategory.SUPLEMENTOS.name
                    FeedCategory.MEDICAMENTO -> FinancialCategory.VETERINARIO.name
                    FeedCategory.COCHEIRA -> FinancialCategory.MANUTENCAO.name
                    else -> FinancialCategory.RACAO.name
                }
                val entry = FinancialEntry(
                    orgId = org.id,
                    organization_id = org.id,
                    ownerId = org.ownerId,
                    memberUids = org.memberUids,
                    financeViewerUids = org.financeViewerUids,
                    entryType = FinancialEntryType.DESPESA.name,
                    category = category,
                    description = "Compra ${addedQty.toInt()} ${item.unit} - ${item.name}",
                    totalAmount = addedQty * unitPrice,
                    status = FinancialStatus.PAGO.name,
                    paymentMethod = "Boleto/PIX",
                    allocationType = AllocationType.CUSTO_GERAL.name,
                    horseIds = emptyList(),
                    horseNamesSummary = "Estoque Geral (${supplier.ifBlank { "Fornecedor" }})",
                    monthKey = currentMonthKey(now),
                    dateMillis = now,
                    notes = buildString {
                        if (invoice.isNotBlank()) append("NF: $invoice")
                        if (batchNumber.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append("Lote: $batchNumber")
                        }
                    },
                    createdBy = safeActor
                )
                batch.set(finRef, entry.toCreateMap())
            }

            val auditRef = orgRef.collection(COL_AUDITORIA).document()
            val audit = AuditLogEntry(
                orgId = org.id,
                ownerId = org.ownerId,
                memberUids = org.memberUids,
                actionType = "ENTRADA_ESTOQUE",
                entityLabel = item.name.take(80),
                summary = "+${"%.1f".format(addedQty)} ${item.unit} • Lote: ${batchNumber.ifBlank { item.batchNumber.ifBlank { "-" } }} • NF: ${invoice.ifBlank { "-" }}",
                actorName = safeActor,
                actorUid = uid,
                reason = supplier.ifBlank { "Reposição de estoque" }.take(200),
                eventDateMillis = now
            )
            batch.set(auditRef, audit.toCreateMap())
            awaitWriteTask(batch.commit())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, itemRef.path)
            Result.failure(e)
        }
    }

    suspend fun addDietPlan(org: Organization, diet: DietPlan): Result<Unit> {
        val docRef = db.collection(COL_ORGANIZACOES).document(org.id).collection(COL_DIETAS).document()
        return try {
            requireUserId()
            val payload = diet.copy(
                orgId = org.id,
                ownerId = org.ownerId,
                memberUids = org.memberUids
            ).toCreateMap()
            awaitWriteTask(docRef.set(payload))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun confirmFeeding(
        org: Organization,
        diet: DietPlan,
        feedItem: FeedItem?,
        period: FeedingPeriod,
        confirmedBy: String
    ): Result<Unit> {
        val qty = when (period) {
            FeedingPeriod.MANHA -> diet.morningQty
            FeedingPeriod.TARDE -> diet.afternoonQty
            FeedingPeriod.NOITE -> diet.nightQty
        }
        if (qty <= 0.0) return Result.failure(IllegalArgumentException("Quantidade para ${period.label} é 0."))

        val orgRef = db.collection(COL_ORGANIZACOES).document(org.id)
        val logRef = orgRef.collection(COL_REGISTROS_TRATO).document()
        return try {
            requireUserId()
            val unitPrice = feedItem?.avgUnitPrice ?: 0.0
            val cost = qty * unitPrice
            val now = System.currentTimeMillis()
            val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(now))
            val batch = db.batch()

            val feedLog = FeedLog(
                orgId = org.id,
                ownerId = org.ownerId,
                memberUids = org.memberUids,
                horseId = diet.horseId,
                horseName = diet.horseName,
                feedItemId = diet.feedItemId,
                feedItemName = diet.feedItemName,
                period = period.name,
                quantity = qty,
                unit = diet.unit,
                calculatedCost = cost,
                confirmedBy = confirmedBy.ifBlank { "Equipe" },
                logDateStr = dateStr
            )
            batch.set(logRef, feedLog.toCreateMap())

            if (feedItem != null) {
                val itemRef = orgRef.collection(COL_ESTOQUE_INSUMOS).document(feedItem.id)
                val updatedStock = (feedItem.stockQty - qty).coerceAtLeast(0.0)
                batch.update(
                    itemRef,
                    mapOf(
                        "stockQty" to updatedStock,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            if (cost > 0.0) {
                val finRef = orgRef.collection(COL_MOVIMENTACOES_FINANCEIRAS).document()
                val finEntry = FinancialEntry(
                    orgId = org.id,
                    organization_id = org.id,
                    ownerId = org.ownerId,
                    memberUids = org.memberUids,
                    financeViewerUids = org.financeViewerUids,
                    entryType = FinancialEntryType.DESPESA.name,
                    category = FinancialCategory.RACAO.name,
                    description = "Trato ${period.label}: ${diet.feedItemName} ($qty ${diet.unit})",
                    totalAmount = cost,
                    status = FinancialStatus.PAGO.name,
                    paymentMethod = "Rateio Automático",
                    allocationType = AllocationType.CAVALO_UNICO.name,
                    horseIds = listOf(diet.horseId),
                    horseNamesSummary = diet.horseName,
                    monthKey = currentMonthKey(now),
                    dateMillis = now,
                    notes = "Baixa automática de estoque"
                )
                batch.set(finRef, finEntry.toCreateMap())
            }

            awaitWriteTask(batch.commit())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, logRef.path)
            Result.failure(e)
        }
    }

    suspend fun addFinancialEntry(org: Organization, entry: FinancialEntry): Result<Unit> {
        val docRef = db.collection(COL_ORGANIZACOES).document(org.id).collection(COL_MOVIMENTACOES_FINANCEIRAS).document()
        return try {
            requireUserId()
            require(entry.description.trim().isNotEmpty()) { "Descrição obrigatória." }
            val payload = entry.copy(
                orgId = org.id,
                organization_id = org.id,
                ownerId = org.ownerId,
                memberUids = org.memberUids,
                financeViewerUids = org.financeViewerUids
            ).toCreateMap()
            awaitWriteTask(docRef.set(payload))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun markFinancialEntryPaid(orgId: String, entryId: String): Result<Unit> {
        val docRef = db.collection(COL_ORGANIZACOES).document(orgId).collection(COL_MOVIMENTACOES_FINANCEIRAS).document(entryId)
        return try {
            requireUserId()
            awaitWriteTask(
                docRef.update(
                    mapOf(
                        "status" to FinancialStatus.PAGO.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun reverseFinancialEntry(
        org: Organization,
        entry: FinancialEntry,
        reason: String,
        actorName: String
    ): Result<Unit> {
        val orgRef = db.collection(COL_ORGANIZACOES).document(org.id)
        val docRef = orgRef.collection(COL_MOVIMENTACOES_FINANCEIRAS).document(entry.id)
        return try {
            val uid = requireUserId()
            require(!entry.reversed) { "Este lançamento já foi estornado." }
            val safeReason = reason.trim().take(200)
            require(safeReason.isNotEmpty()) { "Informe o motivo do estorno." }
            val safeActor = actorName.trim().ifBlank { auth.currentUser?.displayName ?: "Equipe" }.take(100)
            val now = System.currentTimeMillis()
            val batch = db.batch()
            batch.update(
                docRef,
                mapOf(
                    "reversed" to true,
                    "reversalReason" to safeReason,
                    "reversedBy" to safeActor,
                    "reversedAtMillis" to now,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val auditRef = orgRef.collection(COL_AUDITORIA).document()
            val audit = AuditLogEntry(
                orgId = org.id,
                ownerId = org.ownerId,
                memberUids = org.memberUids,
                actionType = "ESTORNO_FINANCEIRO",
                entityLabel = entry.description.take(80),
                summary = "Estorno de R$ ${"%.2f".format(entry.totalAmount)} (${entry.entryType})",
                actorName = safeActor,
                actorUid = uid,
                reason = safeReason,
                eventDateMillis = now
            )
            batch.set(auditRef, audit.toCreateMap())
            awaitWriteTask(batch.commit())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun reverseFeedLog(
        org: Organization,
        log: FeedLog,
        feedItem: FeedItem?,
        reason: String,
        actorName: String
    ): Result<Unit> {
        val orgRef = db.collection(COL_ORGANIZACOES).document(org.id)
        val logRef = orgRef.collection(COL_REGISTROS_TRATO).document(log.id)
        return try {
            val uid = requireUserId()
            require(!log.reversed) { "Esta baixa de trato já foi estornada." }
            val safeReason = reason.trim().take(200)
            require(safeReason.isNotEmpty()) { "Informe o motivo do estorno." }
            val safeActor = actorName.trim().ifBlank { auth.currentUser?.displayName ?: "Equipe" }.take(100)
            val now = System.currentTimeMillis()
            val batch = db.batch()

            batch.update(
                logRef,
                mapOf(
                    "reversed" to true,
                    "reversalReason" to safeReason,
                    "reversedBy" to safeActor,
                    "reversedAtMillis" to now,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            if (feedItem != null) {
                val itemRef = orgRef.collection(COL_ESTOQUE_INSUMOS).document(feedItem.id)
                batch.update(
                    itemRef,
                    mapOf(
                        "stockQty" to (feedItem.stockQty + log.quantity),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val auditRef = orgRef.collection(COL_AUDITORIA).document()
            val audit = AuditLogEntry(
                orgId = org.id,
                ownerId = org.ownerId,
                memberUids = org.memberUids,
                actionType = "ESTORNO_TRATO",
                entityLabel = log.horseName.take(80),
                summary = "Devolvido ${"%.1f".format(log.quantity)} ${log.unit} de ${log.feedItemName}",
                actorName = safeActor,
                actorUid = uid,
                reason = safeReason,
                eventDateMillis = now
            )
            batch.set(auditRef, audit.toCreateMap())
            awaitWriteTask(batch.commit())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, logRef.path)
            Result.failure(e)
        }
    }

    suspend fun addBoardingClient(org: Organization, client: BoardingClient): Result<Unit> {
        val docRef = db.collection(COL_ORGANIZACOES).document(org.id).collection(COL_CLIENTES_PENSAO).document()
        return try {
            requireUserId()
            require(client.name.trim().isNotEmpty()) { "Nome do proprietário/cliente obrigatório." }
            val payload = client.copy(
                orgId = org.id,
                ownerId = org.ownerId,
                memberUids = org.memberUids,
                financeViewerUids = org.financeViewerUids
            ).toCreateMap()
            awaitWriteTask(docRef.set(payload))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun addReproductionRecord(org: Organization, record: ReproductionRecord): Result<Unit> {
        val docRef = db.collection(COL_ORGANIZACOES).document(org.id).collection(COL_REPRODUCAO).document()
        return try {
            requireUserId()
            val payload = record.copy(
                orgId = org.id,
                ownerId = org.ownerId,
                memberUids = org.memberUids
            ).toCreateMap()
            awaitWriteTask(docRef.set(payload))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun addTrainingRecord(
        org: Organization,
        record: TrainingRecord,
        alsoCreateExpense: Boolean
    ): Result<Unit> {
        val orgRef = db.collection(COL_ORGANIZACOES).document(org.id)
        val recRef = orgRef.collection(COL_TREINOS).document()
        return try {
            requireUserId()
            val batch = db.batch()
            val payload = record.copy(
                orgId = org.id,
                ownerId = org.ownerId,
                memberUids = org.memberUids
            ).toCreateMap()
            batch.set(recRef, payload)

            if (alsoCreateExpense && record.entryCost > 0.0) {
                val finRef = orgRef.collection(COL_MOVIMENTACOES_FINANCEIRAS).document()
                val fin = FinancialEntry(
                    orgId = org.id,
                    organization_id = org.id,
                    ownerId = org.ownerId,
                    memberUids = org.memberUids,
                    financeViewerUids = org.financeViewerUids,
                    entryType = FinancialEntryType.DESPESA.name,
                    category = FinancialCategory.PROVA_FRETE.name,
                    description = "${record.eventName.ifBlank { record.modality }} (${record.horseName})",
                    totalAmount = record.entryCost,
                    status = FinancialStatus.PAGO.name,
                    paymentMethod = "PIX",
                    allocationType = AllocationType.CAVALO_UNICO.name,
                    horseIds = listOf(record.horseId),
                    horseNamesSummary = record.horseName,
                    monthKey = currentMonthKey(record.dateMillis),
                    dateMillis = record.dateMillis,
                    notes = record.notes
                )
                batch.set(finRef, fin.toCreateMap())
            }
            awaitWriteTask(batch.commit())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, recRef.path)
            Result.failure(e)
        }
    }

    suspend fun reportIncident(
        org: Organization,
        incident: StableIncident,
        updateHorseLocation: Boolean,
        fromLocation: String = ""
    ): Result<Unit> {
        val orgRef = db.collection(COL_ORGANIZACOES).document(org.id)
        val incRef = orgRef.collection(COL_OCORRENCIAS).document()
        return try {
            val uid = requireUserId()
            require(incident.description.trim().isNotEmpty()) { "Descreva a ocorrência." }
            val now = System.currentTimeMillis()
            val batch = db.batch()
            val payload = incident.copy(
                orgId = org.id,
                ownerId = org.ownerId,
                memberUids = org.memberUids
            ).toCreateMap()
            batch.set(incRef, payload)

            if (updateHorseLocation && !incident.newLocation.isNullOrBlank()) {
                val safeNewLoc = incident.newLocation.trim().take(80)
                val horseRef = orgRef.collection(COL_CAVALOS).document(incident.horseId)
                batch.update(
                    horseRef,
                    mapOf(
                        "location" to safeNewLoc,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val movRef = orgRef.collection(COL_MOVIMENTACOES_CAVALOS).document()
                val mov = HorseMovement(
                    orgId = org.id,
                    ownerId = org.ownerId,
                    memberUids = org.memberUids,
                    horseId = incident.horseId,
                    horseName = incident.horseName.take(80),
                    movementType = HorseMovementType.BAIA_PIQUETE.name,
                    fromLocation = fromLocation.take(80),
                    toLocation = safeNewLoc,
                    statusLabel = HorseStatus.ATIVO.label,
                    responsibleName = incident.reportedBy.ifBlank { "Equipe" }.take(100),
                    reason = incident.description.take(300),
                    movementDateMillis = now
                )
                batch.set(movRef, mov.toCreateMap())
                val auditRef = orgRef.collection(COL_AUDITORIA).document()
                val audit = AuditLogEntry(
                    orgId = org.id,
                    ownerId = org.ownerId,
                    memberUids = org.memberUids,
                    actionType = "MOVIMENTACAO",
                    entityLabel = incident.horseName.take(80),
                    summary = "Cocheira -> $safeNewLoc",
                    actorName = incident.reportedBy.ifBlank { "Equipe" }.take(100),
                    actorUid = uid,
                    reason = incident.description.take(200),
                    eventDateMillis = now
                )
                batch.set(auditRef, audit.toCreateMap())
            }
            awaitWriteTask(batch.commit())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, incRef.path)
            Result.failure(e)
        }
    }

    suspend fun resolveIncident(orgId: String, incidentId: String): Result<Unit> {
        val docRef = db.collection(COL_ORGANIZACOES).document(orgId).collection(COL_OCORRENCIAS).document(incidentId)
        return try {
            requireUserId()
            awaitWriteTask(
                docRef.update(
                    mapOf(
                        "resolved" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun addMaintenanceTask(org: Organization, task: MaintenanceTask): Result<Unit> {
        val orgRef = db.collection(COL_ORGANIZACOES).document(org.id)
        val docRef = orgRef.collection(COL_MANUTENCAO).document()
        return try {
            val uid = requireUserId()
            require(task.title.trim().isNotEmpty()) { "Informe o título da demanda." }
            val safeActor = task.reportedBy.trim().ifBlank { auth.currentUser?.displayName ?: "Equipe" }.take(100)
            val now = System.currentTimeMillis()
            val batch = db.batch()
            val payload = task.copy(
                orgId = org.id,
                ownerId = org.ownerId,
                memberUids = org.memberUids,
                reportedBy = safeActor
            ).toCreateMap()
            batch.set(docRef, payload)

            val auditRef = orgRef.collection(COL_AUDITORIA).document()
            val audit = AuditLogEntry(
                orgId = org.id,
                ownerId = org.ownerId,
                memberUids = org.memberUids,
                actionType = "MANUTENCAO",
                entityLabel = task.title.trim().take(80),
                summary = "${MaintenanceArea.fromRaw(task.area).label} • Prioridade ${MaintenancePriority.fromRaw(task.priority).label}",
                actorName = safeActor,
                actorUid = uid,
                reason = task.description.take(200),
                eventDateMillis = now
            )
            batch.set(auditRef, audit.toCreateMap())
            awaitWriteTask(batch.commit())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateMaintenanceStatus(
        org: Organization,
        task: MaintenanceTask,
        newStatus: MaintenanceStatus,
        actorName: String
    ): Result<Unit> {
        val orgRef = db.collection(COL_ORGANIZACOES).document(org.id)
        val docRef = orgRef.collection(COL_MANUTENCAO).document(task.id)
        return try {
            val uid = requireUserId()
            val safeActor = actorName.trim().ifBlank { auth.currentUser?.displayName ?: "Equipe" }.take(100)
            val now = System.currentTimeMillis()
            val batch = db.batch()
            val updates = mutableMapOf<String, Any>(
                "status" to newStatus.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (newStatus == MaintenanceStatus.RESOLVIDO) {
                updates["resolvedAtMillis"] = now
            }
            batch.update(docRef, updates)

            val auditRef = orgRef.collection(COL_AUDITORIA).document()
            val audit = AuditLogEntry(
                orgId = org.id,
                ownerId = org.ownerId,
                memberUids = org.memberUids,
                actionType = "MANUTENCAO_STATUS",
                entityLabel = task.title.take(80),
                summary = "Status alterado para ${newStatus.label}",
                actorName = safeActor,
                actorUid = uid,
                reason = task.area,
                eventDateMillis = now
            )
            batch.set(auditRef, audit.toCreateMap())
            awaitWriteTask(batch.commit())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    companion object {
        const val COL_ORGANIZACOES = "organizacoes"
        const val COL_USUARIOS = "usuarios"
        const val COL_CAVALOS = "cavalos"
        const val COL_MOVIMENTACOES_FINANCEIRAS = "movimentacoes_financeiras"
        const val COL_REGISTROS_SAUDE = "registros_saude"
        const val COL_ESTOQUE_INSUMOS = "estoque_insumos"
        const val COL_DIETAS = "dietas"
        const val COL_REGISTROS_TRATO = "registros_trato"
        const val COL_CLIENTES_PENSAO = "clientes_pensao"
        const val COL_REPRODUCAO = "reproducao"
        const val COL_TREINOS = "treinos"
        const val COL_OCORRENCIAS = "ocorrencias"
        const val COL_MOVIMENTACOES_CAVALOS = "movimentacoes_cavalos"
        const val COL_MANUTENCAO = "manutencao"
        const val COL_AUDITORIA = "auditoria"
        const val COL_CONVITES = "convites"

        fun provideFirestore(context: Context): FirebaseFirestore {
            val appContext = context.applicationContext
            val databaseId = appContext.getString(R.string.firestore_database_id)
            val instance = FirebaseFirestore.getInstance(databaseId)
            runCatching {
                instance.firestoreSettings = firestoreSettings {
                    setLocalCacheSettings(
                        persistentCacheSettings {
                            setSizeBytes(100L * 1024L * 1024L)
                        }
                    )
                }
            }
            return instance
        }

        fun currentMonthKey(millis: Long = System.currentTimeMillis()): String =
            SimpleDateFormat("yyyy-MM", Locale.US).format(Date(millis))
    }
}
