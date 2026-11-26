package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.*
import com.example.ui.components.RoleBadge
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.*

@Composable
fun SettingsScreen(
    userEmail: String,
    userName: String,
    organizations: List<Organization>,
    activeOrg: Organization,
    members: List<TeamMember>,
    effectiveRole: AppRole,
    previewRoleOverride: AppRole?,
    isDarkMode: Boolean,
    appLanguage: AppLanguage,
    auditLogs: List<AuditLogEntry>,
    generatedInviteCode: String?,
    onToggleDarkMode: (Boolean) -> Unit,
    onChangeLanguage: (AppLanguage) -> Unit,
    onNavigateToManagement: (Int) -> Unit,
    onSelectOrg: (String) -> Unit,
    onCreateOrg: (String, OrgType, String, Boolean) -> Unit,
    onRedeemInviteCode: (String) -> Unit,
    onGenerateInviteCode: (AppRole) -> Unit,
    onClearInviteCode: () -> Unit,
    onSeedDemo: () -> Unit,
    onAddMember: (String, String, AppRole) -> Unit,
    onSetPreviewRole: (AppRole?) -> Unit,
    onExportHerdCsv: () -> Unit,
    onExportStockCsv: () -> Unit,
    onExportFinanceCsv: () -> Unit,
    onSignOut: () -> Unit
) {
    val strings = LocalAppStrings.current
    var showNewOrgDialog by remember { mutableStateOf(false) }
    var showRedeemCodeDialog by remember { mutableStateOf(false) }
    var showNewMemberDialog by remember { mutableStateOf(false) }
    var showCreateInviteDialog by remember { mutableStateOf(false) }
    var showAuditDialog by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (effectiveRole != AppRole.TRATADOR) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Módulos de Gestão", style = MaterialTheme.typography.titleLarge)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ModuleJumpCard(
                                icon = Icons.Rounded.HealthAndSafety,
                                label = strings.healthAndGta,
                                tint = CrimsonAlert,
                                onClick = { onNavigateToManagement(1) },
                                modifier = Modifier.weight(1f)
                            )
                            ModuleJumpCard(
                                icon = Icons.Rounded.Favorite,
                                label = strings.tabReproduction,
                                tint = MaterialTheme.colorScheme.secondary,
                                onClick = { onNavigateToManagement(2) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ModuleJumpCard(
                                icon = Icons.Rounded.EmojiEvents,
                                label = strings.tabTraining,
                                tint = MaterialTheme.colorScheme.primary,
                                onClick = { onNavigateToManagement(3) },
                                modifier = Modifier.weight(1f)
                            )
                            ModuleJumpCard(
                                icon = Icons.Rounded.Handyman,
                                label = strings.structureMaintenance,
                                tint = SuccessEmerald,
                                onClick = { onNavigateToManagement(4) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Theme Switch (Black & Yellow vs Daylight)
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = if (isDarkMode) Icons.Rounded.DarkMode else Icons.Rounded.WbSunny,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isDarkMode) "Preto & Amarelo (Alto Contraste)" else "Modo Claro (Sob o Sol)",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Alterne entre o tema Preto + Amarelo e o tema claro diurno.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isDarkMode,
                        onCheckedChange = onToggleDarkMode,
                        modifier = Modifier.testTag("dark_mode_switch")
                    )
                }
            }
        }

        // Language Switcher (PT / EN)
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.languageSectionTitle, style = MaterialTheme.typography.titleLarge)
                    Text(
                        strings.languageSectionSub,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = appLanguage == AppLanguage.PT,
                            onClick = { onChangeLanguage(AppLanguage.PT) },
                            label = { Text("Português (PT)") },
                            modifier = Modifier.testTag("lang_chip_pt")
                        )
                        FilterChip(
                            selected = appLanguage == AppLanguage.EN,
                            onClick = { onChangeLanguage(AppLanguage.EN) },
                            label = { Text("English (EN)") },
                            modifier = Modifier.testTag("lang_chip_en")
                        )
                    }
                }
            }
        }

        // Backup & CSV Export
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.exportSectionTitle, style = MaterialTheme.typography.titleLarge)
                    Text(
                        strings.exportSectionSub,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onExportHerdCsv,
                            modifier = Modifier.weight(1f).testTag("settings_export_herd"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(strings.exportHerdCsv, style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = onExportStockCsv,
                            modifier = Modifier.weight(1f).testTag("settings_export_stock"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(strings.exportStockCsv, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    if (effectiveRole == AppRole.ADMIN) {
                        OutlinedButton(
                            onClick = onExportFinanceCsv,
                            modifier = Modifier.fillMaxWidth().testTag("settings_export_finance"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.exportFinanceCsv)
                        }
                    }
                }
            }
        }

        // Audit Log Viewer
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.auditSectionTitle, style = MaterialTheme.typography.titleLarge)
                    Text(
                        strings.auditSectionSub,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilledTonalButton(
                        onClick = { showAuditDialog = true },
                        modifier = Modifier.fillMaxWidth().testTag("settings_open_audit_log"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("${strings.viewAuditLogBtn} (${auditLogs.size})")
                    }
                }
            }
        }

        // Multi-tenant Workspace Switcher
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Propriedades (Multi-Haras)", style = MaterialTheme.typography.titleLarge)
                        Row {
                            TextButton(onClick = { showRedeemCodeDialog = true }) {
                                Text("Código")
                            }
                            TextButton(onClick = { showNewOrgDialog = true }) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(2.dp))
                                Text("Nova")
                            }
                        }
                    }

                    organizations.forEach { org ->
                        val isSelected = org.id == activeOrg.id
                        Surface(
                            onClick = { onSelectOrg(org.id) },
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        org.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        "${OrgType.fromRaw(org.type).label} • ${org.city}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isSelected) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = "Ativa", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onSeedDemo,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Carregar Dados Realistas nesta Propriedade")
                    }
                }
            }
        }

        // Team Invite Code Generator (Admin)
        if (effectiveRole == AppRole.ADMIN) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Convite da Equipe por Código", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Gere um código de acesso para tratadores, veterinários ou treinadores entrarem neste Haras.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!generatedInviteCode.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text("Código Ativo:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                        Text(
                                            generatedInviteCode,
                                            style = MaterialTheme.typography.headlineSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Row {
                                        TextButton(onClick = {
                                            clipboard.setText(AnnotatedString(generatedInviteCode))
                                        }) {
                                            Text("Copiar")
                                        }
                                        IconButton(onClick = onClearInviteCode) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Fechar código")
                                        }
                                    }
                                }
                            }
                        }
                        Button(
                            onClick = { showCreateInviteDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Key, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Gerar Código de Convite")
                        }
                    }
                }
            }
        }

        // Role Switcher / Access Levels
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Níveis de Acesso (Papel Ativo)", style = MaterialTheme.typography.titleLarge)
                        RoleBadge(role = effectiveRole)
                    }
                    Text(
                        "Alterne a visão para testar as permissões de cada função da equipe (incluindo o Modo Tratador sem dados financeiros).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    AppRole.entries.forEach { role ->
                        val active = effectiveRole == role
                        Surface(
                            onClick = {
                                onSetPreviewRole(if (role == AppRole.ADMIN && previewRoleOverride != null) null else role)
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("role_option_${role.name}")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                RadioButton(selected = active, onClick = {
                                    onSetPreviewRole(if (role == AppRole.ADMIN && previewRoleOverride != null) null else role)
                                })
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        role.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        role.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (active) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Team Members
        if (effectiveRole == AppRole.ADMIN) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Equipe da Propriedade (${members.size})", style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = { showNewMemberDialog = true }) {
                        Text("+ Membro")
                    }
                }
            }
            items(members, key = { it.id }) { m ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(m.displayName, style = MaterialTheme.typography.titleMedium)
                            Text(m.email.ifBlank { "Equipe local" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        RoleBadge(role = AppRole.fromRaw(m.role))
                    }
                }
            }
        }

        // Account & Sign Out
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Conta Conectada", style = MaterialTheme.typography.titleLarge)
                    Text("$userName ($userEmail)", style = MaterialTheme.typography.bodyMedium)
                    Button(
                        onClick = onSignOut,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.signOutBtn)
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    if (showAuditDialog) {
        AuditLogDialog(
            logs = auditLogs,
            onDismiss = { showAuditDialog = false }
        )
    }

    if (showNewOrgDialog) {
        var name by remember { mutableStateOf("") }
        var city by remember { mutableStateOf("") }
        var type by remember { mutableStateOf(OrgType.CTE) }
        var demo by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showNewOrgDialog = false },
            title = { Text("Nova Propriedade") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nome do Haras / CTE *") }, singleLine = true)
                    OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("Cidade / UF") }, singleLine = true)
                    OrgType.entries.forEach { t ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = type == t, onClick = { type = t })
                            Text(t.label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = demo, onCheckedChange = { demo = it })
                        Text("Carregar dados de demonstração", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateOrg(name, type, city, demo)
                        showNewOrgDialog = false
                    },
                    enabled = name.trim().length >= 2
                ) { Text("Criar") }
            },
            dismissButton = { TextButton(onClick = { showNewOrgDialog = false }) { Text("Cancelar") } }
        )
    }

    if (showRedeemCodeDialog) {
        var codeInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showRedeemCodeDialog = false },
            title = { Text("Entrar com Código de Convite") },
            text = {
                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { codeInput = it.uppercase() },
                    label = { Text("Código do Haras (ex: EQG-1234)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRedeemInviteCode(codeInput)
                        showRedeemCodeDialog = false
                    },
                    enabled = codeInput.trim().length >= 3
                ) { Text("Vincular") }
            },
            dismissButton = { TextButton(onClick = { showRedeemCodeDialog = false }) { Text("Cancelar") } }
        )
    }

    if (showCreateInviteDialog) {
        var inviteRole by remember { mutableStateOf(AppRole.TRATADOR) }
        AlertDialog(
            onDismissRequest = { showCreateInviteDialog = false },
            title = { Text("Função do Convidado") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppRole.entries.forEach { r ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = inviteRole == r, onClick = { inviteRole = r })
                            Column {
                                Text(r.label, style = MaterialTheme.typography.bodyMedium)
                                Text(r.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onGenerateInviteCode(inviteRole)
                        showCreateInviteDialog = false
                    }
                ) { Text("Gerar Código") }
            },
            dismissButton = { TextButton(onClick = { showCreateInviteDialog = false }) { Text("Cancelar") } }
        )
    }

    if (showNewMemberDialog) {
        var mName by remember { mutableStateOf("") }
        var mEmail by remember { mutableStateOf("") }
        var mRole by remember { mutableStateOf(AppRole.TRATADOR) }
        AlertDialog(
            onDismissRequest = { showNewMemberDialog = false },
            title = { Text("Adicionar Membro da Equipe") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = mName, onValueChange = { mName = it }, label = { Text("Nome *") }, singleLine = true)
                    OutlinedTextField(value = mEmail, onValueChange = { mEmail = it }, label = { Text("E-mail") }, singleLine = true)
                    AppRole.entries.forEach { r ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = mRole == r, onClick = { mRole = r })
                            Text(r.label, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddMember(mName, mEmail, mRole)
                        showNewMemberDialog = false
                    },
                    enabled = mName.trim().isNotEmpty()
                ) { Text("Salvar") }
            },
            dismissButton = { TextButton(onClick = { showNewMemberDialog = false }) { Text("Cancelar") } }
        )
    }
}

@Composable
private fun ModuleJumpCard(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
        modifier = modifier.heightIn(min = 76.dp)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.height(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}
