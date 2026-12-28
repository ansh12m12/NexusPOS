package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import com.example.R
import com.example.core.auth.AuthDiagnostic
import com.example.core.auth.onGoogleSignInClicked
import com.example.ui.components.AsyncBrandedArtwork
import com.example.ui.components.MotionSpec
import com.example.ui.components.NexusBrandMark
import com.example.ui.components.rememberReducedMotion
import com.example.ui.components.staggeredEntrance
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.MonoTabularStyle
import kotlin.math.roundToInt

/**
 * Subtle architectural ceramic ring backdrop shared across Splash, Onboarding, Login,
 * and Store Setup screens. Strictly uses theme tokens for Light / Dark / OLED parity.
 */
@Composable
private fun CeramicAmbientBackdrop(
    modifier: Modifier = Modifier,
    accentAlpha: Float = 0.24f
) {
    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val bg = MaterialTheme.colorScheme.background
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        primaryContainer.copy(alpha = accentAlpha),
                        bg,
                        bg
                    )
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = primary.copy(alpha = 0.055f),
                radius = size.minDimension * 0.62f,
                center = Offset(size.width * 0.92f, size.height * 0.06f),
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(
                color = primary.copy(alpha = 0.045f),
                radius = size.minDimension * 0.44f,
                center = Offset(size.width * 0.05f, size.height * 0.9f)
            )
        }
    }
}

@Composable
fun SplashScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.88f)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = Color.White.copy(alpha = 0.06f),
                radius = size.minDimension * 0.58f,
                center = Offset(size.width * 0.85f, size.height * 0.14f),
                style = Stroke(width = 1.5.dp.toPx())
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.05f),
                radius = size.minDimension * 0.4f,
                center = Offset(size.width * 0.1f, size.height * 0.86f)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            NexusBrandMark(
                size = 96.dp,
                cornerRadius = 26.dp,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.35f)),
                shadowElevation = 10.dp
            )
            Spacer(Modifier.height(22.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.onPrimary
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.tagline),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 36.dp)
            )
            Spacer(Modifier.height(30.dp))
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

private data class OnboardingPage(
    val titleRes: Int,
    val bodyRes: Int,
    val icon: ImageVector,
    val badge: String,
    val artworkRes: Int
)

@Composable
fun OnboardingScreen(onComplete: () -> Unit) {
    val semantics = LocalNexusSemanticColors.current
    val reducedMotion = rememberReducedMotion()
    val pages = remember {
        listOf(
            OnboardingPage(
                titleRes = R.string.onboarding_title_1,
                bodyRes = R.string.onboarding_body_1,
                icon = Icons.Rounded.CloudOff,
                badge = "OFFLINE FIRST",
                artworkRes = R.drawable.img_auth_hero_1798258369950
            ),
            OnboardingPage(
                titleRes = R.string.onboarding_title_2,
                bodyRes = R.string.onboarding_body_2,
                icon = Icons.Rounded.VerifiedUser,
                badge = "MULTI-STORE READY",
                artworkRes = R.drawable.img_setup_header_1798258346072
            ),
            OnboardingPage(
                titleRes = R.string.onboarding_title_3,
                bodyRes = R.string.onboarding_body_3,
                icon = Icons.Rounded.Shield,
                badge = "SECURITY & AUDIT",
                artworkRes = R.drawable.img_auth_hero_1798258369950
            )
        )
    }
    var pageIndex by remember { mutableIntStateOf(0) }

    Box(modifier = Modifier.fillMaxSize()) {
        CeramicAmbientBackdrop()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 520.dp)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Brand + Skip row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        NexusBrandMark(
                            size = 36.dp,
                            cornerRadius = 11.dp,
                            shadowElevation = 2.dp
                        )
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    TextButton(
                        onClick = onComplete,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("onboarding_skip_button")
                    ) {
                        Text(
                            text = stringResource(R.string.onboarding_skip),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Editorial center card
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.Center
                ) {
                    AnimatedContent(
                        targetState = pages[pageIndex],
                        transitionSpec = {
                            (slideInHorizontally { it / 4 } + fadeIn(tween(220))) togetherWith
                                (slideOutHorizontally { -it / 4 } + fadeOut(tween(180)))
                        },
                        label = "onboarding_step"
                    ) { page ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(28.dp),
                                color = semantics.cardElevated,
                                shadowElevation = 10.dp,
                                border = BorderStroke(1.dp, semantics.borderSubtle),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box {
                                    AsyncBrandedArtwork(
                                        drawableRes = page.artworkRes,
                                        contentDescription = stringResource(page.titleRes),
                                        aspectRatio = 16f / 10f,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(72.dp)
                                            .align(Alignment.BottomCenter)
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(
                                                        Color.Transparent,
                                                        Color.Black.copy(alpha = 0.42f)
                                                    )
                                                )
                                            )
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = semantics.cardElevated.copy(alpha = 0.94f),
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(14.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = page.icon,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = page.badge,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    letterSpacing = 0.8.sp
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(horizontal = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = stringResource(page.titleRes),
                                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onBackground,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = stringResource(page.bodyRes),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                // Bottom ceramic progress dots + pill CTA
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier.staggeredEntrance(1, reducedMotion)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(pages.size) { index ->
                            val isActive = index == pageIndex
                            val dotW by animateDpAsState(
                                targetValue = if (isActive) 30.dp else 8.dp,
                                animationSpec = if (reducedMotion) tween(0) else MotionSpec.snappySpring(),
                                label = "onboarding_dot_w"
                            )
                            Box(
                                modifier = Modifier
                                    .height(8.dp)
                                    .width(dotW)
                                    .clip(CircleShape)
                                    .background(
                                        if (isActive) MaterialTheme.colorScheme.primary
                                        else semantics.borderSubtle
                                    )
                            )
                        }
                    }
                    Button(
                        onClick = {
                            if (pageIndex < pages.lastIndex) pageIndex++ else onComplete()
                        },
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("onboarding_next_button")
                    ) {
                        Text(
                            text = if (pageIndex < pages.lastIndex) stringResource(R.string.onboarding_next)
                            else stringResource(R.string.onboarding_start),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
                    }
                }
            }
        }
    }
}

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    onContinueLocalOnly: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val semantics = LocalNexusSemanticColors.current
    val reducedMotion = rememberReducedMotion()
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var authDiagnostic by remember { mutableStateOf<AuthDiagnostic?>(null) }
    var shaCopied by remember { mutableStateOf(false) }

    val errorShake = remember { Animatable(0f) }
    LaunchedEffect(errorMessage, authDiagnostic) {
        if ((!errorMessage.isNullOrBlank() || authDiagnostic != null) && !reducedMotion) {
            for (dx in listOf(-10f, 10f, -6f, 6f, 0f)) {
                errorShake.animateTo(dx, tween(40))
            }
        }
    }

    val triggerGoogleSignIn = {
        errorMessage = null
        authDiagnostic = null
        shaCopied = false
        isLoading = true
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
            onAuthCancelled = { hint ->
                isLoading = false
                if (!hint.isNullOrBlank()) {
                    errorMessage = hint
                }
            },
            onAuthDiagnostic = { diag ->
                isLoading = false
                authDiagnostic = diag
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        CeramicAmbientBackdrop(accentAlpha = 0.22f)
        androidx.compose.foundation.layout.BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            val isWide = maxWidth >= 760.dp
            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 980.dp)
                        .padding(horizontal = 40.dp, vertical = 28.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(48.dp)
                ) {
                    AuthBrandPanel(
                        centered = false,
                        showCapabilities = true,
                        modifier = Modifier
                            .weight(1f)
                            .staggeredEntrance(0, reducedMotion)
                    )
                    AuthSignInCard(
                        isLoading = isLoading,
                        errorMessage = errorMessage,
                        authDiagnostic = authDiagnostic,
                        shaCopied = shaCopied,
                        errorShakeX = errorShake.value,
                        onCopySha1 = { sha1 ->
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("NexusPOS SHA-1", sha1))
                            shaCopied = true
                        },
                        onGoogleClick = triggerGoogleSignIn,
                        onLocalOnlyClick = onContinueLocalOnly,
                        modifier = Modifier
                            .widthIn(max = 420.dp)
                            .weight(1f)
                            .staggeredEntrance(1, reducedMotion)
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 440.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Spacer(Modifier.height(12.dp))
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(28.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AuthBrandPanel(
                            centered = true,
                            showCapabilities = false,
                            modifier = Modifier.staggeredEntrance(0, reducedMotion)
                        )
                        AuthSignInCard(
                            isLoading = isLoading,
                            errorMessage = errorMessage,
                            authDiagnostic = authDiagnostic,
                            shaCopied = shaCopied,
                            errorShakeX = errorShake.value,
                            onCopySha1 = { sha1 ->
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("NexusPOS SHA-1", sha1))
                                shaCopied = true
                            },
                            onGoogleClick = triggerGoogleSignIn,
                            onLocalOnlyClick = onContinueLocalOnly,
                            modifier = Modifier
                                .fillMaxWidth()
                                .staggeredEntrance(1, reducedMotion)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .padding(top = 24.dp)
                            .staggeredEntrance(2, reducedMotion),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = stringResource(R.string.auth_offline_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthBrandPanel(
    centered: Boolean,
    showCapabilities: Boolean,
    modifier: Modifier = Modifier
) {
    val align = if (centered) Alignment.CenterHorizontally else Alignment.Start
    val textAlign = if (centered) TextAlign.Center else TextAlign.Start
    val semantics = LocalNexusSemanticColors.current

    Column(
        horizontalAlignment = align,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
    ) {
        NexusBrandMark(
            size = if (showCapabilities) 60.dp else 56.dp,
            cornerRadius = 16.dp,
            border = BorderStroke(1.dp, semantics.borderSubtle),
            shadowElevation = 4.dp
        )
        Column(
            horizontalAlignment = align,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp
                ),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = textAlign
            )
            Text(
                text = stringResource(R.string.tagline),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = textAlign
            )
        }
        if (showCapabilities) {
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AuthCapabilityRow(
                    icon = Icons.Rounded.CloudOff,
                    title = "Fast Offline Billing",
                    subtitle = "Ring up sales and print receipts even without internet."
                )
                AuthCapabilityRow(
                    icon = Icons.Rounded.Sync,
                    title = "Seamless Cloud Backup",
                    subtitle = "Sync stores, inventory, and credit ledgers securely."
                )
                AuthCapabilityRow(
                    icon = Icons.Rounded.Shield,
                    title = "Role-Based Staff Access",
                    subtitle = "Switch cashiers in seconds with private counter PINs."
                )
            }
        }
    }
}

@Composable
private fun AuthCapabilityRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
            modifier = Modifier.size(34.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AuthSignInCard(
    isLoading: Boolean,
    errorMessage: String?,
    authDiagnostic: AuthDiagnostic?,
    shaCopied: Boolean,
    errorShakeX: Float,
    onCopySha1: (String) -> Unit,
    onGoogleClick: () -> Unit,
    onLocalOnlyClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantics = LocalNexusSemanticColors.current

    Surface(
        shape = RoundedCornerShape(com.example.ui.theme.NexusRadius.xl),
        color = semantics.cardElevated,
        shadowElevation = com.example.ui.theme.NexusElevation.raised,
        border = BorderStroke(1.dp, semantics.borderSubtle),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.auth_title),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.auth_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = authDiagnostic != null || errorMessage != null) {
                val diag = authDiagnostic
                val isMismatch = diag?.isConfigMismatch == true
                val containerColor = if (isMismatch) semantics.warningContainer else MaterialTheme.colorScheme.errorContainer
                val contentColor = if (isMismatch) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onErrorContainer
                val borderColor = if (isMismatch) semantics.warning.copy(alpha = 0.45f) else MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
                Surface(
                    shape = RoundedCornerShape(com.example.ui.theme.NexusRadius.sm),
                    color = containerColor,
                    border = BorderStroke(1.dp, borderColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset { IntOffset(errorShakeX.roundToInt(), 0) }
                        .testTag("auth_diagnostic_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(18.dp).padding(top = 2.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = diag?.title ?: stringResource(R.string.auth_error_prefix),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = contentColor
                                )
                                Text(
                                    text = diag?.message ?: errorMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = contentColor
                                )
                            }
                        }
                        if (diag != null && diag.sha1.isNotBlank() && diag.sha1 != "unknown") {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                border = BorderStroke(1.dp, semantics.borderSubtle),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "SHA-1 (${diag.packageName})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = diag.sha1,
                                        style = MaterialTheme.typography.bodySmall.merge(MonoTabularStyle),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    TextButton(
                                        onClick = { onCopySha1(diag.sha1) },
                                        modifier = Modifier.testTag("auth_copy_sha1_button")
                                    ) {
                                        Icon(
                                            imageVector = if (shaCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                            contentDescription = "Copy SHA-1 fingerprint",
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (shaCopied) "SHA-1 Copied" else "Copy SHA-1")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Authentic high-contrast Google Sign-In control
            Surface(
                onClick = onGoogleClick,
                enabled = !isLoading,
                shape = RoundedCornerShape(com.example.ui.theme.NexusRadius.sm),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                shadowElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("google_sign_in_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "Signing in…",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    } else {
                        GoogleGLogo(modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.auth_google_button),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HorizontalDivider(
                    modifier = Modifier.weight(1f),
                    color = semantics.borderSubtle
                )
                Text(
                    text = "or",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HorizontalDivider(
                    modifier = Modifier.weight(1f),
                    color = semantics.borderSubtle
                )
            }

            // Intentional Local / Offline Terminal option card
            Surface(
                onClick = onLocalOnlyClick,
                enabled = !isLoading,
                shape = RoundedCornerShape(com.example.ui.theme.NexusRadius.sm),
                color = semantics.inputResting,
                border = BorderStroke(1.dp, semantics.borderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 60.dp)
                    .testTag("continue_local_only_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Storefront,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.auth_local_only_button),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.auth_local_only_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

/**
 * Crisp 4-color Google "G" vector drawn in Compose Canvas for the official sign-in button.
 */
@Composable
private fun GoogleGLogo(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.19f
        val inset = strokeWidth / 2f
        val arcSize = androidx.compose.ui.geometry.Size(
            width = size.width - strokeWidth,
            height = size.height - strokeWidth
        )
        val topLeft = Offset(inset, inset)
        val style = Stroke(width = strokeWidth, cap = androidx.compose.ui.graphics.StrokeCap.Butt)

        // Official Google Identity four-color mark (0° = 3 o'clock, clockwise)
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -6f,
            sweepAngle = 53f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = style
        )
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 45f,
            sweepAngle = 100f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = style
        )
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 143f,
            sweepAngle = 72f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = style
        )
        drawArc(
            color = Color(0xFFEA4335),
            startAngle = 213f,
            sweepAngle = 112f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = style
        )
        // Crossbar
        drawRect(
            color = Color(0xFF4285F4),
            topLeft = Offset(size.width * 0.50f, size.height * 0.50f - strokeWidth / 2f),
            size = androidx.compose.ui.geometry.Size(size.width * 0.48f, strokeWidth)
        )
    }
}
