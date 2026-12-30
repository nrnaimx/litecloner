package com.litecloner.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IdGeneratorTest {
    @Test
    fun generateAndroidIdHex_returns16LowercaseHexChars() {
        val id = IdGenerator.generateAndroidIdHex()
        assertEquals(16, id.length)
        assertTrue(id.matches(Regex("^[0-9a-f]{16}$")))
    }

    @Test
    fun generateAndroidIdHex_producesDistinctValues() {
        val first = IdGenerator.generateAndroidIdHex()
        val second = IdGenerator.generateAndroidIdHex()
        assertNotEquals(first, second)
    }

    @Test
    fun buildPackageSuffix_formatsSequentially() {
        assertEquals("clone1", IdGenerator.buildPackageSuffix(1))
        assertEquals("clone3", IdGenerator.buildPackageSuffix(3))
    }

    @Test
    fun buildDefaultLabel_numbersFromTwo() {
        assertEquals("Notes #2", IdGenerator.buildDefaultLabel("Notes", 1))
        assertEquals("Notes #4", IdGenerator.buildDefaultLabel("Notes", 3))
    }
}
