package dev.marzahn.tabs.walk

import android.content.Intent
import android.os.Build
import android.widget.EditText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.ZoneOffset

private const val TABS = "dev.marzahn.tabs"
private const val STEP_TIMEOUT_MILLIS = 15_000L
private const val HOURS_PER_DAY = 24
private const val FURTHEST_HOURS_BEHIND_UTC = 12

@RunWith(AndroidJUnit4::class)
class FirstDoseWalk {
  private val instrumentation = InstrumentationRegistry.getInstrumentation()
  private val device = UiDevice.getInstance(instrumentation)

  @Test
  fun aNewUserAddsAMedicationAndTakesItsDose() {
    startTheDayBeforeThePickersEightOClock()
    openTabs()
    finishFirstRun()
    addTestamineOnASchedule()
    takeTheDose()
  }

  private fun startTheDayBeforeThePickersEightOClock() {
    val zone = zoneWhereItIsJustPastMidnight()
    device.executeShellCommand("cmd alarm set-timezone $zone")
    val deviceZone = device.executeShellCommand("getprop persist.sys.timezone").trim()
    check(deviceZone == zone) { "Couldn't set the device's time zone to $zone: it is still \"$deviceZone\"" }
  }

  private fun zoneWhereItIsJustPastMidnight(): String {
    val utcHour = Instant.now().atOffset(ZoneOffset.UTC).hour
    return if (utcHour <= FURTHEST_HOURS_BEHIND_UTC) "Etc/GMT+$utcHour" else "Etc/GMT-${HOURS_PER_DAY - utcHour}"
  }

  private fun openTabs() {
    val context = instrumentation.context
    val launch = checkNotNull(context.packageManager.getLaunchIntentForPackage(TABS)) { "Tabs isn't installed" }
    context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
  }

  private fun finishFirstRun() {
    find(By.text("Get started")).click()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) allowNotifications()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) allowAlarmsAndReminders()
    find(By.text("Nothing scheduled yet"))
  }

  private fun allowNotifications() {
    find(By.clickable(true).hasDescendant(By.text("Allow notifications"))).click()
    find(By.res("com.android.permissioncontroller", "permission_allow_button")).click()
  }

  private fun allowAlarmsAndReminders() {
    find(By.text("Open settings")).click()
    find(By.text("Allow setting alarms and reminders")).click()
    find(By.checked(true))
    device.pressBack()
  }

  private fun addTestamineOnASchedule() {
    find(By.desc("Add medication")).click()
    find(By.clazz(EditText::class.java)).text = "Testamine"
    find(By.text("Use “Testamine” as typed")).click()

    find(By.text("Form")).click()
    find(By.text("Tablet")).click()
    scrollFormToField("Time").click()
    find(By.text("OK")).click()
    scrollFormToField("Amount").text = "1"
    find(By.text("Save")).click()
  }

  private fun takeTheDose() {
    find(By.desc("Testamine, 1 tablet, coming")).click()
    find(By.text("Take")).click()
    find(By.descStartsWith("Testamine, 1 tablet, taken at"))
  }

  private fun find(selector: BySelector): UiObject2 =
    checkNotNull(device.wait(Until.findObject(selector), STEP_TIMEOUT_MILLIS)) { "Never showed: $selector" }

  private fun scrollFormToField(label: String): UiObject2 {
    val field = By.clazz(EditText::class.java).hasDescendant(By.text(label))
    return checkNotNull(find(By.pkg(TABS).scrollable(true)).scrollUntil(Direction.DOWN, Until.findObject(field))) {
      "Not on the form: $field"
    }
  }
}
