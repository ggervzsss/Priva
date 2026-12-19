package app.priva.vault

import org.junit.Assert.*
import org.junit.Test

class VaultTextTest {
    @Test fun restoreHintMatchesExportIncludingChainsWithAppLinks() {
        val basic = Record(serviceId = "google", serviceName = "Google", title = "Google",
            identifier = "sample@example.test", password = "synthetic")
        val pinned = basic.copy(appPin = "app.priva.testlogin/$CHROME_SHA")
        val github = Record(serviceId = "github", serviceName = "GitHub", title = "GitHub",
            signIn = SignIn.Provider, providerId = basic.id)
        val render = Record(serviceId = "render", serviceName = "Render", title = "Render",
            signIn = SignIn.Provider, providerId = github.id)
        fun check(schema: Long, version: String?, vararg records: Record) {
            val vault = Vault(records.toList())
            val data = Payload.bytes(vault,utc())
            assertEquals(schema,Json.parse(data,payload = true)["schemaVersion"])
            if (version == null) assertNull(restoreRequirement(vault))
            else assertTrue(restoreRequirement(vault)!!.contains("Priva $version or later"))
        }
        check(1,null,basic)
        check(2,"1.1.0",github,basic)
        check(3,"1.3.0",github,pinned)
        check(4,"1.6.0",render,github,basic)
        check(4,"1.6.0",pinned,github,render)
    }

    @Test fun missingBackupHistoryIsDistinctFromNewChanges() {
        assertEquals("No backup recorded",backupStatus(Vault()))
        val verified = Vault(backedUp = 0,lastExport = utc())
        assertEquals("No changes since last backup",backupStatus(verified))
        assertEquals("Changes since last backup",backupStatus(verified.copy(revision = 1)))
    }

    @Test fun mergeSummaryDistinguishesChoicesFromResults() {
        val choices = listOf(Choice.Add,Choice.Both,Choice.Replace,Choice.Skip)
        assertEquals("Add 2, replace 1, skip 1",importSummary(choices))
        assertEquals("Import complete. Added 2, replaced 1, skipped 1.",importSummary(choices,completed = true))
        assertEquals("1 item",itemCount(1))
        assertEquals("0 items",itemCount(0))
    }

    @Test fun retryCountdownRoundsUpWithoutAnExtraSecond() {
        assertEquals("Try again in 1 second.",retryMessage(1))
        assertEquals("Try again in 1 second.",retryMessage(1000))
        assertEquals("Try again in 2 seconds.",retryMessage(1001))
        assertEquals("Try again in 30 seconds.",retryMessage(30000))
    }

    @Test fun secretFeedbackExplainsTheProblemWithoutEchoingInput() {
        assertEquals("Enter a password.",secretIssue("",true))
        assertEquals("Enter a value.",secretIssue("",false))
        assertNull(secretIssue(" ",true))
        assertNull(secretIssue("é".repeat(8192),false))
        assertTrue(secretIssue("é".repeat(8193),false)!!.contains("16 KB"))
        assertEquals("Check for invalid characters.",secretIssue("\uD800",true))
        assertFalse(secretIssue("private".repeat(3000),true)!!.contains("private"))
    }

    @Test fun emptyStatesMatchTheActiveFilterAndQuery() {
        assertTrue(emptyVaultMessage(true,VaultFilter.All,"").contains("first account"))
        assertTrue(emptyVaultMessage(false,VaultFilter.Favorites,"").contains("star"))
        assertEquals("No matching items",emptyVaultMessage(false,VaultFilter.Favorites,"search"))
        assertEquals("No developer secrets yet",emptyVaultMessage(false,VaultFilter.Secrets,""))
        assertEquals("No accounts yet",emptyVaultMessage(false,VaultFilter.Accounts,""))
    }
}
