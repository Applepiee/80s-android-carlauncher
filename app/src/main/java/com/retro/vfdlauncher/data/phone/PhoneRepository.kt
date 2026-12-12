package com.retro.vfdlauncher.data.phone

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CallLog
import android.provider.ContactsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** A favourite key: name on the key and the number it calls. */
data class Favorite(val name: String, val number: String)

/** A contact from the phonebook the phone shares over Bluetooth. */
data class PhoneContact(val name: String, val number: String)

enum class CallKind { INCOMING, OUTGOING, MISSED }

data class RecentCall(val name: String, val number: String, val kind: CallKind, val whenLabel: String)

/** Pure number helpers, unit-tested. */
object PhoneNumbers {
    /**
     * Same number, whether written "+32 470 12 34 56", "0470 12 34 56" or "0032470123456": the last
     * 9 digits match (a Belgian or Dutch number without its country code or leading 0).
     */
    fun same(a: String, b: String): Boolean {
        val da = a.filter { it.isDigit() }
        val db = b.filter { it.isDigit() }
        if (da.length < 6 || db.length < 6) return false
        val n = minOf(9, da.length, db.length)
        return da.takeLast(n) == db.takeLast(n)
    }

    /** Digits and the dialling characters a tel: link may hold. */
    fun dialable(number: String): String = number.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
}

/**
 * PHONE through the phone paired over Bluetooth: the head unit's own Bluetooth phone app
 * (com.nwd.android.phone on the ATOTO S8L) syncs the phone's contacts and call history and places
 * the calls. This reads what that sync shares with Android (contacts, call log) and hands calls to
 * that app. What exactly the unit shares is shown in the PHONE section of the session inspector.
 */
class PhoneRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences("phone", Context.MODE_PRIVATE)

    private val _favorites = MutableStateFlow(List(COUNT) { load(it) })
    val favorites: StateFlow<List<Favorite?>> = _favorites.asStateFlow()

    fun setFavorite(index: Int, f: Favorite?) {
        prefs.edit().apply {
            if (f == null) { remove("name$index"); remove("number$index") } else { putString("name$index", f.name); putString("number$index", f.number) }
        }.apply()
        _favorites.value = _favorites.value.toMutableList().also { it[index] = f }
    }

    private fun load(i: Int): Favorite? {
        val number = prefs.getString("number$i", null) ?: return null
        return Favorite(prefs.getString("name$i", null).orEmpty(), number)
    }

    private fun granted(p: String) = context.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    fun canReadContacts() = granted(Manifest.permission.READ_CONTACTS)
    fun canReadCallLog() = granted(Manifest.permission.READ_CALL_LOG)
    fun canCall() = granted(Manifest.permission.CALL_PHONE)

    /** The head unit's Bluetooth phone app, if it has a known one. */
    fun btPhonePackage(): String? = BT_PHONE_PACKAGES.firstOrNull { pkg ->
        runCatching { context.packageManager.getPackageInfo(pkg, 0) }.isSuccess
    }

    /** Contacts with a number, A–Z, one entry per number; empty without permission or before a sync. */
    suspend fun contacts(): List<PhoneContact> = withContext(Dispatchers.IO) {
        if (!canReadContacts()) return@withContext emptyList()
        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
                null, null, null,
            )?.use { c ->
                val out = mutableListOf<PhoneContact>()
                while (c.moveToNext()) {
                    val number = c.getString(1)?.trim().orEmpty()
                    if (number.count { it.isDigit() } < 3) continue
                    out += PhoneContact(c.getString(0)?.trim()?.takeIf { it.isNotEmpty() } ?: number, number)
                }
                out
            }.orEmpty()
                .distinctBy { it.number.filter(Char::isDigit).takeLast(9) + "|" + it.name.uppercase(Locale.ROOT) }
                .sortedBy { it.name.uppercase(Locale.getDefault()) }
        }.getOrDefault(emptyList())
    }

    /** Latest [limit] calls from Android's call log; empty if not allowed or nothing is written there. */
    suspend fun recentCalls(limit: Int = 4): List<RecentCall> = withContext(Dispatchers.IO) {
        if (!canReadCallLog()) return@withContext emptyList()
        runCatching {
            context.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.CACHED_NAME, CallLog.Calls.TYPE, CallLog.Calls.DATE),
                null, null, "${CallLog.Calls.DATE} DESC",
            )?.use { c ->
                val out = mutableListOf<RecentCall>()
                while (c.moveToNext() && out.size < limit) {
                    val number = c.getString(0).orEmpty()
                    val name = c.getString(1)?.takeIf { it.isNotBlank() } ?: number
                    val kind = when (c.getInt(2)) {
                        CallLog.Calls.OUTGOING_TYPE -> CallKind.OUTGOING
                        CallLog.Calls.MISSED_TYPE, CallLog.Calls.REJECTED_TYPE -> CallKind.MISSED
                        else -> CallKind.INCOMING
                    }
                    out += RecentCall(name.uppercase(Locale.getDefault()), number, kind, whenLabel(c.getLong(3)))
                }
                out
            }.orEmpty()
        }.getOrDefault(emptyList())
    }

    /** "09:41" today, "YESTERDAY", else the weekday ("FRI"). */
    private fun whenLabel(epochMs: Long): String {
        val zone = ZoneId.systemDefault()
        val t = Instant.ofEpochMilli(epochMs).atZone(zone)
        val today = LocalDate.now(zone)
        return when (t.toLocalDate()) {
            today -> t.format(DateTimeFormatter.ofPattern("HH:mm"))
            today.minusDays(1) -> "YESTERDAY"
            else -> t.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).uppercase(Locale.getDefault()).take(3)
        }
    }

    private fun resolves(i: Intent) = context.packageManager.resolveActivity(i, 0) != null

    /**
     * Call [number] over the paired phone: the Bluetooth phone app's own "call" screen when it has
     * one, else its dialler with the number filled in, else any dialler. The unit has no SIM, so
     * Android's own calling does not work here.
     */
    fun callIntent(number: String): Intent? {
        val uri = Uri.fromParts("tel", PhoneNumbers.dialable(number), null)
        val bt = btPhonePackage()
        val candidates = buildList {
            if (bt != null) {
                add(Intent(Intent.ACTION_CALL, uri).setPackage(bt))
                add(Intent(Intent.ACTION_DIAL, uri).setPackage(bt))
                add(Intent(Intent.ACTION_VIEW, uri).setPackage(bt))
            }
            add(Intent(Intent.ACTION_DIAL, uri))
        }
        return candidates.firstOrNull(::resolves)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    /** KEYPAD & CONTACTS: the Bluetooth phone app. */
    fun openPhoneIntent(): Intent? =
        btPhonePackage()?.let { context.packageManager.getLaunchIntentForPackage(it) }
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** PHONE section of the session inspector: what the Bluetooth phone app shares with Android. */
    suspend fun describe(): String = withContext(Dispatchers.IO) {
        buildString {
            appendLine("PHONE (Bluetooth)")
            val bt = btPhonePackage()
            appendLine("  bluetooth phone app: ${bt ?: "none of ${BT_PHONE_PACKAGES.joinToString()}"}")
            appendLine("  permissions: contacts=${canReadContacts()} callLog=${canReadCallLog()} call=${canCall()}")
            val sample = Uri.fromParts("tel", "0470123456", null)
            listOf(Intent.ACTION_CALL, Intent.ACTION_DIAL, Intent.ACTION_VIEW).forEach { action ->
                val who = context.packageManager.queryIntentActivities(Intent(action, sample), 0)
                    .joinToString { it.activityInfo.packageName + "/" + it.activityInfo.name.substringAfterLast('.') }
                appendLine("  ${action.substringAfterLast('.')} tel: → ${who.ifEmpty { "nobody" }}")
            }
            if (canReadContacts()) {
                val byAccount = runCatching {
                    context.contentResolver.query(
                        ContactsContract.RawContacts.CONTENT_URI,
                        arrayOf(ContactsContract.RawContacts.ACCOUNT_TYPE), null, null, null,
                    )?.use { c ->
                        val m = sortedMapOf<String, Int>()
                        while (c.moveToNext()) { val k = c.getString(0) ?: "(local)"; m[k] = (m[k] ?: 0) + 1 }
                        m
                    }
                }.getOrNull().orEmpty()
                appendLine("  contacts by account: ${if (byAccount.isEmpty()) "none" else byAccount.entries.joinToString { "${it.key}=${it.value}" }}")
            }
            if (canReadCallLog()) {
                val n = runCatching {
                    context.contentResolver.query(CallLog.Calls.CONTENT_URI, arrayOf(CallLog.Calls._ID), null, null, null)?.use { it.count }
                }.getOrNull()
                appendLine("  call log entries: ${n ?: "unreadable"}")
            }
            // Content providers the phone apps export: where the phonebook may live instead.
            (BT_PHONE_PACKAGES + BT_SERVICE_PACKAGES).forEach { pkg ->
                val info = runCatching { context.packageManager.getPackageInfo(pkg, PackageManager.GET_PROVIDERS) }.getOrNull() ?: return@forEach
                val providers = info.providers.orEmpty().joinToString { "${it.authority}${if (it.exported) "" else " (private)"}" }
                appendLine("  $pkg providers: ${providers.ifEmpty { "none" }}")
            }
        }
    }

    companion object {
        const val COUNT = 6

        /** Bluetooth phone apps of head units: NWD (ATOTO S8L), then common others. */
        val BT_PHONE_PACKAGES = listOf("com.nwd.android.phone", "com.atoto.btphone", "com.syu.bt", "com.microntek.bluetooth", "com.fyt.btphone")
        private val BT_SERVICE_PACKAGES = listOf("com.bt.bc03")
    }
}
