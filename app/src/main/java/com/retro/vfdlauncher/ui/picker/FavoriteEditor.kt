package com.retro.vfdlauncher.ui.picker

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.retro.vfdlauncher.data.phone.Favorite
import com.retro.vfdlauncher.data.phone.PhoneContact
import com.retro.vfdlauncher.data.phone.PhoneNumbers
import com.retro.vfdlauncher.ui.home.GlowIcon
import com.retro.vfdlauncher.ui.home.VfdButton
import com.retro.vfdlauncher.ui.theme.Vfd
import com.retro.vfdlauncher.ui.theme.VfdIcons
import com.retro.vfdlauncher.ui.theme.glow

private const val NAME_MAX = 10
private const val PER_PAGE = 12

/**
 * Set up one favourite key on the PHONE panel (canvas "Favorite editor"): pick one of the phone's
 * contacts (shared over Bluetooth), 12 per page, with a live preview of the key. Contacts already
 * on another key show "ON F1". When the phone shares no contacts, type a name and number instead.
 */
@Composable
fun FavoriteEditor(
    index: Int,
    current: Favorite?,
    favorites: List<Favorite?>,
    /** The phone's contacts; null while loading. */
    contacts: List<PhoneContact>?,
    /** Why [contacts] is empty, or null. */
    note: String?,
    onAllowContacts: () -> Unit,
    onSave: (Favorite) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    val slot = "F${index + 1}"
    val list = contacts.orEmpty()
    // Start on the current contact, if it is in the list.
    var picked by remember(index, list) {
        mutableIntStateOf(current?.let { c -> list.indexOfFirst { PhoneNumbers.same(it.number, c.number) } } ?: -1)
    }
    var page by remember(index, list) { mutableIntStateOf(if (picked >= 0) picked / PER_PAGE else 0) }
    var error by remember(index) { mutableStateOf<String?>(null) }
    var name by remember(index) { mutableStateOf(current?.name.orEmpty().uppercase().take(NAME_MAX)) }
    var number by remember(index) { mutableStateOf(current?.number.orEmpty()) }
    val clipboard = LocalClipboardManager.current
    val pages = maxOf(1, (list.size + PER_PAGE - 1) / PER_PAGE)
    val pick = list.getOrNull(picked)
    val previewName = (if (list.isEmpty()) name.trim() else pick?.name ?: current?.name)?.uppercase()?.take(NAME_MAX)?.ifBlank { null }

    fun keyOf(c: PhoneContact): String? =
        favorites.withIndex().firstOrNull { (i, f) -> i != index && f != null && PhoneNumbers.same(f.number, c.number) }
            ?.let { "F${it.index + 1}" }

    fun save() {
        if (list.isEmpty()) {
            if (number.count { it.isDigit() } < 3) { error = "TYPE A PHONE NUMBER FIRST."; return }
            onSave(Favorite(name.trim().uppercase().ifEmpty { number.trim() }.take(NAME_MAX), number.trim()))
            return
        }
        val c = pick ?: run { error = "PICK A CONTACT FIRST."; return }
        onSave(Favorite(c.name.uppercase().take(NAME_MAX), c.number))
    }

    val hint = when {
        error != null -> error!! to Vfd.Amber
        contacts == null -> "LOOKING FOR THE PHONE'S CONTACTS…" to Vfd.Teal.copy(alpha = 0.75f)
        note != null -> note.replace('\n', ' ') to Vfd.Amber
        pick != null -> "$slot WILL CALL ${pick.name.uppercase()} THROUGH THE PHONE. TAP SAVE." to Vfd.Teal
        else -> "TAP A CONTACT FROM THE PHONE PAIRED OVER BLUETOOTH." to Vfd.Teal.copy(alpha = 0.75f)
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier
                .padding(top = 40.dp)
                .width(1040.dp)
                .background(Vfd.Panel, RoundedCornerShape(10.dp))
                .border(2.dp, Vfd.Teal.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                .clickable(remember { MutableInteractionSource() }, indication = null) { /* swallow */ }
                .padding(horizontal = 24.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(
                    "FAVORITE KEY $slot",
                    Modifier.weight(1f),
                    style = glow(Vfd.Teal, 26.sp, 4.sp, blur = 8f, family = Vfd.Orbitron, weight = FontWeight.Bold),
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    BasicText("PREVIEW", style = glow(Vfd.Teal.copy(alpha = 0.75f), 18.sp, 2.sp, blur = 0f))
                    Box(
                        Modifier
                            .size(48.dp)
                            .border(2.dp, Vfd.Amber, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            previewName?.take(1) ?: "+",
                            style = glow(Vfd.Amber, 22.sp, blur = 8f, family = Vfd.Orbitron, weight = FontWeight.Bold),
                        )
                    }
                    BasicText(
                        previewName ?: "ADD",
                        Modifier.widthIn(min = 110.dp),
                        style = glow(Vfd.Teal, 20.sp, 1.sp, blur = 4f),
                        maxLines = 1,
                    )
                }
            }

            BasicText(hint.first, style = glow(hint.second, 18.sp, 2.sp, blur = 0f), maxLines = 1, overflow = TextOverflow.Ellipsis)

            Row(
                Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(if (list.isEmpty()) "NO CONTACTS: TYPE A NAME AND NUMBER" else "PHONE CONTACTS (BLUETOOTH)", Modifier.weight(1f), style = glow(Vfd.Amber, 18.sp, 3.sp, blur = 0f))
                PageKey(VfdIcons.ChevronLeft, "previous contacts", enabled = page > 0) { page-- }
                BasicText(
                    "${page + 1}/$pages",
                    Modifier.width(64.dp),
                    style = glow(Vfd.Teal, 18.sp, 2.sp, blur = 0f).copy(textAlign = TextAlign.Center),
                )
                PageKey(VfdIcons.ChevronRight, "more contacts", enabled = page < pages - 1) { page++ }
            }

            Box(
                Modifier
                    .fillMaxWidth()
                    .height(318.dp),
            ) {
                if (list.isEmpty()) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .border(1.dp, Vfd.Teal.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
                    ) {
                        // No contacts shared by the phone: type the key's name and number.
                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.weight(1f)) {
                                Field("NAME", name, { name = it.uppercase().take(NAME_MAX); error = null }, KeyboardType.Text, KeyboardCapitalization.Characters)
                            }
                            Box(Modifier.weight(1.3f)) {
                                Field("PHONE NUMBER", number, { number = it; error = null }, KeyboardType.Phone, KeyboardCapitalization.None)
                            }
                            VfdButton(Modifier.size(128.dp, 64.dp), border = Vfd.Amber.copy(alpha = 0.7f), onClickLabel = "paste number", onClick = {
                                clipboard.getText()?.text?.trim()?.takeIf { it.isNotEmpty() }?.let { number = it; error = null }
                            }) {
                                BasicText("PASTE", style = glow(Vfd.Amber, 20.sp, 3.sp, blur = 4f))
                            }
                        }
                        if (note?.startsWith("ALLOW") == true) {
                            VfdButton(Modifier.size(320.dp, 64.dp), border = Vfd.Amber, fill = Vfd.Amber.copy(alpha = 0.08f), onClickLabel = "allow contacts access", onClick = onAllowContacts) {
                                BasicText("ALLOW CONTACTS", style = glow(Vfd.Amber, 20.sp, 3.sp, blur = 4f))
                            }
                        }
                    }
                } else {
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (row in 0 until 4) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                for (col in 0 until 3) {
                                    val i = page * PER_PAGE + row * 3 + col
                                    val c = list.getOrNull(i)
                                    Box(
                                        Modifier
                                            .weight(1f)
                                            .fillMaxHeight(),
                                    ) {
                                        if (c != null) ContactKey(c, keyOf(c), picked == i) { picked = i; error = null }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                Modifier.padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                VfdButton(Modifier.size(180.dp, 64.dp), border = Vfd.Teal, fill = Vfd.Teal, onClickLabel = "save", onClick = ::save) {
                    BasicText("SAVE", style = glow(Vfd.Panel, 20.sp, 3.sp, blur = 0f, family = Vfd.Orbitron, weight = FontWeight.Bold))
                }
                if (current != null) {
                    VfdButton(Modifier.size(200.dp, 64.dp), border = Vfd.Amber.copy(alpha = 0.7f), onClickLabel = "clear key", onClick = onClear) {
                        BasicText("CLEAR KEY", style = glow(Vfd.Amber, 20.sp, 3.sp, blur = 4f))
                    }
                }
                VfdButton(Modifier.size(180.dp, 64.dp), border = Vfd.Teal.copy(alpha = 0.55f), onClickLabel = "cancel", onClick = onDismiss) {
                    BasicText("CANCEL", style = glow(Vfd.Teal, 20.sp, 3.sp, blur = 4f))
                }
                BasicText(
                    "CONTACTS COME FROM YOUR PHONE. NEW ONES APPEAR AFTER THE NEXT BLUETOOTH SYNC.",
                    Modifier.weight(1f),
                    style = glow(Vfd.Teal.copy(alpha = 0.75f), 16.sp, 1.sp, blur = 0f).copy(textAlign = TextAlign.End, lineHeight = 20.sp),
                    maxLines = 2,
                )
            }
        }
    }
}

@Composable
private fun PageKey(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    VfdButton(
        Modifier
            .size(56.dp, 44.dp)
            .alpha(if (enabled) 1f else 0.35f),
        border = Vfd.Teal.copy(alpha = 0.6f),
        shape = RoundedCornerShape(8.dp),
        onClickLabel = label,
        onClick = { if (enabled) onClick() },
    ) {
        GlowIcon(icon, Vfd.Teal, 22.dp, glow = false)
    }
}

@Composable
private fun ContactKey(c: PhoneContact, onKey: String?, selected: Boolean, onClick: () -> Unit) {
    VfdButton(
        Modifier.fillMaxSize(),
        border = if (selected) Vfd.Teal else Vfd.Teal.copy(alpha = 0.45f),
        fill = if (selected) Vfd.Teal.copy(alpha = 0.18f) else Color.Transparent,
        onClickLabel = "use ${c.name}" + (onKey?.let { ", already on $it" } ?: ""),
        onClick = onClick,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier
                    .size(44.dp)
                    .border(2.dp, Vfd.Amber.copy(alpha = 0.8f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(c.name.take(1).uppercase(), style = glow(Vfd.Amber, 18.sp, blur = 0f, family = Vfd.Orbitron, weight = FontWeight.Bold))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                BasicText(c.name.uppercase(), style = glow(Vfd.Teal, 22.sp, 2.sp, blur = 0f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                BasicText(c.number, style = glow(Vfd.Teal.copy(alpha = 0.75f), 16.sp, 1.sp, blur = 0f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (onKey != null) {
                Box(
                    Modifier
                        .border(1.dp, Vfd.Amber.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    BasicText("ON $onKey", style = glow(Vfd.Amber, 15.sp, 1.sp, blur = 0f))
                }
            }
        }
    }
}
