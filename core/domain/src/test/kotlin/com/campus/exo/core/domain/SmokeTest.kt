package com.campus.exo.core.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class SmokeTest {
    @Test
    fun module_compiles_and_runs_jvm_tests() {
        assertEquals("INR", DomainModuleInfo.APP_CURRENCY)
    }
}
