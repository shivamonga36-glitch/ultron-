package com.ultron.assistant

/** What a heard sentence asks ULTRON to do. Plain Kotlin so it can be unit tested. */
sealed interface Command {
    data object Wake : Command
    data object Lock : Command
    data class Play(val query: String) : Command
    data class Ask(val text: String) : Command
}

private val WAKE = Regex("""(?:\b(?:hey|hi|ok|okay)\s+)?(?:\b(?:ultron|ultran|altron|ultra on|ultra run)\b|अल्ट्रॉन|अल्ट्रोन)""")
private val LOCK = Regex("""^(?:please )?(?:lock (?:the |my )?(?:phone|screen)|(?:phone|screen) lock(?: (?:karo|kar do|kardo|kar de))?|(?:phone|फोन) (?:लॉक) (?:करो|कर दो))(?: please)?$""")
private val PLAY_FIRST = Regex("""^(?:please )?play\s+(.*)$""")
private val PLAY_LAST = Regex("""^(.*?)\s*(?:bajao|baja do|bajado|chalao|chala do|chalado|play karo|play kar do|बजाओ|चलाओ)$""")
private val FILLER = Regex("""^(?:(?:this|the|a|some|ye|yeh|koi)\s+)?(?:(?:song|gana|gaana|music|गाना)\s*)?|\s*\b(?:song|gana|gaana)$|\s*गाना$""")

private fun clean(text: String) =
    text.lowercase().replace(Regex("""[.,!?।]"""), " ").replace(Regex("""\s+"""), " ").trim()

/** Text after the wake word, or null if the wake word was not said. */
fun afterWake(heard: String): String? {
    val text = clean(heard)
    val match = WAKE.find(text) ?: return null
    return text.substring(match.range.last + 1).trim()
}

fun parseCommand(afterWake: String): Command {
    val text = clean(afterWake)
    if (text.isEmpty()) return Command.Wake
    if (LOCK.matches(text)) return Command.Lock
    val song = PLAY_FIRST.find(text)?.groupValues?.get(1) ?: PLAY_LAST.find(text)?.groupValues?.get(1)
    if (song != null) return Command.Play(song.replace(FILLER, "").trim())
    return Command.Ask(text)
}
