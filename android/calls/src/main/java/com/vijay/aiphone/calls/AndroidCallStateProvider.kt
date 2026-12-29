package com.vijay.aiphone.calls

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CallLog
import android.provider.ContactsContract
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.vijay.aiphone.domain.contract.CallStateProvider
import com.vijay.aiphone.domain.model.CallerLookupResult
import com.vijay.aiphone.domain.model.CallerUnavailableReason
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Legitimate Call Intelligence adapter using standard Android APIs only.
 * - Handles private, restricted, unknown, and unavailable caller IDs honestly.
 * - Never records calls or bypasses Android dialer restrictions.
 */
@Singleton
class AndroidCallStateProvider @Inject constructor(
    @ApplicationContext private val context: Context,
) : CallStateProvider {

    override fun getLastCallerStatus(): CallerLookupResult {
        val hasPhoneState = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE,
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasPhoneState) {
            return CallerLookupResult.Unavailable(
                reason = "Phone state permission is not granted. Enable it in the Permission Dashboard to inspect OS-provided call state.",
                category = CallerUnavailableReason.PERMISSION_NOT_GRANTED,
            )
        }

        val telephony = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        // TelephonyManager.callState is deprecated in API 31+ in favor of TelephonyCallback listeners,
        // which are only valid for continuous observation. This one-shot snapshot remains gated behind
        // READ_PHONE_STATE for API 26–35 compatibility.
        @Suppress("DEPRECATION")
        val callState = telephony?.callState ?: TelephonyManager.CALL_STATE_IDLE
        val stateLabel = when (callState) {
            TelephonyManager.CALL_STATE_RINGING -> "Ringing"
            TelephonyManager.CALL_STATE_OFFHOOK -> "Call Active"
            else -> "Idle"
        }

        // Never read the historical CallLog during a live incoming call — that would misidentify
        // the previous caller as the current ringing caller.
        if (callState == TelephonyManager.CALL_STATE_RINGING) {
            return CallerLookupResult.Unavailable(
                reason = "A call is currently ringing, but active incoming caller ID is not exposed via one-shot call state without a CallScreeningService role. Previous call log entries are intentionally not shown as the live caller.",
                category = CallerUnavailableReason.UNKNOWN_BY_OS,
            )
        }

        val hasCallLog = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALL_LOG,
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasCallLog) {
            return CallerLookupResult.Unavailable(
                reason = "Current call state is '$stateLabel'. Last completed caller number requires optional Call Log permission.",
                category = CallerUnavailableReason.PERMISSION_NOT_GRANTED,
            )
        }

        return try {
            val cursor = context.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.NUMBER_PRESENTATION),
                null,
                null,
                "${CallLog.Calls.DATE} DESC",
            )
            cursor?.use {
                if (!it.moveToFirst()) {
                    return CallerLookupResult.Unavailable(
                        reason = "No recent call entries are available.",
                        category = CallerUnavailableReason.NO_RECENT_CALL,
                    )
                }
                val presentation = it.getInt(1)
                val number = it.getString(0)?.trim()
                if (presentation == CallLog.Calls.PRESENTATION_RESTRICTED ||
                    presentation == CallLog.Calls.PRESENTATION_PAYPHONE ||
                    presentation == CallLog.Calls.PRESENTATION_UNKNOWN
                ) {
                    return CallerLookupResult.Unavailable(
                        reason = "The caller ID is private, restricted, or unavailable from the carrier/OS.",
                        category = CallerUnavailableReason.PRIVATE_OR_RESTRICTED,
                    )
                }
                if (number.isNullOrBlank()) {
                    return CallerLookupResult.Unavailable(
                        reason = "The OS did not provide a caller number.",
                        category = CallerUnavailableReason.UNKNOWN_BY_OS,
                    )
                }
                val contactName = resolveContactNameIfPermitted(number)
                CallerLookupResult.Identified(
                    displayNumber = number,
                    contactName = contactName,
                    callStateLabel = stateLabel,
                )
            } ?: CallerLookupResult.Unavailable(
                reason = "Call log provider returned no data.",
                category = CallerUnavailableReason.UNKNOWN_BY_OS,
            )
        } catch (e: SecurityException) {
            CallerLookupResult.Unavailable(
                reason = "Android denied access to call log details.",
                category = CallerUnavailableReason.PERMISSION_NOT_GRANTED,
            )
        }
    }

    private fun resolveContactNameIfPermitted(phoneNumber: String): String? {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return null

        return try {
            val uri = ContactsContract.PhoneLookup.CONTENT_FILTER_URI
                .buildUpon()
                .appendPath(phoneNumber)
                .build()
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (_: Exception) {
            null
        }
    }
}
