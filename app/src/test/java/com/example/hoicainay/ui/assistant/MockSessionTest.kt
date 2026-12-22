package com.example.hoicainay.ui.assistant

import com.example.hoicainay.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MockSessionTest {
    @Test
    fun migratesTheDisplayStepsFromStage4() {
        assertEquals(R.string.display_first, restoreMockSession("DISPLAY", followUp = false)?.step?.instruction)
        assertEquals(R.string.display_follow_up, restoreMockSession("DISPLAY", followUp = true)?.step?.instruction)
    }

    @Test
    fun ignoresAnUnrecognizedLegacyTopic() {
        assertNull(restoreMockSession("OBSOLETE", followUp = false))
    }
}
