package com.vijay.aiphone.messaging

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.vijay.aiphone.core.model.AppError
import com.vijay.aiphone.core.model.AppResult
import com.vijay.aiphone.domain.contract.ContactMatch
import com.vijay.aiphone.domain.contract.ContactsFinder
import com.vijay.aiphone.domain.contract.WhatsAppHandoff
import com.vijay.aiphone.domain.model.WhatsAppDraft
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Authorized Contacts lookup for drafting WhatsApp messages.
 * Contacts are read only on demand and never uploaded automatically.
 */
@Singleton
class AndroidContactsFinder @Inject constructor(
    @ApplicationContext private val context: Context,
) : ContactsFinder {

    override fun findContactByName(query: String): AppResult<List<ContactMatch>> {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            return AppResult.Failure(
                AppError.PermissionDenied(
                    permissionName = Manifest.permission.READ_CONTACTS,
                    message = "Contacts permission is needed to find '${query.take(30)}'. You can grant it in Permission Dashboard.",
                ),
            )
        }

        val escapedQuery = query.trim()
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")

        if (escapedQuery.isEmpty()) {
            return AppResult.Success(emptyList())
        }

        val results = mutableListOf<ContactMatch>()
        return try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                ),
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ? ESCAPE '\\'",
                arrayOf("%$escapedQuery%"),
                null,
            )?.use { cursor ->
                while (cursor.moveToNext() && results.size < MAX_CONTACT_RESULTS) {
                    val name = cursor.getString(0) ?: continue
                    val number = cursor.getString(1) ?: continue
                    results.add(ContactMatch(name, number))
                }
            }
            AppResult.Success(results)
        } catch (e: Exception) {
            AppResult.Failure(
                AppError.PlatformFailure("Failed to query contacts: ${e.localizedMessage}"),
            )
        }
    }

    private companion object {
        const val MAX_CONTACT_RESULTS = 10
    }
}

/**
 * Safe WhatsApp handoff using supported public Android intents only.
 * Never accesses WhatsApp private databases or sends messages silently.
 * Always invoked AFTER explicit L2 user confirmation with recipient & message preview.
 */
@Singleton
class AndroidWhatsAppHandoff @Inject constructor(
    @ApplicationContext private val context: Context,
) : WhatsAppHandoff {

    override fun isWhatsAppInstalled(): Boolean = resolveInstalledPackage() != null

    private fun resolveInstalledPackage(): String? {
        val pm = context.packageManager
        return try {
            pm.getPackageInfo(WHATSAPP_PKG, 0)
            WHATSAPP_PKG
        } catch (_: Exception) {
            try {
                pm.getPackageInfo(WHATSAPP_BUSINESS_PKG, 0)
                WHATSAPP_BUSINESS_PKG
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun normalizePhoneForWaMe(rawPhone: String): String? {
        val sanitized = rawPhone.replace(Regex("[^0-9+]"), "")
        val digitsOnly = sanitized.removePrefix("+")
        if (digitsOnly.length < 10 || digitsOnly.length > 15) return null
        return if (!sanitized.startsWith("+") && digitsOnly.matches(INDIAN_LOCAL_MOBILE_REGEX)) {
            "91$digitsOnly"
        } else {
            digitsOnly
        }
    }

    override fun openDraftInWhatsApp(draft: WhatsAppDraft): AppResult<String> {
        val installedPkg = resolveInstalledPackage()
            ?: return AppResult.Failure(
                AppError.PlatformFailure("WhatsApp is not installed on this device."),
            )

        return try {
            val encodedText = Uri.encode(draft.message)
            val normalizedPhone = draft.phoneNumber?.let(::normalizePhoneForWaMe)
            val intent = if (normalizedPhone != null) {
                Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$normalizedPhone?text=$encodedText")).apply {
                    setPackage(installedPkg)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            } else {
                // Supported share handoff when no verified phone number is provided
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    setPackage(installedPkg)
                    putExtra(Intent.EXTRA_TEXT, draft.message)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(intent)
            AppResult.Success("Opened WhatsApp draft for ${draft.recipientName}. Please tap Send inside WhatsApp.")
        } catch (e: Exception) {
            AppResult.Failure(
                AppError.PlatformFailure("Could not hand off draft to WhatsApp: ${e.localizedMessage}"),
            )
        }
    }

    private companion object {
        const val WHATSAPP_PKG = "com.whatsapp"
        const val WHATSAPP_BUSINESS_PKG = "com.whatsapp.w4b"
        val INDIAN_LOCAL_MOBILE_REGEX = Regex("^[6-9]\\d{9}$")
    }
}
