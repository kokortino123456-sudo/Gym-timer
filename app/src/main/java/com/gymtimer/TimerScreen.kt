package com.gymtimer

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle

private enum class Phase { IDLE, RUNNING, DONE }

private const val MIN_SECONDS = 5
private const val MAX_SECONDS = 60 * 60
private const val STEP_SECONDS = 15

/** How long the button keeps showing DONE after a timer ends before going back to START. */
private const val DONE_LINGER_MS = 10 * 60 * 1000L
private val PRESETS = listOf(30, 45, 60, 90, 120, 180, 300)

/** Tabular digits so the countdown doesn't wobble as numbers change. */
private val Tabular = TextStyle(fontFeatureSettings = "tnum")

@Composable
fun TimerScreen() {
    val context = LocalContext.current
    val store = remember { TimerStore(context) }
    val haptics = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var selected by remember { mutableIntStateOf(store.selectedSeconds) }
    var total by remember { mutableIntStateOf(store.totalSeconds) }
    var endAt by remember { mutableLongStateOf(store.endAtMillis) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var notificationsOn by remember { mutableStateOf(Notifications.canPost(context)) }

    // While the screen is visible: re-check notifications (the user may be coming back from
    // Settings) and tick once per frame until the running timer ends.
    LaunchedEffect(endAt, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            notificationsOn = Notifications.canPost(context)
            now = System.currentTimeMillis()
            while (endAt != 0L && now < endAt) {
                withFrameMillis { }
                now = System.currentTimeMillis()
            }
        }
    }

    val phase = when {
        endAt == 0L -> Phase.IDLE
        now < endAt -> Phase.RUNNING
        now - endAt < DONE_LINGER_MS -> Phase.DONE
        else -> Phase.IDLE
    }
    val remainingMs = (endAt - now).coerceAtLeast(0L)
    val remainingSeconds = ((remainingMs + 999) / 1000).toInt()
    val progress = when (phase) {
        Phase.IDLE -> 1f
        Phase.RUNNING -> if (total > 0) (remainingMs / (total * 1000f)).coerceIn(0f, 1f) else 0f
        Phase.DONE -> 0f
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { notificationsOn = Notifications.canPost(context) }

    fun start() {
        // Android 13+: ask for notification permission the first time a timer is started.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !store.askedNotificationPermission &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            store.askedNotificationPermission = true
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        TimerScheduler.start(context, store, selected)
        total = selected
        now = System.currentTimeMillis()
        endAt = store.endAtMillis
    }

    fun stop() {
        TimerScheduler.cancel(context, store)
        endAt = 0L
    }

    fun select(seconds: Int) {
        selected = seconds.coerceIn(MIN_SECONDS, MAX_SECONDS)
        store.selectedSeconds = selected
        if (phase == Phase.DONE) stop() // back to START, clear the finished notification
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "GYM TIMER",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 4.sp,
            modifier = Modifier.padding(top = 8.dp),
        )
        if (!notificationsOn) {
            NotificationBanner(onClick = { context.openNotificationSettings() })
        }

        Spacer(Modifier.weight(1f))
        BigButton(
            phase = phase,
            remainingSeconds = remainingSeconds,
            selectedSeconds = selected,
            progress = progress,
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                if (phase == Phase.RUNNING) stop() else start()
            },
        )
        Spacer(Modifier.weight(1f))

        DurationPicker(selected = selected, onChange = { select(it) })
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun BigButton(
    phase: Phase,
    remainingSeconds: Int,
    selectedSeconds: Int,
    progress: Float,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, label = "press")

    val accent = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    val ink = MaterialTheme.colorScheme.onPrimary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val actionLabel = when (phase) {
        Phase.IDLE -> "Start timer"
        Phase.RUNNING -> "Stop timer"
        Phase.DONE -> "Start again"
    }

    Box(
        modifier = Modifier
            .fillMaxWidth(0.85f)
            .aspectRatio(1f)
            .scale(scale)
            .clip(CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClickLabel = actionLabel,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            if (phase == Phase.RUNNING) {
                val stroke = 16.dp.toPx()
                val topLeft = Offset(stroke / 2, stroke / 2)
                val arcSize = Size(size.width - stroke, size.height - stroke)
                drawCircle(color = RunningFill)
                drawArc(
                    color = track, startAngle = 0f, sweepAngle = 360f, useCenter = false,
                    topLeft = topLeft, size = arcSize, style = Stroke(stroke),
                )
                drawArc(
                    color = accent, startAngle = -90f, sweepAngle = 360f * progress, useCenter = false,
                    topLeft = topLeft, size = arcSize, style = Stroke(stroke, cap = StrokeCap.Round),
                )
            } else {
                drawCircle(color = accent)
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            when (phase) {
                Phase.IDLE -> {
                    BigText("START", ink, 56.sp)
                    SmallText(formatSeconds(selectedSeconds), ink.copy(alpha = 0.7f))
                }
                Phase.RUNNING -> {
                    BigText(
                        formatSeconds(remainingSeconds),
                        Color.White,
                        if (remainingSeconds >= 600) 64.sp else 80.sp,
                    )
                    SmallText("TAP TO STOP", muted)
                }
                Phase.DONE -> {
                    BigText("DONE", ink, 56.sp)
                    SmallText("TAP TO GO AGAIN", ink.copy(alpha = 0.7f))
                }
            }
        }
    }
}

@Composable
private fun DurationPicker(selected: Int, onChange: (Int) -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "REST TIME",
            color = muted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 3.sp,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 8.dp),
        ) {
            RoundButton("−$STEP_SECONDS", enabled = selected > MIN_SECONDS) {
                onChange(selected - STEP_SECONDS)
            }
            Text(
                text = formatSeconds(selected),
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 40.sp,
                fontWeight = FontWeight.Bold,
                style = Tabular,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 150.dp),
            )
            RoundButton("+$STEP_SECONDS", enabled = selected < MAX_SECONDS) {
                onChange(selected + STEP_SECONDS)
            }
        }
        Row(
            modifier = Modifier
                .padding(top = 16.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PRESETS.forEach { seconds ->
                PresetChip(formatSeconds(seconds), selected == seconds) { onChange(seconds) }
            }
        }
    }
}

@Composable
private fun RoundButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(60.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (enabled) MaterialTheme.colorScheme.onBackground else Muted.copy(alpha = 0.4f),
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun PresetChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        Text(text = text, color = fg, fontSize = 16.sp, fontWeight = FontWeight.Bold, style = Tabular)
    }
}

@Composable
private fun NotificationBanner(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF3B1F1F))
            .clickable(onClick = onClick)
            .padding(14.dp),
    ) {
        Text(
            text = "Notifications are off: you'll hear the sound, but get no alert or vibration. Tap to turn them on.",
            color = Color(0xFFFFB4AB),
            fontSize = 14.sp,
        )
    }
}

@Composable
private fun BigText(text: String, color: Color, size: TextUnit) {
    Text(
        text = text,
        color = color,
        fontSize = size,
        fontWeight = FontWeight.Black,
        style = Tabular,
        maxLines = 1,
    )
}

@Composable
private fun SmallText(text: String, color: Color) {
    Text(
        text = text,
        color = color,
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 2.sp,
        style = Tabular,
    )
}

private fun formatSeconds(total: Int): String =
    "${total / 60}:${(total % 60).toString().padStart(2, '0')}"

private fun Context.openNotificationSettings() {
    startActivity(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}
