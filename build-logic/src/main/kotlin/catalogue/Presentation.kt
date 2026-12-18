package catalogue

private val tablets = setOf(
  "tablet", "coated tablet", "film-coated tablet", "sugar-coated tablet", "chewable tablet",
  "dispersible tablet", "effervescent tablet", "gastro-resistant tablet", "orodispersible tablet",
  "modified-release tablet", "12-hour modified-release tablet", "24-hour modified-release tablet",
  "soluble tablet", "sublingual tablet", "buccal tablet",
  "muco-adhesive buccal tablet", "modified-release muco-adhesive buccal tablet",
)
private val capsules = setOf(
  "capsule", "gastro-resistant capsule", "chewable capsule", "modified-release capsule",
  "12-hour modified-release capsule", "24-hour modified-release capsule",
)
private val drops = setOf("eye drops", "ear drops", "nasal drops", "oral drops", "ear/eye drops solution",
  "ear/eye/nose drops solution")
private val sachets = setOf("powder for oral solution", "powder for oral suspension", "granules for oral solution",
  "granules for oral suspension", "oral solution", "oral suspension", "granules", "modified-release granules", "powder")
private val meteredUnits = setOf("actuation", "dose", "puff")
private val inhalers = setOf("pressurised inhalation", "inhalation powder", "metered dose inhaler")

internal enum class Form(val discrete: Boolean) {
  Capsule(true),
  Cream(false),
  Drops(false),
  Inhaler(false),
  Injection(true),
  Liquid(false),
  Other(false),
  Patch(true),
  Sachet(true),
  Tablet(true),
}

internal fun form(label: String?, handling: String?, dose: String?, nonOral: Boolean): Form {
  val unit = handling ?: dose
  val description = label?.lowercase() ?: return Form.Other
  return when (description) {
    in drops -> Form.Drops
    in tablets -> if (unit == null || unit == "tablet") Form.Tablet else Form.Other
    in capsules -> if (!nonOral && (unit == null || unit == "capsule")) Form.Capsule else Form.Other
    in inhalers -> when {
      handling == "capsule" || dose == "capsule" -> Form.Other
      handling in meteredUnits || dose in meteredUnits -> Form.Inhaler
      else -> Form.Other
    }
    "transdermal patch" -> Form.Patch
    "solution for injection", "suspension for injection" -> Form.Injection
    "cream" -> Form.Cream
    in sachets -> when {
      handling == "sachet" -> Form.Sachet
      description in setOf("oral solution", "oral suspension") && unit == "ml" -> Form.Liquid
      else -> Form.Other
    }
    else -> Form.Other
  }
}

private const val quantity = "[0-9]+(?:\\.[0-9]+)?"
private val strength = Regex(
  "(?<=\\s)$quantity ?(?:mg|g|micrograms?|mcg|nanograms?|units?|IU|%)(?:/(?:$quantity)?(?:ml|g|hour|dose))?(?=\\s|$)",
  RegexOption.IGNORE_CASE,
)

internal data class Presentation(val name: String, val strength: String?, val form: Form)

private val duration = Regex("""\b\d+-hour\b""", RegexOption.IGNORE_CASE)

internal fun presentation(name: String, form: Form): Presentation {
  val intact = Presentation(name, null, form)
  val match = strength.findAll(name).singleOrNull() ?: return intact
  if ('/' !in match.value && '%' !in match.value && !form.discrete) return intact
  val remainder = name.removeRange(match.range).replace("  ", " ").trim()
  if ('/' in remainder || duration.replace(remainder, "").any(Char::isDigit)) return intact
  return Presentation(remainder, match.value, form)
}
