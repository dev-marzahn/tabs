# Tabs

A medication reminder and log that keeps everything on the user's phone.

## Medications

**Medication**:
Something the user takes, described by name, strength and form, such as "Sertraline 50 mg tablet".
_Avoid_: Medicine, drug, pill, prescription

**Catalogue**:
The list of UK medicines, with their strengths, forms and pack sizes, that a Medication can be picked from.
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
A Dose the user never answered: at the end of its day for a once-a-day Schedule, or when the Schedule's next Dose is due for several times a day (at the latest at the end of the next day when the day pattern leaves it without Doses).
_Avoid_: Skipped, overdue, forgotten

**Unscheduled Intake**:
A Taken Intake that answers no Dose, such as an As-needed Medication or an extra tablet.
_Avoid_: Extra dose, ad-hoc dose

**Adherence**:
The share of a Medication's Doses that were Taken over a period.
_Avoid_: Compliance, score

## Stock

**Stock**:
How many units of a Medication the user has left, which each Taken Intake reduces.
_Avoid_: Inventory, supply, count

**Refill**:
Adding a pack's quantity to a Medication's Stock.
_Avoid_: Restock, top-up, prescription

**Low Stock**:
A Medication whose Stock will run out within the user's warning period or is under their warning count.
_Avoid_: Running out, refill reminder
