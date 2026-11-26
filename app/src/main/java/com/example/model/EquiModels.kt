package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class OrgType(val label: String) {
    HARAS("Haras"),
    CTE("CTE / Centro Equestre"),
    HIPICA("Hípica"),
    PROPRIETARIO("Proprietário Particular");

    companion object {
        fun fromRaw(raw: String): OrgType =
            entries.firstOrNull { it.name == raw } ?: HARAS
    }
}

enum class AppRole(val label: String, val shortLabel: String, val description: String) {
    ADMIN("Administrador / Proprietário", "Admin", "Acesso total: financeiro, equipe, configurações e cadastros"),
    VETERINARIO("Veterinário / Zootecnista", "Veterinário", "Plantel, prontuário, vacinas, exames AIE/Mormo, reprodução e dieta"),
    TREINADOR("Treinador", "Treinador", "Diário de treino, agenda de provas, baias e observações"),
    TRATADOR("Tratador / Peão", "Tratador", "Interface simplificada: trato diário, ocorrências e baias (sem financeiro)");

    companion object {
        fun fromRaw(raw: String): AppRole =
            entries.firstOrNull { it.name == raw } ?: ADMIN
    }
}

enum class HorseSex(val label: String) {
    GARANHAO("Garanhão"),
    EGUA("Égua"),
    CASTRADO("Castrado");

    companion object {
        fun fromRaw(raw: String): HorseSex = entries.firstOrNull { it.name == raw } ?: GARANHAO
    }
}

enum class HorseCategory(val label: String) {
    POTRO("Potro(a)"),
    MATRIZ("Matriz"),
    REPRODUTOR("Reprodutor"),
    PISTA("Cavalo de Pista / Prova"),
    PASSEIO("Passeio"),
    PENSIONISTA("Pensionista (CTE)");

    companion object {
        fun fromRaw(raw: String): HorseCategory = entries.firstOrNull { it.name == raw } ?: PISTA
    }
}

enum class HorseStatus(val label: String) {
    ATIVO("Ativo"),
    TRATAMENTO("Em Tratamento"),
    DESCANSO("Descanso"),
    INATIVO("Inativo");

    companion object {
        fun fromRaw(raw: String): HorseStatus = entries.firstOrNull { it.name == raw } ?: ATIVO
    }
}

enum class HealthRecordType(val label: String) {
    VACINA("Vacina"),
    VERMIFUGO("Vermífugo"),
    EXAME_AIE("Exame AIE (GTA)"),
    EXAME_MORMO("Exame Mormo (GTA)"),
    FERRAGEAMENTO("Ferrageamento / Casco"),
    CONSULTA("Consulta Veterinária"),
    TRATAMENTO("Tratamento");

    companion object {
        fun fromRaw(raw: String): HealthRecordType =
            entries.firstOrNull { it.name == raw } ?: CONSULTA
    }
}

enum class FeedCategory(val label: String) {
    RACAO("Ração"),
    FENO("Feno / Volumoso"),
    SUPLEMENTO("Suplemento"),
    MEDICAMENTO("Medicamento"),
    COCHEIRA("Material de Cocheira");

    companion object {
        fun fromRaw(raw: String): FeedCategory = entries.firstOrNull { it.name == raw } ?: RACAO
    }
}

enum class FeedingPeriod(val label: String) {
    MANHA("Manhã"),
    TARDE("Tarde"),
    NOITE("Noite");

    companion object {
        fun fromRaw(raw: String): FeedingPeriod = entries.firstOrNull { it.name == raw } ?: MANHA
    }
}

enum class FinancialEntryType(val label: String) {
    DESPESA("Despesa"),
    RECEITA("Receita");

    companion object {
        fun fromRaw(raw: String): FinancialEntryType =
            entries.firstOrNull { it.name == raw } ?: DESPESA
    }
}

enum class FinancialCategory(val label: String) {
    RACAO("Ração & Nutrição"),
    VETERINARIO("Veterinário & Exames"),
    FERRAGEAMENTO("Ferrageamento"),
    SUPLEMENTOS("Suplementos"),
    PENSAO("Pensão / Mensalidade CTE"),
    PROVA_FRETE("Provas & Frete"),
    MANUTENCAO("Manutenção / Geral"),
    OUTROS("Outros");

    companion object {
        fun fromRaw(raw: String): FinancialCategory =
            entries.firstOrNull { it.name == raw } ?: OUTROS
    }
}

enum class FinancialStatus(val label: String) {
    PAGO("Pago"),
    PENDENTE("Pendente"),
    ATRASADO("Atrasado");

    companion object {
        fun fromRaw(raw: String): FinancialStatus =
            entries.firstOrNull { it.name == raw } ?: PAGO
    }
}

enum class AllocationType(val label: String) {
    CAVALO_UNICO("Cavalo Único"),
    GRUPO_CAVALOS("Grupo de Cavalos (Rateio)"),
    CUSTO_GERAL("Custo Geral da Propriedade");

    companion object {
        fun fromRaw(raw: String): AllocationType =
            entries.firstOrNull { it.name == raw } ?: CUSTO_GERAL
    }
}

enum class ReproductionEventType(val label: String) {
    CIO("Controle de Cio"),
    INSEMINACAO("Inseminação Artificial"),
    TRANSFERENCIA_EMBRIAO("Transferência de Embrião (TE)"),
    ULTRASSOM("Ultrassom / Gestação"),
    PARTO("Parto / Nascimento");

    companion object {
        fun fromRaw(raw: String): ReproductionEventType =
            entries.firstOrNull { it.name == raw } ?: CIO
    }
}

enum class TrainingKind(val label: String) {
    TREINO("Treino Diário"),
    COMPETICAO("Prova / Concurso");

    companion object {
        fun fromRaw(raw: String): TrainingKind =
            entries.firstOrNull { it.name == raw } ?: TREINO
    }
}

enum class IncidentType(val label: String) {
    MANQUEIRA("Cavalo Mancou / Claudicação"),
    RECUSA_TRATO("Não Comeu / Recusou Trato"),
    MOVIMENTACAO_BAIA("Movimentação de Baia / Piquete"),
    OBSERVACAO("Observação de Cocheira");

    companion object {
        fun fromRaw(raw: String): IncidentType =
            entries.firstOrNull { it.name == raw } ?: OBSERVACAO
    }
}

enum class HorseMovementType(val label: String, val labelEn: String) {
    ENTRADA("Entrada no Haras", "Arrival / Entry"),
    SAIDA("Saída / Viagem", "Departure / Trip"),
    BAIA_PIQUETE("Troca Baia / Piquete / Pasto", "Stall / Paddock Move"),
    VENDA("Venda / Transferência", "Sale / Transfer"),
    ATUALIZACAO_STATUS("Atualização de Status", "Status Update");

    companion object {
        fun fromRaw(raw: String): HorseMovementType =
            entries.firstOrNull { it.name == raw } ?: BAIA_PIQUETE
    }
}

enum class MaintenanceArea(val label: String, val labelEn: String) {
    CERCA("Cerca", "Fence"),
    BEBEDOURO("Bebedouro", "Water Trough"),
    BAIA("Baia / Cocheira", "Stall / Barn"),
    PISTA("Pista / Redondel", "Arena / Round Pen"),
    PASTO("Pasto / Piquete", "Pasture / Paddock"),
    EQUIPAMENTO("Equipamento / Sela", "Equipment / Tack"),
    OUTROS("Outros", "Other");

    companion object {
        fun fromRaw(raw: String): MaintenanceArea =
            entries.firstOrNull { it.name == raw } ?: OUTROS
    }
}

enum class MaintenancePriority(val label: String, val labelEn: String) {
    BAIXA("Baixa", "Low"),
    MEDIA("Média", "Medium"),
    ALTA("Alta", "High"),
    URGENTE("Urgente", "Urgent");

    companion object {
        fun fromRaw(raw: String): MaintenancePriority =
            entries.firstOrNull { it.name == raw } ?: MEDIA
    }
}

enum class MaintenanceStatus(val label: String, val labelEn: String) {
    ABERTO("Aberto", "Open"),
    EM_ANDAMENTO("Em andamento", "In Progress"),
    RESOLVIDO("Resolvido", "Resolved");

    companion object {
        fun fromRaw(raw: String): MaintenanceStatus =
            entries.firstOrNull { it.name == raw } ?: ABERTO
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val activeOrgId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "displayName" to displayName.take(100),
        "email" to email.take(150),
        "activeOrgId" to activeOrgId?.takeIf { it.isNotBlank() }?.take(128),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null } as Map<String, Any>
}

@Keep
@IgnoreExtraProperties
data class Organization(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val type: String = OrgType.HARAS.name,
    val city: String = "",
    val memberUids: List<String> = emptyList(),
    val financeViewerUids: List<String> = emptyList(),
    val lastInviteCode: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> = mapOf(
        "ownerId" to ownerId,
        "name" to name.take(100),
        "type" to type,
        "city" to city.take(80),
        "memberUids" to memberUids.take(25),
        "financeViewerUids" to financeViewerUids.take(25),
        "lastInviteCode" to lastInviteCode?.takeIf { it.isNotBlank() }?.take(64),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null } as Map<String, Any>
}

@Keep
@IgnoreExtraProperties
data class OrgInvite(
    @DocumentId val id: String = "",
    val orgId: String = "",
    val orgName: String = "",
    val ownerId: String = "",
    val role: String = AppRole.TRATADOR.name,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "orgId" to orgId.take(128),
        "orgName" to orgName.take(100),
        "ownerId" to ownerId.take(128),
        "role" to role,
        "active" to active,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class TeamMember(
    @DocumentId val id: String = "",
    val orgId: String = "",
    val ownerId: String = "",
    val memberUid: String = "",
    val displayName: String = "",
    val email: String = "",
    val role: String = AppRole.ADMIN.name,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "orgId" to orgId,
        "ownerId" to ownerId,
        "memberUid" to memberUid,
        "displayName" to displayName.take(100),
        "email" to email.take(150),
        "role" to role,
        "memberUids" to memberUids.take(25),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class Horse(
    @DocumentId val id: String = "",
    val orgId: String = "",
    val organization_id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val registrationNumber: String = "",
    val microchip: String = "",
    val coat: String = "",
    val sex: String = HorseSex.GARANHAO.name,
    val birthDate: String = "",
    val breed: String = "",
    val category: String = HorseCategory.PISTA.name,
    val location: String = "",
    val status: String = HorseStatus.ATIVO.name,
    val sireName: String = "",
    val damName: String = "",
    val paternalGrandsire: String = "",
    val paternalGranddam: String = "",
    val maternalGrandsire: String = "",
    val maternalGranddam: String = "",
    val clientId: String? = null,
    val clientName: String? = null,
    val photoUri: String? = null,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> {
        val resolvedOrgId = organization_id.ifBlank { orgId }
        return mapOf(
            "orgId" to orgId.ifBlank { resolvedOrgId },
            "organization_id" to resolvedOrgId,
            "ownerId" to ownerId,
            "memberUids" to memberUids.take(25),
        "name" to name.trim().take(80),
        "registrationNumber" to registrationNumber.trim().take(60),
        "microchip" to microchip.trim().take(60),
        "coat" to coat.trim().take(50),
        "sex" to sex,
        "birthDate" to birthDate.trim().take(20),
        "breed" to breed.trim().take(60),
        "category" to category,
        "location" to location.take(80),
        "status" to status,
        "sireName" to sireName.take(80),
        "damName" to damName.take(80),
        "paternalGrandsire" to paternalGrandsire.take(80),
        "paternalGranddam" to paternalGranddam.take(80),
        "maternalGrandsire" to maternalGrandsire.take(80),
        "maternalGranddam" to maternalGranddam.take(80),
        "clientId" to clientId?.takeIf { it.isNotBlank() }?.take(128),
        "clientName" to clientName?.takeIf { it.isNotBlank() }?.take(100),
        "photoUri" to photoUri?.takeIf { it.isNotBlank() }?.take(500),
            "notes" to notes.take(500),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class HealthRecord(
    @DocumentId val id: String = "",
    val orgId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val horseId: String = "",
    val horseName: String = "",
    val recordType: String = HealthRecordType.VACINA.name,
    val title: String = "",
    val productOrDetail: String = "",
    val batch: String = "",
    val batchExpiryMillis: Long? = null,
    val invoiceRef: String = "",
    val supplier: String = "",
    val dose: String = "",
    val professional: String = "",
    val appliedDateMillis: Long = 0L,
    val nextDueDateMillis: Long? = null,
    val cost: Double = 0.0,
    val completed: Boolean = true,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> = mapOf(
        "orgId" to orgId,
        "ownerId" to ownerId,
        "memberUids" to memberUids.take(25),
        "horseId" to horseId.take(128),
        "horseName" to horseName.take(80),
        "recordType" to recordType,
        "title" to title.take(120),
        "productOrDetail" to productOrDetail.take(120),
        "batch" to batch.take(60),
        "batchExpiryMillis" to batchExpiryMillis?.coerceAtLeast(0L),
        "invoiceRef" to invoiceRef.take(60),
        "supplier" to supplier.take(100),
        "dose" to dose.take(60),
        "professional" to professional.take(80),
        "appliedDateMillis" to appliedDateMillis.coerceAtLeast(0L),
        "nextDueDateMillis" to nextDueDateMillis?.coerceAtLeast(0L),
        "cost" to cost.coerceAtLeast(0.0),
        "completed" to completed,
        "notes" to notes.take(500),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null } as Map<String, Any>
}

@Keep
@IgnoreExtraProperties
data class FeedItem(
    @DocumentId val id: String = "",
    val orgId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val category: String = FeedCategory.RACAO.name,
    val subType: String = "",
    val unit: String = "kg",
    val stockQty: Double = 0.0,
    val minStockQty: Double = 0.0,
    val avgUnitPrice: Double = 0.0,
    val lastSupplier: String = "",
    val lastInvoice: String = "",
    val batchNumber: String = "",
    val expiryDateMillis: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> = mapOf(
        "orgId" to orgId,
        "ownerId" to ownerId,
        "memberUids" to memberUids.take(25),
        "name" to name.take(100),
        "category" to category,
        "subType" to subType.take(60),
        "unit" to unit.take(20),
        "stockQty" to stockQty.coerceAtLeast(0.0),
        "minStockQty" to minStockQty.coerceAtLeast(0.0),
        "avgUnitPrice" to avgUnitPrice.coerceAtLeast(0.0),
        "lastSupplier" to lastSupplier.take(100),
        "lastInvoice" to lastInvoice.take(60),
        "batchNumber" to batchNumber.take(60),
        "expiryDateMillis" to expiryDateMillis?.coerceAtLeast(0L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null } as Map<String, Any>
}

@Keep
@IgnoreExtraProperties
data class DietPlan(
    @DocumentId val id: String = "",
    val orgId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val horseId: String = "",
    val horseName: String = "",
    val feedItemId: String = "",
    val feedItemName: String = "",
    val unit: String = "kg",
    val morningQty: Double = 0.0,
    val afternoonQty: Double = 0.0,
    val nightQty: Double = 0.0,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val totalDailyQty: Double get() = morningQty + afternoonQty + nightQty

    fun toCreateMap(): Map<String, Any> = mapOf(
        "orgId" to orgId,
        "ownerId" to ownerId,
        "memberUids" to memberUids.take(25),
        "horseId" to horseId.take(128),
        "horseName" to horseName.take(80),
        "feedItemId" to feedItemId.take(128),
        "feedItemName" to feedItemName.take(100),
        "unit" to unit.take(20),
        "morningQty" to morningQty.coerceAtLeast(0.0),
        "afternoonQty" to afternoonQty.coerceAtLeast(0.0),
        "nightQty" to nightQty.coerceAtLeast(0.0),
        "active" to active,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class FeedLog(
    @DocumentId val id: String = "",
    val orgId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val horseId: String = "",
    val horseName: String = "",
    val feedItemId: String = "",
    val feedItemName: String = "",
    val period: String = FeedingPeriod.MANHA.name,
    val quantity: Double = 0.0,
    val unit: String = "kg",
    val calculatedCost: Double = 0.0,
    val confirmedBy: String = "",
    val logDateStr: String = "",
    val reversed: Boolean = false,
    val reversalReason: String = "",
    val reversedBy: String = "",
    val reversedAtMillis: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> = mapOf(
        "orgId" to orgId,
        "ownerId" to ownerId,
        "memberUids" to memberUids.take(25),
        "horseId" to horseId.take(128),
        "horseName" to horseName.take(80),
        "feedItemId" to feedItemId.take(128),
        "feedItemName" to feedItemName.take(100),
        "period" to period,
        "quantity" to quantity.coerceAtLeast(0.01),
        "unit" to unit.take(20),
        "calculatedCost" to calculatedCost.coerceAtLeast(0.0),
        "confirmedBy" to confirmedBy.take(100),
        "logDateStr" to logDateStr.take(20),
        "reversed" to reversed,
        "reversalReason" to reversalReason.take(200),
        "reversedBy" to reversedBy.take(100),
        "reversedAtMillis" to reversedAtMillis?.coerceAtLeast(0L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null } as Map<String, Any>
}

@Keep
@IgnoreExtraProperties
data class FinancialEntry(
    @DocumentId val id: String = "",
    val orgId: String = "",
    val organization_id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val financeViewerUids: List<String> = emptyList(),
    val entryType: String = FinancialEntryType.DESPESA.name,
    val category: String = FinancialCategory.RACAO.name,
    val description: String = "",
    val totalAmount: Double = 0.0,
    val status: String = FinancialStatus.PAGO.name,
    val paymentMethod: String = "PIX",
    val allocationType: String = AllocationType.CUSTO_GERAL.name,
    val horseIds: List<String> = emptyList(),
    val horseNamesSummary: String = "",
    val clientId: String? = null,
    val clientName: String? = null,
    val monthKey: String = "",
    val dateMillis: Long = 0L,
    val notes: String = "",
    val reversed: Boolean = false,
    val reversalReason: String = "",
    val reversedBy: String = "",
    val reversedAtMillis: Long? = null,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun amountForHorse(horseId: String): Double {
        if (reversed || entryType != FinancialEntryType.DESPESA.name) return 0.0
        if (!horseIds.contains(horseId) || horseIds.isEmpty()) return 0.0
        return totalAmount / horseIds.size.toDouble()
    }

    fun revenueForHorse(horseId: String): Double {
        if (reversed || entryType != FinancialEntryType.RECEITA.name) return 0.0
        if (!horseIds.contains(horseId) || horseIds.isEmpty()) return 0.0
        return totalAmount / horseIds.size.toDouble()
    }

    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> {
        val resolvedOrgId = organization_id.ifBlank { orgId }
        return mapOf(
            "orgId" to orgId.ifBlank { resolvedOrgId },
            "organization_id" to resolvedOrgId,
            "ownerId" to ownerId,
            "memberUids" to memberUids.take(25),
            "financeViewerUids" to financeViewerUids.take(25),
            "entryType" to entryType,
            "category" to category,
            "description" to description.trim().take(150),
            "totalAmount" to totalAmount.coerceAtLeast(0.0),
            "status" to status,
            "paymentMethod" to paymentMethod.take(50),
            "allocationType" to allocationType,
            "horseIds" to horseIds.take(100),
            "horseNamesSummary" to horseNamesSummary.take(200),
            "clientId" to clientId?.takeIf { it.isNotBlank() }?.take(128),
            "clientName" to clientName?.takeIf { it.isNotBlank() }?.take(100),
            "monthKey" to monthKey.take(10),
            "dateMillis" to dateMillis.coerceAtLeast(0L),
            "notes" to notes.take(400),
            "reversed" to reversed,
            "reversalReason" to reversalReason.take(200),
            "reversedBy" to reversedBy.take(100),
            "reversedAtMillis" to reversedAtMillis?.coerceAtLeast(0L),
            "createdBy" to createdBy.take(100),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class BoardingClient(
    @DocumentId val id: String = "",
    val orgId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val financeViewerUids: List<String> = emptyList(),
    val name: String = "",
    val phone: String = "",
    val email: String = "",
    val monthlyBoardingFee: Double = 0.0,
    val monthlyTrainingFee: Double = 0.0,
    val dueDay: Long = 10L,
    val active: Boolean = true,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "orgId" to orgId,
        "ownerId" to ownerId,
        "memberUids" to memberUids.take(25),
        "financeViewerUids" to financeViewerUids.take(25),
        "name" to name.take(100),
        "phone" to phone.take(30),
        "email" to email.take(120),
        "monthlyBoardingFee" to monthlyBoardingFee.coerceAtLeast(0.0),
        "monthlyTrainingFee" to monthlyTrainingFee.coerceAtLeast(0.0),
        "dueDay" to dueDay.coerceIn(1L, 31L),
        "active" to active,
        "notes" to notes.take(400),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class ReproductionRecord(
    @DocumentId val id: String = "",
    val orgId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val mareId: String = "",
    val mareName: String = "",
    val stallionName: String = "",
    val eventType: String = ReproductionEventType.CIO.name,
    val eventDateMillis: Long = 0L,
    val expectedFoalingMillis: Long? = null,
    val result: String = "",
    val veterinarian: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> = mapOf(
        "orgId" to orgId,
        "ownerId" to ownerId,
        "memberUids" to memberUids.take(25),
        "mareId" to mareId.take(128),
        "mareName" to mareName.take(80),
        "stallionName" to stallionName.take(80),
        "eventType" to eventType,
        "eventDateMillis" to eventDateMillis.coerceAtLeast(0L),
        "expectedFoalingMillis" to expectedFoalingMillis?.coerceAtLeast(0L),
        "result" to result.take(80),
        "veterinarian" to veterinarian.take(80),
        "notes" to notes.take(400),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null } as Map<String, Any>
}

@Keep
@IgnoreExtraProperties
data class TrainingRecord(
    @DocumentId val id: String = "",
    val orgId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val horseId: String = "",
    val horseName: String = "",
    val recordKind: String = TrainingKind.TREINO.name,
    val modality: String = "Pista",
    val intensity: String = "Moderada",
    val durationMinutes: Long = 45L,
    val eventName: String = "",
    val placement: String = "",
    val prizeAmount: Double = 0.0,
    val entryCost: Double = 0.0,
    val trainerName: String = "",
    val dateMillis: Long = 0L,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "orgId" to orgId,
        "ownerId" to ownerId,
        "memberUids" to memberUids.take(25),
        "horseId" to horseId.take(128),
        "horseName" to horseName.take(80),
        "recordKind" to recordKind,
        "modality" to modality.take(60),
        "intensity" to intensity.take(30),
        "durationMinutes" to durationMinutes.coerceAtLeast(0L),
        "eventName" to eventName.take(120),
        "placement" to placement.take(60),
        "prizeAmount" to prizeAmount.coerceAtLeast(0.0),
        "entryCost" to entryCost.coerceAtLeast(0.0),
        "trainerName" to trainerName.take(80),
        "dateMillis" to dateMillis.coerceAtLeast(0L),
        "notes" to notes.take(400),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class StableIncident(
    @DocumentId val id: String = "",
    val orgId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val horseId: String = "",
    val horseName: String = "",
    val incidentType: String = IncidentType.OBSERVACAO.name,
    val description: String = "",
    val newLocation: String? = null,
    val reportedBy: String = "",
    val resolved: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> = mapOf(
        "orgId" to orgId,
        "ownerId" to ownerId,
        "memberUids" to memberUids.take(25),
        "horseId" to horseId.take(128),
        "horseName" to horseName.take(80),
        "incidentType" to incidentType,
        "description" to description.take(300),
        "newLocation" to newLocation?.takeIf { it.isNotBlank() }?.take(80),
        "reportedBy" to reportedBy.take(100),
        "resolved" to resolved,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null } as Map<String, Any>
}

@Keep
@IgnoreExtraProperties
data class HorseMovement(
    @DocumentId val id: String = "",
    val orgId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val horseId: String = "",
    val horseName: String = "",
    val movementType: String = HorseMovementType.BAIA_PIQUETE.name,
    val fromLocation: String = "",
    val toLocation: String = "",
    val statusLabel: String = "",
    val responsibleName: String = "",
    val reason: String = "",
    val movementDateMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "orgId" to orgId,
        "ownerId" to ownerId,
        "memberUids" to memberUids.take(25),
        "horseId" to horseId.take(128),
        "horseName" to horseName.take(80),
        "movementType" to movementType,
        "fromLocation" to fromLocation.take(80),
        "toLocation" to toLocation.take(80),
        "statusLabel" to statusLabel.take(40),
        "responsibleName" to responsibleName.take(100),
        "reason" to reason.take(300),
        "movementDateMillis" to movementDateMillis.coerceAtLeast(0L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class MaintenanceTask(
    @DocumentId val id: String = "",
    val orgId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val title: String = "",
    val area: String = MaintenanceArea.CERCA.name,
    val priority: String = MaintenancePriority.MEDIA.name,
    val status: String = MaintenanceStatus.ABERTO.name,
    val description: String = "",
    val reportedBy: String = "",
    val assignedTo: String = "",
    val resolvedAtMillis: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> = mapOf(
        "orgId" to orgId,
        "ownerId" to ownerId,
        "memberUids" to memberUids.take(25),
        "title" to title.take(120),
        "area" to area,
        "priority" to priority,
        "status" to status,
        "description" to description.take(400),
        "reportedBy" to reportedBy.take(100),
        "assignedTo" to assignedTo.take(100),
        "resolvedAtMillis" to resolvedAtMillis?.coerceAtLeast(0L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null } as Map<String, Any>
}

@Keep
@IgnoreExtraProperties
data class AuditLogEntry(
    @DocumentId val id: String = "",
    val orgId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val actionType: String = "",
    val entityLabel: String = "",
    val summary: String = "",
    val actorName: String = "",
    val actorUid: String = "",
    val reason: String = "",
    val eventDateMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "orgId" to orgId,
        "ownerId" to ownerId,
        "memberUids" to memberUids.take(25),
        "actionType" to actionType.take(60),
        "entityLabel" to entityLabel.take(80),
        "summary" to summary.take(240),
        "actorName" to actorName.take(100),
        "actorUid" to actorUid.take(128),
        "reason" to reason.take(200),
        "eventDateMillis" to eventDateMillis.coerceAtLeast(0L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
