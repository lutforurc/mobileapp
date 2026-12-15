package com.example.cashbookbd.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Sample sentences from the web's docs/refusal-survey.md run through the ported
 * catalogue. The expected English reasons were produced by the web catalogue
 * itself, so a drift between the two files shows up here.
 */
class WhyFailedCatalogueTest {

    private val samples: List<Pair<String, String>> = listOf(
        "This voucher is approved and can no longer be edited." to "The voucher is approved, and an approved voucher is locked.",
        "That booking is already " to "The booking or bill is already in a state that does not allow this.",
        "Already exists " to "The same entry already exists, so a copy cannot be added.",
        "You are not allowed to edit permissions." to "Your role does not have permission for this action.",
        "This voucher has been restructured in the accounts module, so it can no longer be edited here." to "This voucher was reorganised in the Accounts module, so it can no longer be edited on this screen.",
        "This product has been returned to a supplier and cannot be deleted." to "This product has other records, so it cannot be deleted.",
        "This invoice already has a delivery or a cancelled quantity. Such a line cannot be removed or cut below what has gone out or been cancelled -- post a sales return instead." to "Goods on this invoice or order have already been delivered.",
        "This designation is already assigned to an employee. Delete blocked." to "Other records still use this item, so it cannot be deleted or removed.",
        "The file is already at this stage." to "This import file is already at the stage you asked for.",
        "That room is not on this property, is switched off, or is let by the sitting." to "The room, bed or building chosen is not available for this (it is not on this property, or it is switched off).",
        "Only an issue can be edited here." to "This action is not allowed for this kind of record or this status.",
        "It is already out. Take it back before handing it out again." to "This asset is already handed out to someone.",
        "Approved attendance cannot be deleted. Please cancel approval first." to "The attendance is approved, so it cannot be deleted.",
        "That cheque is not this company’s" to "The record chosen belongs to another company, branch or property, or no longer exists.",
        "One of the pay heads chosen is not this company\\" to "A pay head setting is not allowed.",
        "Pick a reason for this write-off." to "Something needed was left empty or not chosen.",
        "X is not a valid date." to "A value is not in the right form (a date, voucher number or phone number).",
        "Whose cheque is it? Name the account, or write the name down." to "The cheque cannot be changed in its current state.",
        "Those dates are the wrong way round" to "The end is before the start.",
        "This row could not be saved. Please try again." to "The server could not finish the request, and it did not say why.",
        "This database is missing the product code column. Run php artisan patch:add-unit-type on it first." to "The software on the server is older than this screen, so it cannot do this yet.",
        "That code has no letters or numbers in it" to "The name or code is empty of real characters, or its category is missing.",
        "Posting and closing are done from their own screens." to "The file is posted or closed, so it is locked.",
        "At most 20 ranges can be saved." to "Only 20 ranges can be saved.",
        "You are not authenticated." to "Your sign-in is not valid, or it has expired.",
    )

    @Test
    fun surveySentencesGetTheWebReason() {
        for ((message, reason) in samples) {
            assertEquals(message, reason, WhyFailedCatalogue.explain(message)?.en)
        }
    }

    @Test
    fun everyExplanationHasBothLanguages() {
        for ((message, _) in samples) {
            val ex = WhyFailedCatalogue.explain(message)
            assertNotNull(message, ex)
            assert(ex!!.bn.isNotBlank() && ex.fix.en.isNotBlank() && ex.fix.bn.isNotBlank())
        }
    }

    @Test
    fun anUnknownSentenceIsNotExplainedAndSpacingIsIgnored() {
        assertNull(WhyFailedCatalogue.explain("Zebra quantum flux capacitor"))
        assertNull(WhyFailedCatalogue.explain("   "))
        // Spacing is ignored: extra and leading/trailing blanks do not change the match.
        assertEquals(
            WhyFailedCatalogue.explain("You are not authenticated.")?.en,
            WhyFailedCatalogue.explain("  You   are  not authenticated.  ")?.en,
        )
        // The normaliser turns curly quotes and stray backslashes into plain ones.
        assertEquals("That work is not this company's", WhyFailedCatalogue.normaliseMessage("That work is not this company\u2019s"))
        assertEquals("Don't", WhyFailedCatalogue.normaliseMessage("Don\\'t"))
    }
}
