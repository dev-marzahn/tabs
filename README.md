# Tabs

Tabs reminds you to take your medication and keeps a log of what you took. It has no ads, no account and no network access. Your data can leave your phone when [Android backs it up or copies it to a new phone](#moving-to-a-new-phone), in the [backup files](#backup-files) you save and in what [a paired watch and other apps](#names-in-reminders) get from your notifications.

Tabs is for Android 8 and later.

Tabs is not a medical device and does not diagnose, treat, cure or prevent any medical condition. Ask your doctor or pharmacist about your medication.

## Getting started

Download a [signed APK](CONTRIBUTING.md#published-apks) and open it on your phone to install Tabs. You can also [build and run Tabs from source](CONTRIBUTING.md#running-the-app).

1. Open Tabs and tap **Get started** on the welcome screen.
   - If you see **Allow notifications**, tap it and grant permission.
   - If you see **Allow “Alarms & reminders”**, tap **Open settings**, allow alarms and reminders for Tabs, then return to Tabs.
2. On **Today**, tap **Add medication**. Enter the name and select a result or use the name as typed.
3. Check the form and unit. Choose **On a schedule**, set the time and amount, choose the days and tap **Save**.
4. On the reminder notification, tap **Take** to log a dose you took, **Snooze** to postpone the reminder, or **Skip** to record that you skipped it. For several doses due together, the options are **Take all**, **Snooze** and **Skip all**. **Snooze** brings the reminder back after 30 minutes if a dose is still due then. You can also snooze in Tabs: tap the reminder, or tap a due dose on **Today**. Both offer **Snooze** if notifications are on and at least one of the doses due at that time is still due 30 minutes later. The reminder repeats every 10 minutes, at night too, until you answer it, swipe it away or its doses are [missed](GLOSSARY.md#intakes).

### Checking a release

You can check that the APK of a release comes from this repository. On a computer, install the [GitHub CLI](https://cli.github.com) and log in with `gh auth login`. In the folder with the download, run this with your version in the file name:

```sh
gh attestation verify tabs-100.1.0.apk --repo dev-marzahn/tabs --signer-repo dev-marzahn/conventions
```

If the check passes, the command prints `Verification succeeded!`. Canaries and nightlies have no attestation, so the check fails for them.

## Stock

Stock is how much of a medication you have left. You count what you have once, and Tabs takes off each amount you take from then on. Doses you skip or miss don't change it. A refill is a quantity you add to stock, such as a pack you picked up.

- **To set stock:** On **Today**, tap the pill icon (**Medications**), then the medication, then **Set stock**. Enter how much you have, opened packs included, and tap **Save**. You can enter 0.
- **To add a refill:** Tap the medication's stock in the same place, then **Add a refill**. Choose a pack size, or **Another quantity** to type one. If Tabs has no pack sizes for the medication, you type the quantity. Tabs shows your stock before and after the refill. Tap **Save**.
- **To remove a wrong refill:** Tap the medication's stock, then the bin icon next to the refill, then **Remove**. Your stock is then what it would be without that refill, and your history stays.
- **To change when Tabs warns:** Tap the medication's stock, then **Low stock warning**. For a medication with a schedule, enter the days to warn under, from 1 to 90. For any medication, you can enter a count to warn under, such as 10 tablets. Tap **Save**. To remove the count, empty its field.

If you take more than your stock had, Tabs shows how much more, and it comes off your next refill. If the count was wrong, tap **Enter a new count**. The new count replaces the old one and the refills added to it.

**Today** shows a warning while a medication is running low, with a button to add a refill. If more than four are running low, tap **Show all** to see the rest. A medication is running low when any of these is true:

- Its stock lasts fewer than 7 days, or the number you set. Tabs counts the days from the medication's schedule, with today as the first day.
- Its stock is under the count you set.
- None is left.

A medication you take as needed has no schedule to count days from, so Tabs warns only under a count you set or when none is left. Tabs doesn't warn for an archived medication, or for one whose schedule has no doses left.

### Low stock notification

Tabs checks your stock every day at 10:00 and notifies you if a medication is running low that wasn't at the last check. The notification can come a little later than 10:00. If your phone is off at 10:00 and you start it later that day, Tabs checks once you have unlocked it. If you start it before 10:00 on another day, the check comes at 10:00.

The notification has no sound or vibration. It says how many medications are running low and never names them, even with [names in reminders](#names-in-reminders) on. Tap it to see them on **Today**.

You are notified once for each medication, not every day. If you swipe the notification away, it comes back only when a check finds another medication running low. The number goes down as soon as one of the medications isn't running low anymore, for example after a refill, and the notification goes away when none is left. If a medication runs low again after a check found it stocked up, you are notified again. After you restore a [backup file](#backup-files), the next check notifies you of every medication that is running low.

## Reminders while Tabs can't run

If you tap **Force stop** for Tabs in your phone's settings, you get no reminders and no [low stock notification](#low-stock-notification) until you open Tabs. On some phones, the battery manager can stop Tabs in the same way.

If a dose's time passes while Tabs is stopped, your phone is off or an update of Tabs is being installed, you get its reminder as soon as Tabs runs again:

- **Tabs was stopped:** when you open it.
- **Your phone was off:** when it has started, even [before you unlock it](#reminders-before-you-unlock-a-restarted-phone).
- **Tabs was updating:** when the update is installed.

You get this reminder only if you haven't answered the dose and it isn't [missed](GLOSSARY.md#intakes) yet. If you take a medication several times a day, yesterday evening's dose can still be due after midnight. The reminder repeats like any other. A reminder you swiped away stays away unless you [snooze it in Tabs](#getting-started) or restore a [backup file](#backup-files).

## Reminders before you unlock a restarted phone

If your phone has a PIN, pattern or password, Android usually keeps what you entered in Tabs closed after a restart, until you unlock the phone for the first time. Until then:

- Reminders come on time and repeat as usual.
- A reminder gives the number of medications due and the time. It has no names, even if you turned [names in reminders](#names-in-reminders) on.
- A reminder has no **Take**, **Snooze** or **Skip**. If you tap it, the phone asks for your PIN, pattern or password, and then Tabs opens the doses.

When you unlock the phone, the reminders that are showing get their buttons, and their names if you turned names on. This makes no sound.

Some phones open what you entered in Tabs before you unlock them. Reminders then have their buttons, and names if you turned them on, from the start. Some older phones ask for the PIN, pattern or password before Android itself starts. On those, no reminder can come until you enter it.

### What can be read without your PIN

For these reminders, Tabs keeps a list in storage that Android opens without your PIN, pattern or password. Someone with the tools to read a locked phone's storage could read it. The list covers earlier reminders with doses still due, the reminders of the next 7 days, and always the next one. For each reminder it holds:

- Its date and time.
- How many medications are due, and when each dose counts as missed.
- Whether it is still to come, showing, snoozed or not to be shown again, and when a showing or snoozed one comes back.

The list also holds the time of Tabs's next alarm and a number that marks a change made before the unlock. It never holds a medication's name, strength or amount, or your history. It isn't in [backup files](#backup-files) or in [Android's own backup](#moving-to-a-new-phone).

Tabs can't extend the list until you unlock the phone. If the phone stays off or locked past the end of the list, you get no new reminders until you unlock it.

## Names in reminders

A reminder says how many medications are due and when. It doesn't name them until you turn names on: tap the gear on **Today**, then **Names in reminders** under **Privacy**. Reminders then give each medication's name, strength and amount. Long names are cut off. If the medications don't all fit, the reminder says how many more there are.

With names on, these can read them:

- Anyone who can see your phone's lock screen.
- Anyone who can see a paired watch that shows your phone's notifications.
- Apps with notification access.

With names off, the watch and those apps still get the number due and the time. They always get the number of medications in the [low stock notification](#low-stock-notification). After a restart, reminders usually have no names [until you unlock the phone](#reminders-before-you-unlock-a-restarted-phone).

## App lock

The app lock keeps someone who is holding your unlocked phone from reading what you take. To turn it on, tap the gear on **Today**, then **App lock** under **Privacy**, and confirm with your fingerprint or face. You need one set up in your phone's settings, and it must be one that Android lets apps use. Some phones have a face unlock that only unlocks the phone. Without one that apps can use, you can't turn the app lock on. On Android 8 and 9, only a fingerprint works.

While the app lock is on, Tabs asks for your fingerprint or face:

- Each time Tabs starts, also after your phone restarts.
- When you come back after Tabs was off the screen for a minute or more. On Android 12 and later, the minute also runs while something else is in front of Tabs, such as recent apps, the notification shade or a dialog of the phone.
- When you turn the screen back on after it went off with Tabs open.

If you close the prompt, Tabs stays locked. It asks again when you tap **Unlock** or when you leave Tabs and come back. On Android 12 and later, it also asks again when you close the notification shade or a dialog of the phone, except in split screen.

If your fingerprint or face doesn't work, or you removed it from the phone, use the phone's PIN, pattern or password, both to open Tabs and to turn the app lock off. Anyone who knows your PIN, pattern or password, or has a fingerprint or face set up on your phone, can open Tabs.

If you remove the PIN, pattern or password from your phone, Tabs has nothing left to ask for. The next time it would ask, it opens, turns the app lock off and tells you so.

Reminders still arrive while Tabs is locked, and you can answer them from the notification without unlocking Tabs, except [before you unlock a restarted phone](#reminders-before-you-unlock-a-restarted-phone). If you tap the reminder itself or the [low stock notification](#low-stock-notification), Tabs asks before it opens. The app lock doesn't hide [names in reminders](#names-in-reminders).

While the app lock is on, screenshots don't show Tabs, and its card in recent apps shows nothing you entered. On Android 12 and later, Tabs hides what you entered while something else is in front of it. On those versions, your screen can show for a moment as recent apps opens, and an open keyboard is closed when you come back.

In split screen, Tabs doesn't hide what you entered, because it can't tell what is in front of it. Its half stays readable while you use the other app, and it can show in recent apps, including medication names. As long as it is on the screen, Tabs also doesn't lock after a minute. To lock it at once, turn the screen off. While Tabs is locked, its half shows nothing you entered.

## Backup files

A backup file holds your medications, their schedules and stock, and your history. It doesn't hold your choices under **Privacy**, and the [app lock](#app-lock) doesn't protect it. To save one, tap the gear on **Today**, then **Save a backup**. Choose **With a password** or **No password**, tap **Choose where to save** and pick a place. You need at least one medication in Tabs.

- With a password, the file is encrypted. Use at least 8 characters and type it twice. Tabs doesn't keep the password and can't recover it. If you lose it, the file can't be opened.
- Without a password, anyone who has the file can read it.

To restore one, tap the gear on **Today**, then **Restore a backup**. While you have no medications in Tabs, that button is on **Today** too. Pick the file and enter its password if it has one. Tabs shows when the file was saved and how many medications it holds. Tap **Restore**, or **Replace** if Tabs already has medications.

Restoring replaces everything in Tabs: the medications already there go, with their schedules, stock and history. You can't undo this. To keep them, tap **Save a backup first** before you tap **Replace**. Anything you recorded after the file was saved isn't in it. Your choice to show [names in reminders](#names-in-reminders) stays as it is.

## Moving to a new phone

Android can bring your medications, their schedules and stock, and your history to a new Android phone. The old phone needs Android 9 or later. There are two ways:

- **From your Google account:** On the old phone, turn on backup in Android's settings and set a screen lock (PIN, pattern or password). Tabs lets Android send your data only if Android encrypts it end to end. Android decides when to back up, and sends nothing new while your data is larger than 25 MB. Tabs can't see whether a backup worked. The new phone needs the same Android version as the old one or a later one. When you set it up, sign in to the same Google account and choose the old phone's backup. Android may ask for the old phone's PIN, pattern or password. If you don't have it, your data can't be restored from this backup. If Android doesn't install Tabs during setup, install it yourself, and Android restores the data before you can open it.
- **Straight from the old phone:** Copy the old phone to the new one while you set up the new one. This doesn't need a screen lock.

Then open Tabs on the new phone. It shows the welcome screen again, even if your data came along. Tap **Get started**, then allow notifications and “Alarms & reminders” if it asks, so that your reminders can arrive on time.

If the [app lock](#app-lock) was on, it is on there too, and Tabs asks you to unlock it before it shows the welcome screen. If the new phone has no PIN, pattern or password, the app lock turns itself off when you open Tabs.

If any medications came along, **Today** shows the notice **Restored from Android's backup**. It gives the date and time your data is from, which is when the backup or copy was made. The notice stays until you tap **Close** or restore a [backup file](#backup-files).

These don't come back:

- Anything you recorded or changed after the backup or copy was made. A dose you took since then can show as due or missed.
- Reminders that were showing or snoozed on the old phone. Tabs also doesn't remind you of doses whose time passed before it set your reminders on the new phone, unless you [snooze them in Tabs](#getting-started).
- Your choice to show [names in reminders](#names-in-reminders). Names are off on the new phone. If you had them on, turn them on again there.

If Android can't restore all of the data, or the new phone has an older version of Tabs than the backup, Tabs starts empty and with the app lock off.

On Android 8, or if you use neither way, save a [backup file](#backup-files) on the old phone, somewhere you can open it from the new one, and restore it there.

## License

Tabs is free software under version 3 of the GNU General Public License only. See [LICENSE](LICENSE).

### Catalogue

Source: NHS Business Services Authority (NHSBSA), NHS dictionary of medicines and devices (dm+d).

Contains information from NHS England, licensed under the current version of the Open Government Licence.

Contains public sector information licensed under the [Open Government Licence v3.0](https://www.nationalarchives.gov.uk/doc/open-government-licence/version/3/).
