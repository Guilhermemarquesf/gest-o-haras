package com.example.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.ui.theme.CarbonOutline
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SolarYellow
import com.example.ui.theme.SuccessEmerald

private val ShowcaseBg = ObsidianBlack
private val ShowcaseCardBg = CarbonSurface
private val ShowcaseBorder = CarbonOutline
private val BrightGold = SolarYellow
private val BrightAmber = Color(0xFFFBBF24)
private val BrightMint = Color(0xFF4ADE80)
private val BrightSky = Color(0xFF38BDF8)

@Composable
fun AuthScreen(
    onPendingInviteCode: (String) -> Unit,
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showEmailInfoModal by remember { mutableStateOf(false) }
    var showInviteModal by remember { mutableStateOf(false) }
    var inviteCodeInput by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
            scope = scope
        )
    }

    val startGoogleLogin: () -> Unit = {
        isLoading = true
        errorMessage = null
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isLoading = false
                onAuthSuccess()
            },
            onAuthError = { msg ->
                isLoading = false
                errorMessage = msg
            },
            scope = scope,
            onAuthCancelled = {
                isLoading = false
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ShowcaseBg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(178.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_haras_hero),
                    contentDescription = "Haras EquiGestão Pro",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.25f),
                                    ShowcaseBg.copy(alpha = 0.97f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                ) {
                    Surface(
                        color = BrightGold,
                        shape = RoundedCornerShape(50.dp)
                    ) {
                        Text(
                            text = "AGRITECH EQUESTRE • IA & QR",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = ObsidianBlack,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "EquiGestão Pro",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Gestão completa de Haras, CTEs, Plantel, IA na Nota Fiscal e QR da Baia.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.88f),
                        maxLines = 2
                    )
                }
            }

            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FeatureCompactCard(
                        icon = Icons.Rounded.HealthAndSafety,
                        tint = BrightMint,
                        title = "Sanidade & GTA",
                        subtitle = "Alertas AIE, Mormo, lotes e validades.",
                        modifier = Modifier.weight(1f)
                    )
                    FeatureCompactCard(
                        icon = Icons.Rounded.AutoAwesome,
                        tint = BrightGold,
                        title = "IA Nota & Voz",
                        subtitle = "Foto da nota fiscal e comando de campo.",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FeatureCompactCard(
                        icon = Icons.Rounded.QrCode2,
                        tint = BrightAmber,
                        title = "QR Code na Baia",
                        subtitle = "Etiqueta da baia e ficha instantânea.",
                        modifier = Modifier.weight(1f)
                    )
                    FeatureCompactCard(
                        icon = Icons.Rounded.AccountBalanceWallet,
                        tint = BrightSky,
                        title = "Multi-Haras & CTE",
                        subtitle = "Rateio de custos e modo offline.",
                        modifier = Modifier.weight(1f)
                    )
                }

                if (errorMessage != null) {
                    Surface(
                        color = Color(0xFF450A0A),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = errorMessage!!,
                            color = Color(0xFFFEE2E2),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Button(
                    onClick = startGoogleLogin,
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("google_sign_in_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrightGold,
                        contentColor = ObsidianBlack
                    )
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = ObsidianBlack,
                            strokeWidth = 2.5.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Conectando...", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null, tint = ObsidianBlack)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            "Entrar com Google",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    TextButton(
                        onClick = { showEmailInfoModal = true },
                        modifier = Modifier.testTag("email_login_option")
                    ) {
                        Icon(
                            Icons.Rounded.Email,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Acesso da Equipe / Tratador",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                    }

                    TextButton(
                        onClick = { showInviteModal = true },
                        modifier = Modifier.testTag("invite_code_option")
                    ) {
                        Icon(
                            Icons.Rounded.Key,
                            contentDescription = null,
                            tint = BrightGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Fui convidado por um Haras (Inserir Código)",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = BrightGold
                        )
                    }
                }
            }
        }
    }

    if (showEmailInfoModal) {
        AlertDialog(
            onDismissRequest = { showEmailInfoModal = false },
            title = { Text("Acesso Fácil da Equipe") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Para sua segurança e facilidade, o acesso ao EquiGestão Pro é feito com apenas 1 toque na sua conta Google já conectada no celular — sem precisar decorar ou digitar senhas.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "• Para proprietários e gestores: toque em \"Entrar com Google\" e crie ou acesse seu Haras em segundos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "• Para tratadores na cocheira: entre com a conta Google do aparelho e use o código de convite do Haras (o Modo Tratador oculta valores financeiros).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showEmailInfoModal = false
                        startGoogleLogin()
                    }
                ) {
                    Text("Entrar com Google")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showEmailInfoModal = false
                        showInviteModal = true
                    }
                ) {
                    Text("Inserir Código")
                }
            }
        )
    }

    if (showInviteModal) {
        AlertDialog(
            onDismissRequest = { showInviteModal = false },
            title = { Text("Entrar com Código do Haras") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Digite o código gerado pelo administrador do Haras ou CTE (ex: EQG-4829). Ao entrar com sua conta Google, você será vinculado automaticamente.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = inviteCodeInput,
                        onValueChange = { inviteCodeInput = it.uppercase() },
                        label = { Text("Código de Convite *") },
                        placeholder = { Text("EQG-0000") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_invite_code_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = inviteCodeInput.trim().uppercase()
                        if (cleaned.isNotEmpty()) {
                            onPendingInviteCode(cleaned)
                        }
                        showInviteModal = false
                        startGoogleLogin()
                    },
                    enabled = inviteCodeInput.trim().length >= 3
                ) {
                    Text("Entrar e Vincular")
                }
            },
            dismissButton = {
                TextButton(onClick = { showInviteModal = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun FeatureCompactCard(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.heightIn(min = 104.dp),
        color = ShowcaseCardBg,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, ShowcaseBorder)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = tint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFD4D4D8),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Start
            )
        }
    }
}
