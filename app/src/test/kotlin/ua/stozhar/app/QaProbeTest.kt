package ua.stozhar.app

import org.junit.Assert.*
import org.junit.Test

class QaProbeTest {
    @Test
    fun intentionalFailure(){
        assertEquals(5, 2 + 2)  
    }
}