package com.example.actions

import com.example.ai.AriaActionType
import com.example.ai.CommandPlan
import com.example.ai.PlannedStep
import java.net.URI

data class PolicyEvaluation(
    val safePlan: CommandPlan,
    val blockedReasons: List<String>
)

/**
 * OWASP LLM03 (Excessive Agency) & SRS FR-9.1 / FR-5.1 / FR-5.4:
 * Deterministic security gate enforced in Kotlin code rather than relying on the LLM prompt alone.
 */
object PolicyGate {
    private val sensitiveActions = setOf(
        AriaActionType.SEND_EMAIL,
        AriaActionType.DELETE_CALENDAR_EVENT,
        AriaActionType.DELETE_TASK,
        AriaActionType.DELETE_REMINDER
    )

    val allowedApps: Map<String, String> = mapOf(
        "chrome" to "com.android.chrome",
        "browser" to "com.android.chrome",
        "calendar" to "com.google.android.calendar",
        "gmail" to "com.google.android.gm",
        "email" to "com.google.android.gm",
        "google docs" to "com.google.android.apps.docs.editors.docs",
        "docs" to "com.google.android.apps.docs.editors.docs",
        "google sheets" to "com.google.android.apps.docs.editors.sheets",
        "sheets" to "com.google.android.apps.docs.editors.sheets",
        "google drive" to "com.google.android.apps.docs",
        "drive" to "com.google.android.apps.docs",
        "youtube music" to "com.google.android.apps.youtube.music",
        "yt music" to "com.google.android.apps.youtube.music",
        "youtube" to "com.google.android.youtube",
        "maps" to "com.google.android.apps.maps",
        "clock" to "com.google.android.deskclock",
        "calculator" to "com.google.android.calculator",
        "contacts" to "com.google.android.contacts",
        "settings" to "com.android.settings"
    )

    fun evaluate(plan: CommandPlan): PolicyEvaluation {
        val blocked = mutableListOf<String>()
        val safeSteps = mutableListOf<PlannedStep>()

        for (step in plan.steps) {
            // 1. Force explicit confirmation on all sensitive/destructive actions
            val enforcedStep = if (step.actionType in sensitiveActions) {
                step.copy(requiresConfirmation = true)
            } else {
                step
            }

            // 2. Enforce app allowlist (FR-5.1, FR-5.4)
            if (enforcedStep.actionType == AriaActionType.OPEN_APP) {
                val requested = enforcedStep.targetNameOrUrl.orEmpty().trim()
                val matched = allowedApps.keys.any { requested.contains(it, ignoreCase = true) }
                if (!matched) {
                    blocked += "\"$requested\" is not on ARIA's supported app list. I can open Chrome, Calendar, Gmail, Docs, Sheets, Drive, YouTube, YouTube Music, Maps, Clock, Calculator, Contacts, or Settings."
                    continue
                }
            }

            // 3. Validate website URLs to https/http only (OWASP MASVS-PLATFORM)
            if (enforcedStep.actionType == AriaActionType.OPEN_WEBSITE) {
                val sanitized = sanitizeHttpUrl(enforcedStep.targetNameOrUrl)
                if (sanitized == null) {
                    blocked += "Blocked unsafe or invalid website URL: ${enforcedStep.targetNameOrUrl.orEmpty()}"
                    continue
                }
                safeSteps += enforcedStep.copy(targetNameOrUrl = sanitized)
                continue
            }

            safeSteps += enforcedStep
        }

        val updatedReply = if (blocked.isNotEmpty() && safeSteps.isEmpty()) {
            blocked.joinToString(" ")
        } else {
            plan.assistantReply
        }

        return PolicyEvaluation(
            safePlan = plan.copy(assistantReply = updatedReply, steps = safeSteps),
            blockedReasons = blocked
        )
    }

    fun sanitizeHttpUrl(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val lower = trimmed.lowercase()
        if (lower.startsWith("javascript:") ||
            lower.startsWith("file:") ||
            lower.startsWith("content:") ||
            lower.startsWith("intent:")
        ) {
            return null
        }
        val withScheme = if (lower.startsWith("http://") || lower.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
        return try {
            val uri = URI(withScheme)
            val scheme = uri.scheme?.lowercase()
            if ((scheme == "https" || scheme == "http") && !uri.host.isNullOrBlank()) {
                withScheme
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun sanitizeCanvasBaseUrl(raw: String?): String? {
        val candidate = sanitizeHttpUrl(raw)?.trimEnd('/') ?: return null
        return try {
            val uri = URI(candidate)
            val scheme = uri.scheme?.lowercase()
            val host = uri.host?.lowercase().orEmpty()
            val isLoopback = host == "localhost" || host == "127.0.0.1" || host == "10.0.2.2"
            if (scheme == "https" || (scheme == "http" && isLoopback)) {
                "${uri.scheme}://${uri.authority}"
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }
}
