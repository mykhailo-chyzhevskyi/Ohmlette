package ua.chyzhevskyi.ohmlette.history

/** Dimension check for old saved cards too; never converts an ambiguous PDF unit. */
internal fun parameterUnitIssue(name:String,unit:String):String? {
    val lower=name.lowercase(java.util.Locale.ROOT)
    if(listOf("опір","rds","resistance").none {lower.contains(it)}) return null
    val normalized=unit.lowercase(java.util.Locale.ROOT).replace("µ","u").replace("μ","u").replace("ω","ohm").replace(" ","")
    return if(Regex("[munpkmg]?ohms?").matches(normalized)) null else "Одиниця не відповідає опору. Звірте PDF або повторіть аналіз."
}
