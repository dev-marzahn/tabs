package dev.marzahn.tabs.logic.database

import androidx.room.TypeConverter
import dev.marzahn.tabs.logic.model.MedicationForm

internal class TabsTypeConverters {
  @TypeConverter
  fun fromIntakeKind(kind: IntakeKind): String = kind.name

  @TypeConverter
  fun toIntakeKind(value: String): IntakeKind = IntakeKind.valueOf(value)

  @TypeConverter
  fun fromMedicationForm(form: MedicationForm): String = form.name

  @TypeConverter
  fun toMedicationForm(value: String): MedicationForm = MedicationForm.valueOf(value)
}
