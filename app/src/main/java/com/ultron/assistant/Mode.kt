package com.ultron.assistant

import androidx.compose.ui.graphics.Color

/** One switchable assistant style. [server] is the name the backend knows it by. */
enum class Mode(
    val title: String,
    val server: String,
    val color: Color,
    val pitch: Float,
    val rate: Float,
    val greeting: String,
    private val spoken: String,
) {
    ULTRON("ULTRON", "boss", Color(0xFFE0102A), 0.85f, 1.0f,
        "ULTRON online hai, boss. Bolo, kya karna hai?", "ultron|अल्ट्रॉन"),
    NOVA("NOVA", "nova", Color(0xFFFFB300), 0.95f, 1.05f,
        "Nova ready hai, boss. Plan batao.", "nova|नोवा"),
    TARA("TARA", "tara", Color(0xFF12D6C5), 1.2f, 1.1f,
        "Tara haazir hai, boss. Jaldi se kaam batao.", "tara|तारा"),
    SHIKARI("SHIKARI", "shikari", Color(0xFF8B45FF), 0.55f, 0.9f,
        "Shikari jaag gaya, boss. Kiska kaam tamaam karna hai?", "shikari|शिकारी"),
    PARI("PARI", "pari", Color(0xFFFF4FA3), 1.35f, 1.0f,
        "Hi boss! Pari aa gayi. Aaj ka din kaisa raha?", "pari|परी");

    /** True when the whole sentence is a request for this mode, such as "Nova ko bulao". */
    fun calledBy(text: String): Boolean = Regex(
        """^\\s*($spoken)(\\s+(mode|मोड|ko bulao|को बुलाओ|wapas|वापस|wapas aao|वापस आओ))?[\\s.!?।]*$""",
        RegexOption.IGNORE_CASE,
    ).matches(text)
}
