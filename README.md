# Tabs

Tabs reminds you to take your medication and keeps a log of what you took. It has no ads, no account and no network access. Your data can leave your phone when [Android backs it up or copies it to a new phone](#moving-to-a-new-phone), in the [backup files](#backup-files) you save and in what [a paired watch and other apps](#names-in-reminders) get from your reminders.

Tabs is for Android 8 and later.

Tabs is not a medical device and does not diagnose, treat, cure or prevent any medical condition. Ask your doctor or pharmacist about your medication.

## Getting started

Download a [signed APK](CONTRIBUTING.md#ci-and-publication) and open it on your phone to install Tabs. You can also [build and run Tabs from source](CONTRIBUTING.md#running-the-app).

1. Open Tabs and tap **Get started** on the welcome screen.
   - If you see **Allow notifications**, tap it and grant permission.
   - If you see **Allow “Alarms & reminders”**, tap **Open settings**, allow alarms and reminders for Tabs, then return to Tabs.
2. On **Today**, tap **Add medication**. Enter the name and select a result or use the name as typed.
3. Check the form and unit. Choose **On a schedule**, set the time and amount, choose the days and tap **Save**.
4. On the reminder notification, tap **Take** to log a dose you took, **Snooze** to postpone the reminder, or **Skip** to record that you skipped it. For several doses due together, the options are **Take all**, **Snooze** and **Skip all**.

## Names in reminders

A reminder says how many medications are due and when. It doesn't name them until you turn names on: tap the gear on **Today**, then **Names in reminders** under **Privacy**. Reminders then give each medication's name, strength and amount. If they don't all fit, the reminder says how many more there are.

With names on, these can read them:

- Anyone who can see your lock screen.
- Anyone who can see a paired watch that shows your phone's notifications.
- Apps with notification access.

With names off, the watch and those apps still get the number due and the time.

## Backup files

A backup file holds your medications, their schedules and stock, and your history. To save one, tap the gear on **Today**, then **Save a backup**. Choose **With a password** or **No password**, tap **Choose where to save** and pick a place. You need at least one medication in Tabs.

- With a password, the file is encrypted. Use at least 8 characters and type it twice. Tabs doesn't keep the password and can't recover it. If you lose it, the file can't be opened.
- Without a password, anyone who has the file can read it.

To restore one, tap the gear on **Today**, then **Restore a backup**. Pick the file and enter its password if it has one. Tabs shows when the file was saved and how many medications it holds. Tap **Restore**, or **Replace** if Tabs already has medications.

Restoring replaces everything in Tabs: the medications already there go, with their schedules, stock and history. You can't undo this, so save a backup first if you want to keep them. Anything you recorded after the file was saved isn't in it. Your choice to show [names in reminders](#names-in-reminders) stays as it is.

## Moving to a new phone

Android can bring your medications, their schedules and stock, and your history to a new Android phone. The old phone needs Android 9 or later. There are two ways:

- **From your Google account:** On the old phone, turn on backup in Android's settings and set a screen lock (PIN, pattern or password). Tabs lets Android send your data only if Android encrypts it end to end. Android decides when to back up, and sends nothing new while Tabs holds more than 25 MB. Tabs can't see whether a backup worked. The new phone needs the same Android version as the old one or a later one. When you set it up, sign in to the same Google account and choose the old phone's backup. Android may ask for the old phone's PIN, pattern or password. If you don't have it, your data can't be restored from this backup. If Android doesn't install Tabs during setup, install it yourself, and Android restores the data before you can open it.
- **Straight from the old phone:** Copy the old phone to the new one while you set up the new one. This doesn't need a screen lock.

Then open Tabs on the new phone. It shows the welcome screen again, even if your data came along. Tap **Get started**, then allow notifications and “Alarms & reminders” if it asks, so that your reminders can arrive on time.

If any medications came along, **Today** shows the notice **Restored from Android's backup**. It gives the date and time your data is from, which is when the backup or copy was made. The notice stays until you tap **Close**.

These don't come back:

- Anything you recorded or changed after the backup or copy was made. A dose you took since then can show as due or missed.
- Reminders that were showing or snoozed on the old phone. Tabs also doesn't remind you of doses whose time passed before it set your reminders on the new phone.
- Your choice to show [names in reminders](#names-in-reminders). Names are off on the new phone. If you had them on, turn them on again there.

If Android can't restore all of the data, or the new phone has an older version of Tabs than the backup, Tabs starts empty.

On Android 8, or if you use neither way, save a [backup file](#backup-files) on the old phone, somewhere you can open it from the new one, and restore it there.

## License

Tabs is free software under version 3 of the GNU General Public License only. See [LICENSE](LICENSE).

### Catalogue

Source: NHS Business Services Authority (NHSBSA), NHS dictionary of medicines and devices (dm+d).

Contains information from NHS England, licensed under the current version of the Open Government Licence.

Contains public sector information licensed under the [Open Government Licence v3.0](https://www.nationalarchives.gov.uk/doc/open-government-licence/version/3/).
