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
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f)),
                modifier = Modifier.size(92.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Storefront,
                        contentDescription = stringResource(R.string.app_name),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(48.dp)
                    )
                }
            }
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
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Storefront,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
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

    Box(modifier = Modifier.fillMaxSize()) {
        CeramicAmbientBackdrop(accentAlpha = 0.28f)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Top brand wordmark + Offline status badge
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .staggeredEntrance(0, reducedMotion),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primary,
                            shadowElevation = 2.dp,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Storefront,
                                    contentDescription = stringResource(R.string.app_name),
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = semantics.successContainer,
                        border = BorderStroke(1.dp, semantics.success.copy(alpha = 0.25f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(semantics.success)
                            )
                            Text(
                                text = "Offline-First",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = semantics.onSuccessContainer
                            )
                        }
                    }
                }

                // Editorial ceramic hero card
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = semantics.cardElevated,
                    shadowElevation = 10.dp,
                    border = BorderStroke(1.dp, semantics.borderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .staggeredEntrance(1, reducedMotion)
                ) {
                    Box {
                        AsyncBrandedArtwork(
                            drawableRes = R.drawable.img_auth_hero_1798258369950,
                            contentDescription = "Modern retail checkout counter",
                            aspectRatio = 16f / 10f,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(68.dp)
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.4f))
                                    )
                                )
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = semantics.cardElevated.copy(alpha = 0.94f),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VerifiedUser,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Retail · Cafe · Wholesale",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // Elevated Ceramic Login Action Card
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = semantics.cardElevated,
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, semantics.borderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .staggeredEntrance(2, reducedMotion)
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.auth_title),
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = stringResource(R.string.auth_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }

                        AnimatedVisibility(visible = authDiagnostic != null || errorMessage != null) {
                            val diag = authDiagnostic
                            val isMismatch = diag?.isConfigMismatch == true
                            val containerColor = if (isMismatch) semantics.warningContainer else MaterialTheme.colorScheme.errorContainer
                            val contentColor = if (isMismatch) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onErrorContainer
                            val borderColor = if (isMismatch) semantics.warning.copy(alpha = 0.45f) else MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = containerColor,
                                border = BorderStroke(1.dp, borderColor),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .offset { IntOffset(errorShake.value.roundToInt(), 0) }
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
                                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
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
                                                    onClick = {
                                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                        cm?.setPrimaryClip(ClipData.newPlainText("NexusPOS SHA-1", diag.sha1))
                                                        shaCopied = true
                                                    },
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

                        Spacer(Modifier.height(2.dp))

                        Button(
                            onClick = {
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
                            },
                            enabled = !isLoading,
                            shape = RoundedCornerShape(16.dp),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("google_sign_in_button")
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "Signing in…",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            } else {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f),
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.AccountCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = stringResource(R.string.auth_google_button),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HorizontalDivider(
                                modifier = Modifier.weight(1f),
                                color = semantics.borderSubtle
                            )
                            Text(
                                text = "OR",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            HorizontalDivider(
                                modifier = Modifier.weight(1f),
                                color = semantics.borderSubtle
                            )
                        }

                        OutlinedButton(
                            onClick = onContinueLocalOnly,
                            enabled = !isLoading,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, semantics.borderSubtle),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = semantics.inputResting
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("continue_local_only_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Storage,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.auth_local_only_button),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Text(
                            text = stringResource(R.string.auth_local_only_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // 3-column Trust Pillar Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .staggeredEntrance(3, reducedMotion),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AuthTrustBadge(
                        icon = Icons.Rounded.CloudOff,
                        label = "Offline Ready",
                        modifier = Modifier.weight(1f)
                    )
                    AuthTrustBadge(
                        icon = Icons.Rounded.Lock,
                        label = "PBKDF2 PIN",
                        modifier = Modifier.weight(1f)
                    )
                    AuthTrustBadge(
                        icon = Icons.Rounded.Sync,
                        label = "Cloud Sync",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthTrustBadge(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier
) {
    val semantics = LocalNexusSemanticColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = semantics.inputResting,
        border = BorderStroke(1.dp, semantics.borderSubtle.copy(alpha = 0.65f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}
