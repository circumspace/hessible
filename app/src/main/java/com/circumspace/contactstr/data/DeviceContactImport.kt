package com.circumspace.contactstr.data

import com.circumspace.contactstr.domain.Contact
import com.circumspace.contactstr.sync.ContactsContractHelper

/**
 * Turns contacts owned by other accounts on the phone (Samsung "Phone", SIM, Google, …) into
 * Hessible [Contact]s for a one-time copy. Android merges raw contacts of the same person across
 * accounts into one aggregate contact, so everything here is keyed by that aggregate id: one
 * person ticked in two accounts becomes one Hessible contact. Aggregates that already contain a
 * Hessible raw contact are skipped, which keeps a rerun from importing them again.
 */
object DeviceContactImport {
    data class AccountKey(val type: String?, val name: String?)

    data class RawEntry(val contactId: Long, val account: AccountKey)

    enum class Field { NAME, PHONE, EMAIL, ADDRESS, WEBSITE, NOTE, BIRTHDAY }

    data class Row(
        val contactId: Long,
        val account: AccountKey,
        val field: Field,
        val value: String,
        val primary: Boolean = false,
    )

    data class Snapshot(
        val rawContacts: List<RawEntry>,
        val rows: List<Row>,
        val displayNames: Map<Long, String>,
    )

    data class DeviceAccount(val key: AccountKey, val label: String, val contactCount: Int)

    private val MESSENGER_TYPES = setOf(
        "com.whatsapp",
        "com.whatsapp.w4b",
        "org.telegram.messenger",
        "org.thoughtcrime.securesms",
        "com.viber.voip",
        "ch.threema.app",
    )

    private const val SAMSUNG_LOCAL_TYPE = "vnd.sec.contact.phone"

    private val LOCAL_TYPES = setOf(
        "com.android.localphone",
        "com.local.contacts",
        "Local Phone Account",
    )

    private const val GOOGLE_TYPE = "com.google"

    fun accounts(snapshot: Snapshot): List<DeviceAccount> {
        val linked = linkedContactIds(snapshot)
        return snapshot.rawContacts
            .filter { isImportable(it.account) && it.contactId !in linked }
            .groupBy({ it.account }, { it.contactId })
            .map { (key, ids) -> DeviceAccount(key, label(key), ids.distinct().size) }
            .let(::disambiguate)
            .sortedBy { it.label.lowercase() }
    }

    private fun disambiguate(accounts: List<DeviceAccount>): List<DeviceAccount> {
        val repeated = accounts.groupingBy { it.label }.eachCount().filterValues { it > 1 }.keys
        return accounts.map { account ->
            if (account.label !in repeated) return@map account
            val detail = account.key.name ?: account.key.type ?: return@map account
            account.copy(label = "${account.label} · $detail")
        }
    }

    fun assemble(snapshot: Snapshot, selected: Set<AccountKey>): List<Contact> {
        val linked = linkedContactIds(snapshot)
        val chosen = snapshot.rawContacts
            .filter { it.account in selected && isImportable(it.account) && it.contactId !in linked }
            .map { it.contactId }
            .distinct()
        val rowsByContact = snapshot.rows
            .filter { it.account in selected && it.value.isNotBlank() }
            .groupBy { it.contactId }
        return chosen.mapNotNull { id ->
            toContact(rowsByContact[id].orEmpty(), snapshot.displayNames[id])
        }
    }

    fun label(key: AccountKey): String = when {
        key.type == SAMSUNG_LOCAL_TYPE -> "Samsung phone"
        key.type == null || key.type in LOCAL_TYPES -> "Phone"
        key.type.startsWith("vnd.sec.contact.sim") || key.type == "com.android.sim" -> "SIM"
        key.type == GOOGLE_TYPE -> listOfNotNull("Google", key.name).joinToString(" · ")
        else -> key.name ?: key.type
    }

    fun normalizeBirthday(raw: String): String? {
        val date = raw.trim().substringBefore('T').substringBefore(' ')
        val dashed = if (date.length == 8 && date.all { it.isDigit() }) {
            "${date.substring(0, 4)}-${date.substring(4, 6)}-${date.substring(6, 8)}"
        } else {
            date
        }
        val parts = BirthdayDate.parse(dashed) ?: return null
        return BirthdayDate.format(parts.year, parts.month, parts.day)
    }

    private fun isImportable(key: AccountKey): Boolean =
        key.type != ContactsContractHelper.ACCOUNT_TYPE && key.type !in MESSENGER_TYPES

    private fun linkedContactIds(snapshot: Snapshot): Set<Long> =
        snapshot.rawContacts
            .filter { it.account.type == ContactsContractHelper.ACCOUNT_TYPE }
            .mapTo(HashSet()) { it.contactId }

    private fun toContact(rows: List<Row>, displayName: String?): Contact? {
        fun pick(field: Field): String =
            rows.filter { it.field == field }
                .sortedByDescending { it.primary }
                .firstOrNull()?.value?.trim().orEmpty()

        val name = pick(Field.NAME).ifBlank { displayName?.trim().orEmpty() }
        if (name.isBlank()) return null
        return Contact(
            displayName = name,
            phone = pick(Field.PHONE),
            email = pick(Field.EMAIL),
            address = pick(Field.ADDRESS),
            website = pick(Field.WEBSITE),
            note = pick(Field.NOTE),
            birthday = rows.filter { it.field == Field.BIRTHDAY }
                .firstNotNullOfOrNull { normalizeBirthday(it.value) },
        )
    }
}
