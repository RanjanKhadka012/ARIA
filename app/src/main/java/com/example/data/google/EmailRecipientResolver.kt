package com.example.data.google

import com.example.data.local.EmailContactEntity
import kotlin.math.abs

data class RecipientCandidate(
    val email: String,
    val displayName: String,
    val source: String,
    val sentCount: Int = 0,
    val lastEmailedMillis: Long = 0L,
    val organization: String = "",
    val score: Int = 0
) {
    val label: String
        get() = if (displayName.isNotBlank() && !displayName.equals(email, ignoreCase = true)) {
            "$displayName <$email>"
        } else {
            email
        }

    val badgeText: String
        get() = when {
            sentCount > 0 -> "Emailed ${sentCount}×"
            source == "DIRECTORY" -> "Org Directory"
            source == "CONTACT" -> "Google Contacts"
            source == "RECEIVED" -> "Received before"
            else -> "Saved contact"
        }
}

sealed interface RecipientResolution {
    data class Resolved(
        val candidate: RecipientCandidate,
        val reason: String
    ) : RecipientResolution

    data class NeedsClarification(
        val query: String,
        val question: String,
        val candidates: List<RecipientCandidate>
    ) : RecipientResolution

    data class NotFound(
        val query: String,
        val question: String
    ) : RecipientResolution
}

/**
 * Deterministic smart email recipient resolver with fuzzy name matching (e.g. "aliina" -> "Alina"):
 * - Direct email address -> Resolved immediately.
 * - Exactly 1 previously emailed contact matching the query -> Resolved automatically.
 * - Multiple previously emailed contacts matching the query -> Ask user to clarify.
 * - 0 previously emailed contacts, but matches in org directory/contacts/inbox -> Ask user to confirm.
 * - 0 matches anywhere -> Ask user to provide an email address.
 */
object EmailRecipientResolver {
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun isExactEmail(value: String): Boolean = EMAIL_REGEX.matches(value.trim())

    fun resolve(
        rawQuery: String,
        contacts: List<EmailContactEntity>
    ): RecipientResolution {
        val trimmed = rawQuery.trim()
        if (trimmed.isBlank()) {
            return RecipientResolution.NotFound(
                query = "",
                question = "Who would you like to email? Please enter a name or email address."
            )
        }
        if (isExactEmail(trimmed)) {
            val cleanEmail = trimmed.lowercase()
            val existing = contacts.firstOrNull { it.email.equals(cleanEmail, ignoreCase = true) }
            return RecipientResolution.Resolved(
                candidate = RecipientCandidate(
                    email = cleanEmail,
                    displayName = existing?.displayName ?: cleanEmail.substringBefore("@"),
                    source = existing?.source ?: "MANUAL",
                    sentCount = existing?.sentCount ?: 0,
                    lastEmailedMillis = existing?.lastEmailedMillis ?: 0L,
                    organization = existing?.organization.orEmpty(),
                    score = 100
                ),
                reason = if ((existing?.sentCount ?: 0) > 0) {
                    "Previously emailed ${existing!!.sentCount}×"
                } else {
                    "Direct email address"
                }
            )
        }

        val normalizedQuery = normalize(trimmed)
        val scored = contacts.mapNotNull { contact ->
            val score = matchScore(normalizedQuery, contact)
            if (score <= 0) null else RecipientCandidate(
                email = contact.email,
                displayName = contact.displayName.ifBlank { contact.email.substringBefore("@") },
                source = contact.source,
                sentCount = contact.sentCount,
                lastEmailedMillis = contact.lastEmailedMillis,
                organization = contact.organization,
                score = score
            )
        }.sortedWith(
            compareByDescending<RecipientCandidate> { it.sentCount > 0 }
                .thenByDescending { it.score }
                .thenByDescending { it.sentCount }
                .thenByDescending { it.lastEmailedMillis }
        )

        if (scored.isEmpty()) {
            return RecipientResolution.NotFound(
                query = trimmed,
                question = "I couldn't find an email address for \"$trimmed\" in your sent history, contacts, or organization directory. Enter their email address to continue."
            )
        }

        val emailedMatches = scored.filter { it.sentCount > 0 }
        if (emailedMatches.size == 1) {
            val best = emailedMatches.first()
            return RecipientResolution.Resolved(
                candidate = best,
                reason = "Matched ${best.displayName} (only match you've emailed · ${best.sentCount}×)"
            )
        }

        if (emailedMatches.size > 1) {
            // Multiple previously emailed contacts match (e.g., two different Jakes)
            val preview = emailedMatches.take(4).joinToString(", ") {
                "${it.displayName} (${it.email})"
            }
            return RecipientResolution.NeedsClarification(
                query = trimmed,
                question = "I found ${emailedMatches.size} people named \"$trimmed\" that you've emailed before: $preview. Which one should I email?",
                candidates = scored.take(6)
            )
        }

        // 0 previously emailed matches, but found in org directory / Google Contacts / inbox
        return if (scored.size == 1) {
            val only = scored.first()
            RecipientResolution.NeedsClarification(
                query = trimmed,
                question = "I haven't emailed \"${only.displayName}\" before, but I found ${only.email} (${only.badgeText}). Should I email them?",
                candidates = listOf(only)
            )
        } else {
            RecipientResolution.NeedsClarification(
                query = trimmed,
                question = "I haven't emailed \"$trimmed\" before and found ${scored.size} matching contacts. Which one would you like to email?",
                candidates = scored.take(6)
            )
        }
    }

    private fun matchScore(query: String, contact: EmailContactEntity): Int {
        if (query.isBlank()) return 0
        val nameNorm = normalize(contact.displayName)
        val emailLocal = normalize(contact.email.substringBefore("@"))
        val nameTokens = nameNorm.split(" ").filter { it.isNotBlank() }

        // Exact full-name, first/last name token, or email local-part match
        if (nameNorm == query || emailLocal == query) return 100
        if (nameTokens.any { it == query }) return 95

        // Strong prefix match (e.g. "ali" -> "Alina")
        if (query.length >= 2 && (nameTokens.any { it.startsWith(query) } || emailLocal.startsWith(query))) {
            return 85
        }

        // Substring match for longer queries
        if (query.length >= 3 && (nameNorm.contains(query) || contact.email.lowercase().contains(query))) {
            return 75
        }

        // Fuzzy typo tolerance (e.g. "aliina" -> "alina", "jkae" -> "jake")
        val maxDist = when {
            query.length <= 3 -> 1
            query.length <= 7 -> 2
            else -> 2
        }
        val candidates = (nameTokens + emailLocal).filter { it.isNotBlank() }
        var bestDist = Int.MAX_VALUE
        for (token in candidates) {
            if (abs(token.length - query.length) > maxDist) continue
            val d = levenshtein(query, token)
            if (d < bestDist) bestDist = d
        }
        return when (bestDist) {
            0 -> 95
            1 -> 80
            2 -> if (query.length >= 4) 68 else 0
            else -> 0
        }
    }

    private fun normalize(raw: String): String =
        raw.trim().lowercase().replace(Regex("[^a-z0-9 ]+"), " ").replace(Regex("\\s+"), " ").trim()

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in a.indices) {
            curr[0] = i + 1
            for (j in b.indices) {
                val cost = if (a[i] == b[j]) 0 else 1
                curr[j + 1] = minOf(
                    curr[j] + 1,
                    prev[j + 1] + 1,
                    prev[j] + cost
                )
            }
            System.arraycopy(curr, 0, prev, 0, prev.size)
        }
        return prev[b.length]
    }
}
