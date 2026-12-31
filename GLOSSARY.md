# [Tabs](README.md) glossary

## Medications

**Medication**:
Something the user takes. Each Medication has a name, a form and a unit for measuring Amounts. Strength is optional.
_Avoid_: Medicine, drug, pill, prescription

**Catalogue**:
The list the user searches when adding a Medication. It also gives the pack sizes for a Refill. In [builds with dm+d data](CONTRIBUTING.md#catalogue), it lists UK medicines.
_Avoid_: Database, drug list, dm+d (in the app)

**As-needed Medication**:
A Medication taken only when the user needs it, with no Schedule and no reminders.
_Avoid_: PRN, on-demand

**Archived Medication**:
A Medication the user has stopped taking, kept with its history.
_Avoid_: Deleted, inactive, finished

## Schedules and Doses

**Schedule**:
When and how much of one Medication the user takes: times of day, a day pattern, and a start and optional end date.
_Avoid_: Plan, regimen, routine

**Amount**:
How much of a Medication one Dose or Intake is, in the Medication's unit, such as ½ tablet or 2.5 ml.
_Avoid_: Dose (for a quantity), dosage, strength

**Dose**:
One planned occurrence of a Schedule: a Medication, a date and time, and an Amount.
_Avoid_: Reminder, slot, occurrence, event

**Reminder**:
The notification for the Doses due at the same time.
_Avoid_: Alarm, alert, Dose

## Intakes

**Intake**:
What the user recorded for a Dose, or an Unscheduled Intake.
_Avoid_: Log entry, record, event

**Taken**:
An Intake saying the user took an Amount at a given time.
_Avoid_: Done, confirmed

**Skipped**:
An Intake saying the user chose not to take a Dose.
_Avoid_: Missed, dismissed

**Missed**:
An unanswered Dose becomes Missed at the end of its day if the Schedule has one time per day. With several times per day, the cutoff is the next Dose on that Schedule. For the last Dose of the day, if the Schedule has no Dose the following day (including when the Schedule ends), the cutoff is the end of that following day.
_Avoid_: Skipped, overdue, forgotten

**Unscheduled Intake**:
A Taken Intake that answers no Dose, such as an As-needed Medication or an extra tablet.
_Avoid_: Extra dose, ad-hoc dose

**Adherence**:
For one Medication over a period, Taken ÷ (Taken + Skipped + Missed). Only scheduled Doses count. Due and Upcoming Doses do not count.
_Avoid_: Compliance, score

## Stock

**Stock**:
How much of a Medication the user has left: the quantity they last counted, plus the Refills added since, less the Amounts Taken since. The user [sets it](README.md#stock) for each Medication they want to keep it for.
_Avoid_: Inventory, supply, balance

**Refill**:
A quantity of a Medication the user adds to its Stock, such as a pack they picked up.
_Avoid_: Prescription, order, top-up, restock

**Low Stock**:
Stock that lasts fewer days than the Medication's warning period, is under the count the user set for it, or is used up. [The user can change both](README.md#stock) for each Medication. Only a Medication that isn't archived, and that has Doses to come or is taken as needed, can have Low Stock. The app says a Medication is running low.
_Avoid_: Out of stock, shortage, reorder point, threshold

## Locks

**App lock**:
The setting that makes Tabs ask for a fingerprint or face, or the phone's screen lock, [before it shows anything the user entered](README.md#app-lock). While it keeps Tabs closed, Tabs is locked.
_Avoid_: Biometric lock, passcode, screen lock

**Screen lock**:
The phone's own PIN, pattern or password. The app also calls it the phone's PIN, pattern or password.
_Avoid_: Lock screen (what the phone shows while it is locked), app lock

**First unlock**:
The first time the user unlocks the phone after a restart. On most phones with a screen lock, Android keeps the user's data in Tabs [closed until then](README.md#reminders-before-you-unlock-a-restarted-phone).
_Avoid_: Boot, restart, unlocking Tabs

## Backups

**Backup file**:
A file the user saves from Tabs with every Medication and its Stock, Schedule and Intake, with or without a password. The app calls it a backup.
_Avoid_: Export, archive, device backup

**Device backup**:
The copy of the user's data that Android makes, either in their Google account or straight on a new phone. The app calls it Android's own backup. [Android 8 makes none for Tabs](README.md#moving-to-a-new-phone).
_Avoid_: Backup file, cloud backup, sync
