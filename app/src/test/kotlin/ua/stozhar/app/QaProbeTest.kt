package ua.stozhar.app

import org.junit.Assert.assertEquals
import org.junit.Test

// QA probe for APP-004: an intentional unit test failure must block the pull request.
class QaProbeTest {
    @Test
    fun intentionalFailure(){
        assertEquals(5, 2 + 2)
    }
}
