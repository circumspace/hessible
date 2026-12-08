package com.circumspace.contactstr.data

import com.circumspace.contactstr.data.DeviceContactImport.AccountKey
import com.circumspace.contactstr.data.DeviceContactImport.Field
import com.circumspace.contactstr.data.DeviceContactImport.RawEntry
import com.circumspace.contactstr.data.DeviceContactImport.Row
import com.circumspace.contactstr.data.DeviceContactImport.Snapshot
import com.circumspace.contactstr.sync.ContactsContractHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeviceContactImportTest {
    private val samsung = AccountKey("vnd.sec.contact.phone", "vnd.sec.contact.phone")
    private val google = AccountKey("com.google", "anna@gmail.com")
    private val hessible = AccountKey(ContactsContractHelper.ACCOUNT_TYPE, "npub1abc")
    private val whatsapp = AccountKey("com.whatsapp", "WhatsApp")

    @Test
    fun accounts_excludeHessibleAndMessengers_andCountUnlinkedContacts() {
        val snapshot = Snapshot(
            rawContacts = listOf(
                RawEntry(101, 1, samsung),
                RawEntry(102, 2, samsung),
                RawEntry(103, 2, hessible),
                RawEntry(104, 3, google),
                RawEntry(105, 1, whatsapp),
            ),
            rows = emptyList(),
            displayNames = emptyMap(),
        )

        val accounts = DeviceContactImport.accounts(snapshot)

        assertEquals(listOf("Google · anna@gmail.com", "Samsung phone"), accounts.map { it.label })
        assertEquals(listOf(1, 1), accounts.map { it.contactCount })
    }

    @Test
    fun accounts_withTheSameLabel_areToldApartByAccountName() {
        val snapshot = Snapshot(
            rawContacts = listOf(
                RawEntry(106, 1, AccountKey(null, null)),
                RawEntry(107, 2, samsung),
                RawEntry(108, 3, AccountKey("vnd.sec.contact.sim", "SIM1")),
                RawEntry(109, 4, AccountKey("vnd.sec.contact.sim2", "SIM2")),
            ),
            rows = emptyList(),
            displayNames = emptyMap(),
        )

        val labels = DeviceContactImport.accounts(snapshot).map { it.label }

        assertEquals(listOf("Phone", "Samsung phone", "SIM · SIM1", "SIM · SIM2"), labels)
    }

    @Test
    fun assemble_mergesAccountsOfOnePerson_preferringPrimaryValues() {
        val snapshot = Snapshot(
            rawContacts = listOf(RawEntry(110, 1, samsung), RawEntry(111, 1, google)),
            rows = listOf(
                Row(1, samsung, Field.NAME, "Anna Schmidt"),
                Row(1, samsung, Field.PHONE, "+49 30 111"),
                Row(1, google, Field.PHONE, "+49 30 222", primary = true),
                Row(1, google, Field.EMAIL, "anna@example.com"),
                Row(1, google, Field.BIRTHDAY, "1990-05-04"),
            ),
            displayNames = mapOf(1L to "Anna Schmidt"),
        )

        val contact = DeviceContactImport.assemble(snapshot, setOf(samsung, google)).single()

        assertEquals("Anna Schmidt", contact.displayName)
        assertEquals("+49 30 222", contact.phone)
        assertEquals("anna@example.com", contact.email)
        assertEquals("1990-05-04", contact.birthday)
    }

    @Test
    fun assemble_usesOnlySelectedAccounts_andSkipsLinkedContacts() {
        val snapshot = Snapshot(
            rawContacts = listOf(RawEntry(112, 1, samsung), RawEntry(113, 1, google), RawEntry(114, 2, samsung), RawEntry(115, 2, hessible)),
            rows = listOf(
                Row(1, samsung, Field.NAME, "Anna"),
                Row(1, google, Field.EMAIL, "anna@example.com"),
                Row(2, samsung, Field.NAME, "Already Imported"),
            ),
            displayNames = emptyMap(),
        )

        val contacts = DeviceContactImport.assemble(snapshot, setOf(samsung))

        assertEquals(listOf("Anna"), contacts.map { it.displayName })
        assertEquals("", contacts.single().email)
    }

    @Test
    fun assemble_fallsBackToAndroidDisplayName_andDropsNamelessContacts() {
        val snapshot = Snapshot(
            rawContacts = listOf(RawEntry(116, 1, samsung), RawEntry(117, 2, samsung)),
            rows = listOf(Row(1, samsung, Field.PHONE, "+49 30 333")),
            displayNames = mapOf(1L to "+49 30 333"),
        )

        val contacts = DeviceContactImport.assemble(snapshot, setOf(samsung))

        assertEquals(listOf("+49 30 333"), contacts.map { it.displayName })
    }

    @Test
    fun normalizeBirthday_acceptsCommonProviderFormats() {
        assertEquals("1990-05-04", DeviceContactImport.normalizeBirthday("1990-05-04"))
        assertEquals("--05-04", DeviceContactImport.normalizeBirthday("--05-04"))
        assertEquals("1990-05-04", DeviceContactImport.normalizeBirthday("19900504"))
        assertEquals("1990-05-04", DeviceContactImport.normalizeBirthday("1990-05-04T00:00:00.000Z"))
        assertNull(DeviceContactImport.normalizeBirthday("May 4"))
    }

    @Test
    fun label_namesLocalSimAndUnknownAccounts() {
        assertEquals("Phone", DeviceContactImport.label(AccountKey(null, null)))
        assertEquals("SIM", DeviceContactImport.label(AccountKey("vnd.sec.contact.sim2", "SIM2")))
        assertEquals("Work", DeviceContactImport.label(AccountKey("com.example.exchange", "Work")))
    }

    @Test
    fun assemble_withOnlyRawIds_limitsToThosePeople_andRawIdsInListsSelectedAccounts() {
        val snapshot = Snapshot(
            rawContacts = listOf(RawEntry(1, 1, samsung), RawEntry(2, 2, samsung), RawEntry(3, 3, google)),
            rows = listOf(
                Row(1, samsung, Field.NAME, "Old Friend"),
                Row(2, samsung, Field.NAME, "New Friend"),
                Row(3, google, Field.NAME, "Google Friend"),
            ),
            displayNames = emptyMap(),
        )

        val fresh = DeviceContactImport.assemble(snapshot, setOf(samsung), onlyRawIds = setOf(2L))

        assertEquals(listOf("New Friend"), fresh.map { it.displayName })
        assertEquals(setOf(1L, 2L), DeviceContactImport.rawIdsIn(snapshot, setOf(samsung)))
    }

    @Test
    fun rawIdsIn_leavesOutPeopleWithoutANameYet() {
        val snapshot = Snapshot(
            rawContacts = listOf(RawEntry(1, 1, samsung), RawEntry(2, 2, samsung)),
            rows = listOf(Row(1, samsung, Field.NAME, "Saved Friend")),
            displayNames = emptyMap(),
        )

        assertEquals(setOf(1L), DeviceContactImport.rawIdsIn(snapshot, setOf(samsung)))
    }
}
