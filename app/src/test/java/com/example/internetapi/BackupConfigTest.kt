package com.example.internetapi

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

class BackupConfigTest {

    private val androidNs = "http://schemas.android.com/apk/res/android"

    private fun parse(path: String): Element =
        DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
            .newDocumentBuilder().parse(File(path)).documentElement

    private fun childElements(parent: Element): List<Element> =
        (0 until parent.childNodes.length).mapNotNull { parent.childNodes.item(it) as? Element }

    private fun childElements(parent: Element, name: String): List<Element> =
        childElements(parent).filter { it.tagName == name }

    @Test
    fun manifestReferencesBackupAndExtractionRules() {
        val app = parse("src/main/AndroidManifest.xml").getElementsByTagName("application").item(0) as Element
        assertEquals("@xml/backup_rules", app.getAttributeNS(androidNs, "fullBackupContent"))
        assertEquals("@xml/data_extraction_rules", app.getAttributeNS(androidNs, "dataExtractionRules"))
    }

    @Test
    fun backupRulesIncludeOnlyAccountPreferences() {
        val root = parse("src/main/res/xml/backup_rules.xml")
        assertEquals("full-backup-content", root.tagName)
        assertEquals(1, childElements(root).size)
        val includes = childElements(root, "include")
        assertEquals(1, includes.size)
        assertEquals("sharedpref", includes[0].getAttribute("domain"))
        assertEquals("accountSharedPreferences.xml", includes[0].getAttribute("path"))
    }

    @Test
    fun dataExtractionRulesIncludeOnlyAccountPreferencesForCloudAndTransfer() {
        val root = parse("src/main/res/xml/data_extraction_rules.xml")
        assertEquals("data-extraction-rules", root.tagName)
        for (section in listOf("cloud-backup", "device-transfer")) {
            val sections = childElements(root, section)
            assertEquals("$section must appear once", 1, sections.size)
            assertEquals("$section must contain one element", 1, childElements(sections[0]).size)
            val includes = childElements(sections[0], "include")
            assertEquals(1, includes.size)
            assertEquals("sharedpref", includes[0].getAttribute("domain"))
            assertEquals("accountSharedPreferences.xml", includes[0].getAttribute("path"))
        }
    }

    @Test
    fun ciWorkflowBuildsAndLintsOnPushAndPullRequestToMain() {
        val text = File("../.github/workflows/ci.yml").readText()
        assertTrue("push trigger missing", text.contains("push:"))
        assertTrue("pull_request trigger missing", text.contains("pull_request:"))
        val mainBranch = Regex("branches:\\s*\\[?\\s*['\"]?main['\"]?\\s*\\]?")
        assertEquals("both triggers must target main", 2, mainBranch.findAll(text).count())
        assertTrue("Java 17 missing", Regex("java-version:\\s*['\"]?17['\"]?").containsMatchIn(text))
        for (task in listOf(":app:compileDebugKotlin", ":app:testDebugUnitTest", ":app:compileDebugAndroidTestKotlin", ":app:lintDebug")) {
            assertTrue("$task missing from CI", text.contains(task))
        }
    }
}
