package com.tailgunner450.app

import android.app.Notification
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Reads only what the ride needs from notifications the rider has allowed access to:
 *
 *  - Google Maps' live navigation notification -> turn instruction, distance, ETA, road.
 *    (No notification is ever dismissed or changed, and Maps is not automated in any way.)
 *  - Call-category notifications -> caller name / ringing vs ongoing fallback.
 *
 * Everything is kept in memory on the phone. Media metadata comes from the media session instead.
 */
class DashNotificationListener : NotificationListenerService() {

    private data class CallNote(val caller: String, val ongoing: Boolean, val fromSelf: Boolean)

    private val callNotes = ConcurrentHashMap<String, CallNote>()

    @Volatile private var mapsNavKey: String? = null

    override fun onListenerConnected() {
        super.onListenerConnected()
        callNotes.clear()
        mapsNavKey = null
        CompanionBus.clearGuidanceFreshness()
        val active = runCatching { activeNotifications }.getOrNull() ?: emptyArray()
        // Group summaries first so real notifications win, then everything else.
        for (sbn in active.sortedBy { if ((it.notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) 1 else 0 }) {
            onNotificationPosted(sbn)
        }
        publishCalls()
    }

    override fun onListenerDisconnected() {
        CompanionBus.nav.value = NavInfo()
        CompanionBus.clearGuidanceFreshness()
        callNotes.clear()
        publishCalls()
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (sbn.packageName == NavParser.MAPS) handleMaps(sbn)
        if (sbn.notification?.category == Notification.CATEGORY_CALL && isPhoneCall(sbn)) handleCall(sbn)
    }

    /**
     * Only the system dialer (and this app's own simulated calls) count as phone calls. Social apps
     * tag plenty of ordinary notifications as CATEGORY_CALL (Instagram does), and the stick can only
     * answer or decline a real phone call through Telecom.
     */
    private fun isPhoneCall(sbn: StatusBarNotification): Boolean {
        if (sbn.packageName == packageName) return true
        val dialer = runCatching {
            getSystemService(android.telecom.TelecomManager::class.java)?.defaultDialerPackage
        }.getOrNull()
        return dialer != null && sbn.packageName == dialer
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (sbn.packageName == NavParser.MAPS && sbn.key == mapsNavKey) {
            mapsNavKey = null
            CompanionBus.nav.value = NavInfo()
            CompanionBus.clearGuidanceFreshness()
        }
        if (callNotes.remove(sbn.key) != null) publishCalls()
    }

    // ------------------------------------------------------------------ Maps

    private fun handleMaps(sbn: StatusBarNotification) {
        val n = sbn.notification ?: return
        // Group summaries and "commute" style promos never carry the live instruction.
        if ((n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        val e = n.extras ?: return
        val title = e.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val text = e.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        val bigText = e.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        val subText = e.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()
        val progress = e.getInt(Notification.EXTRA_PROGRESS, -1)
        val progressMax = e.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        val actionTitles = n.actions?.mapNotNull { it.title?.toString() } ?: emptyList()
        if (!NavParser.looksLikeNavigation(sbn.packageName, n.category, n.channelId, sbn.groupKey, actionTitles, title?.takeIf { it.isNotBlank() } ?: text)) return

        val parsed = NavParser.parse(title, text, bigText, subText, progress, progressMax)
        if (!parsed.active) return
        // Every accepted Maps navigation notification proves guidance is alive, including an
        // identical repeat. The timestamp lives beside NavInfo so its equality is unchanged.
        CompanionBus.noteGuidance(SystemClock.elapsedRealtime())
        val prior = CompanionBus.nav.value
        // Ignore an identical repeat so Compose does not recompose every second for nothing.
        val identical = prior.active && prior.instruction == parsed.instruction && prior.road == parsed.road &&
            prior.turnMeters == parsed.turnMeters && prior.remainingMeters == parsed.remainingMeters &&
            prior.etaEpochMs == parsed.etaEpochMs && prior.kind == parsed.kind
        if (!identical) CompanionBus.nav.value = parsed
        mapsNavKey = sbn.key
    }

    // ------------------------------------------------------------------ calls

    private fun handleCall(sbn: StatusBarNotification) {
        val n = sbn.notification ?: return
        if ((n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) {
            // A call group summary carries no caller.
            return
        }
        val title = NavParser.spaces(n.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString())
        val caller = callerOf(n, title)
        val lower = title.lowercase(Locale.ROOT)
        val ongoing = lower.contains("ongoing call") || lower.contains("call in progress") ||
            lower.contains("active call") || lower.startsWith("ongoing") ||
            lower.contains("return to call") || lower.contains("tap to return")
        callNotes[sbn.key] = CallNote(caller, ongoing, sbn.packageName == packageName)
        publishCalls()
    }

    private val CALL_PREFIX = Regex("(?i)^(call from|incoming call from|call with)\\s*")
    private val CALL_SUFFIX = Regex("(?i)\\s*[-–—]\\s*(incoming call|ongoing call|mobile|work|home)$")

    private fun callerOf(n: Notification, title: String): String {
        val e = n.extras
        val text = NavParser.spaces(e.getCharSequence(Notification.EXTRA_TEXT)?.toString())
        val big = NavParser.spaces(e.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString())
        val lower = title.lowercase(Locale.ROOT)
        var name = when {
            lower.contains(" with ") -> title.substringAfterLast(" with ")
            lower.startsWith("incoming call") || lower.startsWith("ongoing call") || lower == "call" || lower.isBlank() -> {
                val candidate = listOf(text, big).firstOrNull { it.isNotBlank() && !isGeneric(it) } ?: title
                candidate
            }
            else -> title
        }
        name = CALL_PREFIX.replace(name, "")
        name = CALL_SUFFIX.replace(name, "")
        return NavParser.spaces(name).take(40).ifBlank { "Unknown caller" }
    }

    private fun isGeneric(s: String): Boolean {
        val l = s.lowercase(Locale.ROOT)
        return l == "incoming call" || l == "ongoing call" || l == "call" || l == "mobile" ||
            l == "ringing" || l == "phone" || l == "unknown"
    }

    private fun publishCalls() {
        val entries = callNotes.values.toList()
        if (entries.isEmpty()) {
            CompanionBus.callNotice.value = CallNotice()
            return
        }
        val ringing = entries.any { !it.ongoing }
        val ongoing = entries.any { it.ongoing }
        val caller = (entries.firstOrNull { !it.ongoing && it.caller.isNotBlank() } ?: entries.firstOrNull { it.caller.isNotBlank() })?.caller ?: ""
        CompanionBus.callNotice.value = CallNotice(
            ringing = ringing,
            ongoing = ongoing,
            caller = caller,
            fromSelf = entries.any { it.fromSelf },
            at = System.currentTimeMillis()
        )
    }
}
