package ua.stozhar.app

import org.junit.Assert.fail
import org.junit.Test

/** Temporary probe proving that a failing unit test blocks the CI pull request check. */
class FailureProbeTest {
    @Test
    fun failsIntentionally() {
        fail("intentional test failure probe")
    }
}
