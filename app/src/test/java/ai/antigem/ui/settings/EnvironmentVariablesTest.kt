package ai.antigem.ui.settings

import ai.antigem.data.local.LaunchEnvironment
import ai.antigem.data.local.LaunchEnvironment.Entry
import ai.antigem.data.local.LaunchEnvironment.GLOBAL
import org.junit.Assert.*
import org.junit.Test

class EnvironmentVariablesTest {
    @Test fun privateRecordsNeverEnterMcpText() {
        // Deliberately invalid ciphertext. The picker must not even try to decrypt this.
        val record = Entry("CLAUDE", "TOKEN", true, "unreadable")
        assertNull(record.publicValue)
        assertNull(appendMcpVariable("", record))
    }

    @Test fun mcpCopyPreservesTheDraftAndEqualsSigns() {
        val record = Entry(GLOBAL, "FLAG", false, "a=b=c")
        assertEquals("FLAG=a=b=c", appendMcpVariable("", record))
        assertEquals("A=1\nFLAG=a=b=c", appendMcpVariable("A=1\n", record))
        assertEquals("A=1\nFLAG=a=b=c", appendMcpVariable("A=1", record))
        assertNull(appendMcpVariable(" FLAG =previous", record))
        assertNull(appendMcpVariable("", Entry(GLOBAL, "FLAG", false, "a\nOTHER=b")))
        assertNull(appendMcpVariable("", Entry(GLOBAL, "FLAG", false, " a ")))
    }

    @Test fun scopesSelectBeforeReadingSecrets() {
        val fallback = Entry(GLOBAL, "MODE", false, "global")
        val local = Entry("CODEX", "MODE", true, "unreadable")
        val other = Entry("CLAUDE", "OTHER", false, "other")
        for (rows in listOf(listOf(local, fallback, other), listOf(other, fallback, local))) {
            assertEquals(mapOf("MODE" to fallback), LaunchEnvironment.select(rows, GLOBAL))
            assertEquals(mapOf("MODE" to local), LaunchEnvironment.select(rows, "CODEX"))
            assertEquals(mapOf("MODE" to fallback, "OTHER" to other), LaunchEnvironment.select(rows, "CLAUDE"))
        }
    }

    @Test fun systemNamesAndInvalidLinesAreRejected() {
        for (name in listOf("PATH", "LD_PRELOAD", "ANTIGEM_SERVER_RUN", "1KEY", "BAD-NAME", "A=B", "")) {
            assertFalse(LaunchEnvironment.validName(name))
        }
        assertTrue(LaunchEnvironment.validName("_OK2"))
        assertFalse(LaunchEnvironment.validValue("text\u0000more"))
        assertFalse(LaunchEnvironment.validValue("a\rb"))
    }
}
