package com.example.cashbookbd

import com.example.cashbookbd.ui.login.askUntilAnswered
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The sign-in page's demo cards: a failed ask is repeated, an answer is final. */
class AskUntilAnsweredTest {
    @Test
    fun aFailedAskIsRepeatedAndAnAnswerIsFinal() = runBlocking {
        var asks = 0
        // Fails twice (a DNS blip right after logout), then the server answers.
        assertEquals(listOf("tiles"), askUntilAnswered(5, { 0L }) { if (++asks < 3) null else listOf("tiles") })
        assertEquals(3, asks)

        // An empty answer is an answer (production has no demos): asked once.
        asks = 0
        assertEquals(emptyList<String>(), askUntilAnswered(5, { 0L }) { asks++; emptyList<String>() })
        assertEquals(1, asks)

        // Never answered: gives up after the tries it was given.
        asks = 0
        assertNull(askUntilAnswered<List<String>>(4, { 0L }) { asks++; null })
        assertEquals(4, asks)
    }
}
