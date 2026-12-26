package com.example.cashbookbd.data.repository

import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Test

class SavedVoucherIdTest {
    private fun idOf(json: String) = JsonParser.parseString(json).asJsonObject.savedVoucherId()

    @Test
    fun readsTheVoucherIdOfASaveReply() {
        assertEquals(812L, idOf("""{"id":812,"vr_no":"3-261200001"}"""))
        // Hotel replies name the voucher apart from any other id.
        assertEquals(77L, idOf("""{"id":5,"main_trx_id":77}"""))
        // An update answers with a hashed id, or none: go by the number.
        assertEquals(0L, idOf("""{"mtmId":"x9Kq","vr_no":"3-261200001"}"""))
        assertEquals(0L, null.savedVoucherId())
    }
}
