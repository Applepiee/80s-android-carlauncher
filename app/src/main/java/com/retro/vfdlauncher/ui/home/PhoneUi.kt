package com.retro.vfdlauncher.ui.home

import android.os.SystemClock
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.retro.vfdlauncher.data.phone.CallInfo
import com.retro.vfdlauncher.data.phone.CallStage
import com.retro.vfdlauncher.data.phone.Favorite
import com.retro.vfdlauncher.ui.theme.Vfd
import com.retro.vfdlauncher.ui.theme.VfdIcons
import com.retro.vfdlauncher.ui.theme.glow
import com.retro.vfdlauncher.ui.theme.vfdPanel
import kotlinx.coroutines.delay

/** Missed calls and HANG UP, from the canvas. */
internal val CallRed = Color(0xFFFF6A4D)
private val Edge = Vfd.Teal.copy(alpha = 0.7f)

// ---------------------------------------------------------------- PHONE panel (canvas: Call-Phone)

/**
 * WHATSAPP FAVORITES in place of the media section: six large keys, 3 × 2. The head unit only has
 * a data SIM, so a tap starts a WhatsApp voice call; hold a key to edit it. WhatsApp shares no
 * call history, so there is no recent-calls list. Empty keys say ADD and open the editor.
 */
@Composable
internal fun WhatsAppFavoritesPanel(favorites: List<Favorite?>, onCall: (Int) -> Unit, onEdit: (Int) -> Unit, modifier: Modifier) {
    Column(
        modifier
            .vfdPanel()
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(30.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText("WHATSAPP FAVORITES", style = glow(Vfd.Teal, 22.sp, 4.sp, blur = 6f))
            BasicText("TAP = CALL · HOLD = EDIT", style = glow(Vfd.Amber, 18.sp, 2.sp, blur = 6f))
        }
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            for (row in 0 until 2) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    for (col in 0 until 3) {
                        val i = row * 3 + col
                        FavoriteKey(i, favorites.getOrNull(i), { onCall(i) }, { onEdit(i) }, Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        }
    }
}

@Composable
private fun FavoriteKey(index: Int, f: Favorite?, onCall: () -> Unit, onEdit: () -> Unit, modifier: Modifier) {
    val slot = "F${index + 1}"
    if (f == null) {
        // Dashed in the canvas; a thin dim border reads the same on the VFD glass.
        VfdButton(
            modifier,
            border = Vfd.Teal.copy(alpha = 0.45f),
            shape = RoundedCornerShape(12.dp),
            onClickLabel = "Favorite $slot is empty: pick a contact",
            onLongClick = onEdit,
            onClick = onEdit,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier
                        .size(64.dp)
                        .border(2.dp, Vfd.Teal.copy(alpha = 0.6f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText("+", style = glow(Vfd.Teal.copy(alpha = 0.8f), 30.sp, blur = 0f, family = Vfd.Orbitron, weight = FontWeight.Bold))
                }
                BasicText("ADD", style = glow(Vfd.Teal.copy(alpha = 0.8f), 24.sp, 3.sp, blur = 0f))
                BasicText("$slot · PICK A CONTACT", style = glow(Vfd.Amber, 15.sp, 2.sp, blur = 0f), maxLines = 1)
            }
        }
        return
    }
    val name = f.name.uppercase().ifBlank { f.number }
    VfdButton(
        modifier,
        border = Vfd.Teal.copy(alpha = 0.6f),
        shape = RoundedCornerShape(12.dp),
        onClickLabel = "WhatsApp call to $name",
        onLongClick = onEdit,
        onClick = onCall,
    ) {
        Column(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                Modifier
                    .size(64.dp)
                    .border(2.dp, Vfd.Amber, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(name.take(1), style = glow(Vfd.Amber, 28.sp, blur = 8f, family = Vfd.Orbitron, weight = FontWeight.Bold))
            }
            BasicText(name, style = glow(Vfd.Teal, 28.sp, 2.sp, blur = 8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (f.number != name) {
                BasicText(f.number, style = glow(Vfd.Teal.copy(alpha = 0.75f), 16.sp, 1.sp, blur = 0f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            BasicText("$slot · WHATSAPP CALL", style = glow(Vfd.Amber, 15.sp, 2.sp, blur = 0f), maxLines = 1)
        }
    }
}

/** BACK TO MUSIC / RADIO and OPEN WHATSAPP. */
@Composable
internal fun PhoneBottomRow(mediaWord: String, onBack: () -> Unit, onOpenWhatsApp: () -> Unit, modifier: Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        VfdButton(
            Modifier
                .weight(1f)
                .fillMaxHeight(),
            border = Edge,
            onClickLabel = mediaWord.lowercase(),
            onClick = onBack,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GlowIcon(VfdIcons.ChevronLeft, Vfd.Teal, 28.dp, glow = false)
                BasicText(mediaWord, style = glow(Vfd.Teal, 20.sp, 3.sp, blur = 4f))
            }
        }
        VfdButton(
            Modifier
                .weight(1.4f)
                .fillMaxHeight(),
            border = Vfd.Amber,
            fill = Vfd.Amber.copy(alpha = 0.08f),
            onClickLabel = "Open WhatsApp",
            onClick = onOpenWhatsApp,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GlowIcon(VfdIcons.OpenApp, Vfd.Amber, 28.dp, glow = false)
                BasicText("OPEN WHATSAPP", style = glow(Vfd.Amber, 20.sp, 3.sp, blur = 4f))
            }
        }
    }
}

// ---------------------------------------------------------------- call bar (canvas: Call-Ringing / -Active / -Fallback)

/**
 * Replaces the small control row during a call, from WhatsApp's call notification.
 * Ringing: HANG UP, OPEN WHATSAPP, ANSWER (the notification's own buttons). In call / calling:
 * OPEN WHATSAPP + HANG UP. Ringing without buttons: OPEN WHATSAPP to answer there.
 * A Bluetooth phone's call says PHONE instead of WHATSAPP.
 */
@Composable
internal fun CallBar(call: CallInfo, onAnswer: () -> Unit, onHangUp: () -> Unit, onOpenApp: () -> Unit, modifier: Modifier) {
    val live = call.stage == CallStage.ACTIVE || call.stage == CallStage.CALLING
    val edge = if (live) Vfd.Teal else Vfd.Amber
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(call.connectedAt) {
        while (call.connectedAt != null) {
            now = SystemClock.elapsedRealtime()
            delay(1_000L)
        }
    }
    val app = call.appWord
    val label = when (call.stage) {
        CallStage.ACTIVE -> "$app · " + (call.connectedAt?.let { mmss((now - it) / 1000) } ?: "")
        CallStage.CALLING -> "$app · CALLING…"
        CallStage.RINGING_NO_BUTTONS -> "$app CALL · ANSWER IN $app"
        CallStage.RINGING -> "$app CALL"
    }
    // Ringing: the handset pulses.
    val pulse = rememberInfiniteTransition(label = "ring")
        .animateFloat(1f, 0.35f, infiniteRepeatable(tween(600, easing = LinearEasing), RepeatMode.Reverse), label = "a")
    Row(
        modifier
            .halo(edge.copy(alpha = if (live) 0.14f else 0.22f), 10.dp, 8.dp)
            .background(Vfd.Panel, RoundedCornerShape(10.dp))
            .border(2.dp, edge, RoundedCornerShape(10.dp))
            .padding(start = 18.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.alpha(if (call.stage == CallStage.ACTIVE) 1f else pulse.value)) {
            GlowIcon(VfdIcons.Ringing, edge, 36.dp, glow = false)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            BasicText(label, style = glow(Vfd.Amber, 18.sp, 2.sp, blur = 6f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                BasicText(call.name.uppercase(), style = glow(Vfd.Teal, 30.sp, 2.sp, blur = 10f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                call.number?.let { BasicText(it, style = glow(Vfd.Teal, 18.sp, 1.sp, blur = 0f), maxLines = 1) }
            }
        }
        when (call.stage) {
            CallStage.RINGING -> {
                CallKey("HANG UP", VfdIcons.HangUp, 156.dp, CallRed, CallRed.copy(alpha = 0.16f), onHangUp)
                OpenAppKey(app, 136.dp, Vfd.Amber.copy(alpha = 0.8f), Vfd.Amber, onOpenApp)
                CallKey("ANSWER", VfdIcons.Phone, 168.dp, Vfd.Panel, Vfd.Teal, onAnswer, border = Vfd.Teal)
            }
            CallStage.ACTIVE, CallStage.CALLING -> {
                OpenAppKey(app, 150.dp, Edge, Vfd.Teal, onOpenApp)
                CallKey("HANG UP", VfdIcons.HangUp, 188.dp, CallRed, CallRed.copy(alpha = 0.16f), onHangUp)
            }
            CallStage.RINGING_NO_BUTTONS ->
                CallKey("OPEN $app", VfdIcons.OpenApp, 264.dp, Vfd.Amber, Vfd.Amber.copy(alpha = 0.12f), onOpenApp, border = Vfd.Amber)
        }
    }
}

/** OPEN / WHATSAPP on two lines, to leave room for HANG UP and ANSWER. */
@Composable
private fun OpenAppKey(app: String, width: Dp, border: Color, color: Color, onClick: () -> Unit) {
    VfdButton(Modifier.size(width, 68.dp), border = border, shape = RoundedCornerShape(12.dp), onClickLabel = "Open ${app.lowercase()}", onClick = onClick) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BasicText("OPEN", style = glow(color, 17.sp, 2.sp, blur = 0f))
            BasicText(app, style = glow(color, 17.sp, 2.sp, blur = 0f), maxLines = 1)
        }
    }
}

@Composable
private fun CallKey(
    word: String,
    icon: ImageVector,
    width: Dp,
    color: Color,
    fill: Color,
    onClick: () -> Unit,
    border: Color = color,
) {
    VfdButton(Modifier.size(width, 68.dp), border = border, fill = fill, shape = RoundedCornerShape(12.dp), onClickLabel = word.lowercase(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlowIcon(icon, color, 28.dp, glow = false)
            BasicText(word, style = glow(color, 18.sp, 1.sp, blur = 0f, family = Vfd.Orbitron, weight = FontWeight.Bold), maxLines = 1)
        }
    }
}

private fun mmss(s: Long): String = "%02d:%02d".format(s / 60, s % 60)
