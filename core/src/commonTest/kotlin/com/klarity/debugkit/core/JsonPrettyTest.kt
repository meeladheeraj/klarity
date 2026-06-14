package com.klarity.debugkit.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class JsonPrettyTest {

    @Test
    fun indentsValidJsonObject() {
        val pretty = prettyPrintJson("""{"a":1,"b":{"c":2}}""")!!
        assertTrue(pretty.contains("\n"), pretty)         // got expanded onto multiple lines
        assertTrue(pretty.contains("  \"a\": 1"), pretty) // 2-space indent + key spacing
    }

    @Test
    fun leavesNonJsonUnchanged() {
        val raw = "name=ada&age=36"
        assertEquals(raw, prettyPrintJson(raw))
    }

    @Test
    fun passesNullAndBlankThrough() {
        assertNull(prettyPrintJson(null))
        assertEquals("   ", prettyPrintJson("   "))
    }
}
