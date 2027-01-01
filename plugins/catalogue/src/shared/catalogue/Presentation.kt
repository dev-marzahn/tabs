package catalogue

private val tablets = setOf(
  "tablet", "oral tablet", "coated tablet", "film-coated tablet", "sugar-coated tablet", "chewable tablet",
  "dispersible tablet", "effervescent tablet", "gastro-resistant tablet", "orodispersible tablet",
  "modified-release tablet", "12-hour modified-release tablet", "24-hour modified-release tablet",
  "soluble tablet", "sublingual tablet", "buccal tablet",
  "muco-adhesive buccal tablet", "modified-release muco-adhesive buccal tablet",
)
private val capsules = setOf(
  "capsule", "oral capsule", "gastro-resistant capsule", "chewable capsule", "modified-release capsule",
  "12-hour modified-release capsule", "24-hour modified-release capsule",
)
private val creams = setOf(
  "cream", "cutaneous cream", "nasal cream", "rectal cream", "transdermal cream", "vaginal cream",
)
private val drops = setOf("eye drops", "ear drops", "nasal drops", "oral drops", "modified-release drops",
  "ear/eye drops solution", "ear/eye/nose drops solution")
private val injections = setOf("solution for injection", "suspension for injection",
  "prolonged-release solution for injection", "prolonged-release suspension for injection")
private val liquids = setOf("oral solution", "oral suspension", "oral liquid")
private val liquidUnits = setOf("ml", "spoonful")
private val sachets = liquids + setOf("powder for oral solution", "powder for oral suspension", "powder", "oral powder",
  "granules for oral solution", "granules for oral suspension", "granules", "oral granules",
  "gastro-resistant granules", "modified-release granules", "effervescent granules", "effervescent powder")
private val meteredUnits = setOf("actuation", "dose", "puff")
private val inhalers = setOf("pressurised inhalation", "inhalation powder", "metered dose inhaler")

internal enum class Form { Capsule, Cream, Drops, Inhaler, Injection, Liquid, Other, Patch, Sachet, Tablet }

internal fun form(label: String?, handling: String?, dose: String?, routes: Set<String>): Form {
  val unit = handling ?: dose
  val description = label?.lowercase() ?: return Form.Other
  val takenByMouth = routes.isEmpty() || routes.any { it.equals("oral", ignoreCase = true) }
  return when (description) {
    in drops -> Form.Drops
    in tablets -> if (unit == null || unit == "tablet") Form.Tablet else Form.Other
    in capsules -> if (takenByMouth && (unit == null || unit == "capsule")) Form.Capsule else Form.Other
    in inhalers -> when {
      handling == "capsule" || dose == "capsule" -> Form.Other
      handling in meteredUnits || dose in meteredUnits -> Form.Inhaler
      else -> Form.Other
    }
    "transdermal patch" -> Form.Patch
    in injections -> Form.Injection
    in creams -> Form.Cream
    in sachets -> when {
      handling == "sachet" -> Form.Sachet
      description in liquids && (unit == null || unit in liquidUnits) -> Form.Liquid
      else -> Form.Other
    }
    else -> Form.Other
  }
}

private const val quantity = "[0-9]+(?:,[0-9]{3})*(?:\\.[0-9]+)?"
private const val packWeight = "$quantity ?g (?:sachets?|pouch(?:es)?|tubes?)\\b"
private val strength = Regex(
  "(?<=\\s)(?!$packWeight)$quantity ?(?:mg|g|micrograms?|mcg|nanograms?|(?:million )?units?|IU|%|mmol|ppm)" +
    "(?:/(?:$quantity)?(?:ml|litres?|g|hours?|dose|actuation|application))?(?=\\s|$)",
  RegexOption.IGNORE_CASE,
)

internal data class Presentation(val name: String, val strength: String?, val form: Form)

private val duration = Regex("""\b\d+-hour\b""", RegexOption.IGNORE_CASE)

internal fun presentation(name: String, form: Form): Presentation {
  val intact = Presentation(name, null, form)
  val match = strength.findAll(name).singleOrNull() ?: return intact
  val remainder = name.removeRange(match.range).replace("  ", " ").trim()
  if ('/' in remainder || duration.replace(remainder, "").any(Char::isDigit)) return intact
  return Presentation(remainder, match.value, form)
}
