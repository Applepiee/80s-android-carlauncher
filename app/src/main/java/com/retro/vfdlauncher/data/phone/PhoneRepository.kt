package com.retro.vfdlauncher.data.phone

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.Locale

/** A favourite key: name on the key and the number of the WhatsApp contact it calls. */
data class Favorite(val name: String, val number: String)

/**
 * A contact saved on the head unit that WhatsApp has linked: WhatsApp adds a "voice call" data row
 * to each of them in Android's contacts, and that row is what starts a WhatsApp call.
 */
data class WhatsAppContact(
    /** ContactsContract.Data row id of the WhatsApp voice-call entry. */
    val dataId: Long,
    val name: String,
    /** For display: the number as written in the contact, or "+" and the WhatsApp id's digits. */
    val number: String,
    val mimeType: String,
    val packageName: String,
) {
    val digits: String get() = WhatsApp.digits(number)
}

/** Pure helpers for WhatsApp contacts and numbers, unit-tested. */
object WhatsApp {
    const val PACKAGE = "com.whatsapp"
    const val BUSINESS_PACKAGE = "com.whatsapp.w4b"
    const val VOIP_MIME = "vnd.android.cursor.item/vnd.com.whatsapp.voip.call"
    const val BUSINESS_VOIP_MIME = "vnd.android.cursor.item/vnd.com.whatsapp.w4b.voip.call"

    private val numberInText = Regex("""\+?\d[\d\s().\-/]{4,}\d""")

    fun digits(s: String): String = s.filter { it.isDigit() }

    /**
     * Same number, whether written "+32 470 12 34 56", "0470 12 34 56" or "32470123456@s.whatsapp.net":
     * the last 9 digits match (a Belgian or Dutch number without its country code or leading 0).
     */
    fun sameNumber(a: String, b: String): Boolean {
        val da = digits(a.substringBefore('@'))
        val db = digits(b.substringBefore('@'))
        if (da.length < 6 || db.length < 6) return false
        val n = minOf(9, da.length, db.length)
        return da.takeLast(n) == db.takeLast(n)
    }

    /**
     * The number to show for a WhatsApp voice-call row: from its label ("Voice call +32 470 12 34 56",
     * "Spraakoproep +32 …"), else "+" and the digits of its id ("32470123456@s.whatsapp.net").
     */
    fun displayNumber(label: String?, id: String?): String {
        label?.let { numberInText.find(it)?.value?.trim() }?.let { return it }
        val d = digits(id.orEmpty().substringBefore('@'))
        return if (d.isEmpty()) "" else "+$d"
    }
}

/**
 * The six favourite keys of the PHONE panel and WhatsApp calling. The head unit only has a data
 * SIM, so calls go through WhatsApp; WhatsApp shares no call history, so there are no recent calls.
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

    fun canReadContacts(): Boolean =
        context.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    /** WhatsApp (or WhatsApp Business) if installed. */
    fun whatsAppPackage(): String? = listOf(WhatsApp.PACKAGE, WhatsApp.BUSINESS_PACKAGE).firstOrNull { pkg ->
        runCatching { context.packageManager.getPackageInfo(pkg, 0) }.isSuccess
    }

    /** Contacts saved on the unit that have WhatsApp, A–Z, one entry per number; empty without permission. */
    suspend fun whatsAppContacts(): List<WhatsAppContact> = withContext(Dispatchers.IO) {
        if (!canReadContacts()) return@withContext emptyList()
        runCatching {
            context.contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(
                    ContactsContract.Data._ID,
                    ContactsContract.Data.DISPLAY_NAME,
                    ContactsContract.Data.MIMETYPE,
                    ContactsContract.Data.DATA1,
                    ContactsContract.Data.DATA3,
                ),
                "${ContactsContract.Data.MIMETYPE} IN (?, ?)",
                arrayOf(WhatsApp.VOIP_MIME, WhatsApp.BUSINESS_VOIP_MIME),
                null,
            )?.use { c ->
                val out = mutableListOf<WhatsAppContact>()
                while (c.moveToNext()) {
                    val mime = c.getString(2).orEmpty()
                    val number = WhatsApp.displayNumber(c.getString(4), c.getString(3))
                    if (number.isEmpty()) continue
                    out += WhatsAppContact(
                        dataId = c.getLong(0),
                        name = c.getString(1)?.takeIf { it.isNotBlank() } ?: number,
                        number = number,
                        mimeType = mime,
                        packageName = if (mime == WhatsApp.BUSINESS_VOIP_MIME) WhatsApp.BUSINESS_PACKAGE else WhatsApp.PACKAGE,
                    )
                }
                out
            }.orEmpty()
                // Regular WhatsApp first, so a number in both apps calls through regular WhatsApp.
                .sortedBy { if (it.packageName == WhatsApp.PACKAGE) 0 else 1 }
                .distinctBy { it.digits.takeLast(9) }
                .sortedBy { it.name.uppercase(Locale.getDefault()) }
        }.getOrDefault(emptyList())
    }

    /**
     * WhatsApp voice call to [f]: through the contact's WhatsApp call entry when it is saved on the
     * unit, else WhatsApp's chat with that number (one more tap to call). Null without WhatsApp.
     */
    suspend fun callIntent(f: Favorite): Intent? {
        val contact = whatsAppContacts().firstOrNull { WhatsApp.sameNumber(it.number, f.number) }
        if (contact != null) {
            val uri = ContentUris.withAppendedId(ContactsContract.Data.CONTENT_URI, contact.dataId)
            return Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, contact.mimeType)
                .setPackage(contact.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val pkg = whatsAppPackage() ?: return null
        val digits = WhatsApp.digits(f.number).takeIf { it.length >= 6 } ?: return null
        return Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits"))
            .setPackage(pkg)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    /** OPEN WHATSAPP. */
    fun openWhatsAppIntent(): Intent? =
        whatsAppPackage()?.let { context.packageManager.getLaunchIntentForPackage(it) }
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    companion object {
        const val COUNT = 6
    }
}
