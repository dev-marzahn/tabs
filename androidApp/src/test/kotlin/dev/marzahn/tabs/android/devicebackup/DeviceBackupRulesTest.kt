package dev.marzahn.tabs.android.devicebackup

import dev.marzahn.tabs.android.lock.APP_LOCK_PREFERENCES
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertContains

class DeviceBackupRulesTest {
  @Test
  fun everyBackupListBringsTheAppLocksPreferencesAlong() {
    listOf(
      preferencesListed("device_backup.xml", under = "cloud-backup"),
      preferencesListed("device_backup.xml", under = "device-transfer"),
      preferencesListed("device_backup_before_android_12.xml", under = "full-backup-content"),
    ).forEach { listed -> assertContains(listed, "$APP_LOCK_PREFERENCES.xml") }
  }

  private fun preferencesListed(rules: String, under: String): List<String> {
    val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/xml", rules))
    val list = document.getElementsByTagName(under).item(0) as Element
    val includes = list.getElementsByTagName("include")
    return List(includes.length) { includes.item(it) as Element }
      .filter { it.getAttribute("domain") == "sharedpref" }
      .map { it.getAttribute("path") }
  }
}
