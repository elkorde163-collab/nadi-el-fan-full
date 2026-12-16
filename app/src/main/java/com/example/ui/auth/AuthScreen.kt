package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import coil.compose.AsyncImage
import com.example.R
import com.example.core.LocalAppStrings
import com.example.ui.theme.AubergineSurface
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ElevatedAubergine
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.MidnightViolet
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PlatinumSilver
import com.example.ui.theme.PrimaryIvory
import com.example.ui.theme.PrimaryViolet
import com.example.ui.theme.SecondaryMist
import com.example.ui.theme.SoftOrchid
import com.example.ui.theme.VelvetBorder
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val activity = context.findActivity() ?: run {
        onAuthError("Unable to launch Google Sign-In without an Activity context")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type returned")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Sign in failed")
        }
    }
}

fun signOut(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}

@Composable
fun AuthScreen(
    currentLanguage: String,
    onToggleLanguage: () -> Unit,
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val strings = LocalAppStrings.current

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showRecoveryInfo by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        withFrameNanos { }
        delay(500L)
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
            scope = scope
        )
    }

    val pagerState = rememberPagerState(pageCount = { 3 })
    val pulseTransition = rememberInfiniteTransition(label = "auth_pulse")
    val wavePhase by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "wave_phase"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ObsidianBg, MidnightViolet, Color(0xFF1D1038), ObsidianBg)
                )
            )
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar: Brand pill + Bilingual switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AsyncImage(
                        model = R.drawable.nadi_icon_fg_1797409665526,
                        contentDescription = "NADI EL FAN Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, ChampagneGold, CircleShape)
                    )
                    Column {
                        Text(
                            text = "NADI EL FAN",
                            style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 1.4.sp),
                            color = PrimaryIvory,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "نادي الفن",
                            style = MaterialTheme.typography.labelSmall,
                            color = ChampagneGold
                        )
                    }
                }

                OutlinedButton(
                    onClick = onToggleLanguage,
                    border = BorderStroke(1.dp, VelvetBorder),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.testTag("auth_language_toggle")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Language,
                        contentDescription = strings.language,
                        tint = ChampagneGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (currentLanguage == "ar") "English" else "العربية",
                        color = PrimaryIvory,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Luxury Onboarding Carousel
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxWidth()
            ) { page ->
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = AubergineSurface.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, VelvetBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        when (page) {
                            0 -> {
                                AsyncImage(
                                    model = R.drawable.img_onboarding_mic,
                                    contentDescription = "Live Voice Salons",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(176.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .border(1.dp, VelvetBorder, RoundedCornerShape(18.dp))
                                )
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    text = if (strings.isArabic) "مجالس صوتية فاخرة" else "Live Acoustic Salons",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = PrimaryIvory,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = if (strings.isArabic) {
                                        "استضف غرفاً صوتية عالية النقاء بتحكم كامل في المقاعد والمشرفين."
                                    } else {
                                        "Host crystal-clear voice stages with curated speaker seats, moderation, and live gifts."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SecondaryMist,
                                    textAlign = TextAlign.Center
                                )
                            }
                            1 -> {
                                AsyncImage(
                                    model = R.drawable.img_privacy_crest,
                                    contentDescription = "Strict Account Privacy",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(176.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .border(1.dp, VelvetBorder, RoundedCornerShape(18.dp))
                                )
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    text = if (strings.isArabic) "خصوصية حسابات صارمة" else "Private By Design",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = PrimaryIvory,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = if (strings.isArabic) {
                                        "لا تظهر الحسابات في قوائم عامة. يتم العثور عليك فقط بالمعرف العام الدقيق."
                                    } else {
                                        "No public member directories or random suggestions. Connect intentionally by exact ID."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SecondaryMist,
                                    textAlign = TextAlign.Center
                                )
                            }
                            else -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(176.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(
                                            Brush.linearGradient(
                                                listOf(MidnightViolet, Color(0xFF28194B), ElevatedAubergine)
                                            )
                                        )
                                        .border(1.dp, ChampagneGold.copy(alpha = 0.35f), RoundedCornerShape(18.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Box(
                                            modifier = Modifier
                                                .size(72.dp)
                                                .clip(CircleShape)
                                                .background(PrimaryViolet.copy(alpha = 0.25f))
                                                .border(1.5.dp, ChampagneGold, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Mic,
                                                contentDescription = null,
                                                tint = ChampagneGold,
                                                modifier = Modifier.size(34.dp)
                                            )
                                        }
                                        Spacer(Modifier.height(14.dp))
                                        Canvas(
                                            modifier = Modifier
                                                .fillMaxWidth(0.7f)
                                                .height(34.dp)
                                        ) {
                                            val barCount = 22
                                            val gap = 5.dp.toPx()
                                            val barWidth = (size.width - gap * (barCount - 1)) / barCount
                                            for (i in 0 until barCount) {
                                                val factor = kotlin.math.abs(
                                                    kotlin.math.sin((i * 0.45f) + wavePhase * Math.PI.toFloat())
                                                )
                                                val barH = (size.height * (0.22f + 0.78f * factor)).coerceAtLeast(5f)
                                                val top = (size.height - barH) / 2f
                                                drawRoundRect(
                                                    brush = Brush.verticalGradient(listOf(ChampagneGold, PrimaryViolet)),
                                                    topLeft = Offset(i * (barWidth + gap), top),
                                                    size = Size(barWidth, barH),
                                                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                                                )
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    text = if (strings.isArabic) "تواصل • شارك • استمتع" else "Connect • Share • Enjoy",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = PrimaryIvory,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = if (strings.isArabic) {
                                        "رسائل خاصة ومجموعات وهدايا ملكية ومستويات متقدمة."
                                    } else {
                                        "Private friend circles, voice notes, royal gifts, and achievement tiers."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SecondaryMist,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }

            // Pager Dots
            Row(
                modifier = Modifier.padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(3) { index ->
                    val active = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .height(6.dp)
                            .width(if (active) 24.dp else 6.dp)
                            .clip(CircleShape)
                            .background(if (active) PrimaryViolet else VelvetBorder)
                    )
                }
            }

            // Sign-In / Registration Card
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MidnightViolet.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, VelvetBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = strings.tagline,
                        style = MaterialTheme.typography.labelLarge,
                        color = ChampagneGold,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = strings.authSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = SecondaryMist,
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(16.dp))

                    if (errorMessage != null) {
                        Surface(
                            color = LiveCrimson.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, LiveCrimson.copy(alpha = 0.4f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                        ) {
                            Text(
                                text = errorMessage ?: "",
                                color = PrimaryIvory,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            errorMessage = null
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
                                onAuthCancelled = { isLoading = false }
                            )
                        },
                        enabled = !isLoading,
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PrimaryViolet,
                            contentColor = PrimaryIvory
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("google_sign_in_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = ChampagneGold,
                                strokeWidth = 2.5.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.GraphicEq,
                                contentDescription = null,
                                tint = ChampagneGold
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = strings.signInWithGoogle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Security,
                                contentDescription = null,
                                tint = SoftOrchid,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = if (strings.isArabic) "توثيق جوجل الآمن" else "Google Identity",
                                style = MaterialTheme.typography.labelSmall,
                                color = PlatinumSilver
                            )
                        }
                        TextButton(onClick = { showRecoveryInfo = true }) {
                            Icon(
                                imageVector = Icons.Filled.HelpOutline,
                                contentDescription = null,
                                tint = SecondaryMist,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (strings.isArabic) "استعادة الحساب" else "Account Recovery",
                                style = MaterialTheme.typography.labelSmall,
                                color = SoftOrchid
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRecoveryInfo) {
        AlertDialog(
            onDismissRequest = { showRecoveryInfo = false },
            containerColor = AubergineSurface,
            shape = RoundedCornerShape(24.dp),
            icon = { Icon(Icons.Filled.Lock, contentDescription = null, tint = ChampagneGold) },
            title = {
                Text(
                    text = if (strings.isArabic) "استعادة وأمان الحساب" else "Account Recovery & Access",
                    color = ChampagneGold
                )
            },
            text = {
                Text(
                    text = if (strings.isArabic) {
                        "يرتبط حسابك في نادي الفن ومعرفك العام (NF) ومحفظتك مباشرة بحساب جوجل الخاص بك. لاستعادة الوصول على أي جهاز، قم بتسجيل الدخول بنفس حساب جوجل أو استعد كلمة مرور جوجل من إعدادات حساب جوجل."
                    } else {
                        "Your NADI EL FAN profile, Public ID (NF), friends, and wallet are securely bound to your Google Account. Sign in with the same Google Account on any device to restore access instantly, or use Google Account Recovery if you forgot your Google password."
                    },
                    color = PrimaryIvory,
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(
                    onClick = { showRecoveryInfo = false },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryViolet)
                ) {
                    Text(strings.close)
                }
            }
        )
    }
}
