package dev.lumen.tv.ui.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import dev.lumen.tv.R
import dev.lumen.tv.ui.theme.LocalLumenStyle
import dev.lumen.tv.ui.theme.LumenText
import dev.lumen.tv.ui.theme.Paper
import dev.lumen.tv.ui.theme.Teal
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun ClockCapsule(modifier: Modifier = Modifier) {
    val formatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    var time by remember { mutableStateOf(LocalTime.now().format(formatter)) }
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    // Раз в минуту и только на видимом экране: о новой минуте сообщает система
    DisposableEffect(context, owner) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                time = LocalTime.now().format(formatter)
            }
        }
        var listening = false
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START && !listening) {
                listening = true
                time = LocalTime.now().format(formatter)
                context.registerReceiver(receiver, IntentFilter(Intent.ACTION_TIME_TICK).apply {
                    addAction(Intent.ACTION_TIME_CHANGED)
                    addAction(Intent.ACTION_TIMEZONE_CHANGED)
                })
            } else if (event == Lifecycle.Event.ON_STOP && listening) {
                listening = false
                context.unregisterReceiver(receiver)
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            if (listening) context.unregisterReceiver(receiver)
        }
    }
    val clockDescription = stringResource(R.string.clock_content_description)
    val profileDescription = stringResource(R.string.profile_content_description)
    val style = LocalLumenStyle.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(style.clockFill)
            .border(1.dp, style.clockBorder, RoundedCornerShape(50))
            .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
            .semantics { contentDescription = "$clockDescription $time" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LumenText(
            text = time,
            color = style.clockText,
            fontSize = 20.sp,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.width(10.dp))
        Canvas(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFFFFB6CC),Color(0xFFA65072))))
                .semantics { contentDescription = profileDescription },
        ) {
            drawCircle(
                color = Paper,
                radius = size.minDimension * 0.16f,
                center = Offset(size.width / 2f, size.height * 0.38f),
            )
            drawCircle(
                color = Paper,
                radius = size.minDimension * 0.28f,
                center = Offset(size.width / 2f, size.height * 0.92f),
            )
        }
    }
}
