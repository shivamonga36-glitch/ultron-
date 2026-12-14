package com.ultron.assistant

/** A spoken or typed request that the phone can carry out itself. */
sealed class Command {
    object Lock : Command()
    data class Play(val song: String) : Command()
    data class Open(val app: String) : Command()
    data class Torch(val on: Boolean) : Command()
    data class Volume(val up: Boolean) : Command()

    companion object {
        private val lock = Regex("""(please )?(lock (the |my )?(phone|screen)( now| please)?|(phone|screen) (ko )?lock( kar| karo| kar do)?|(फ़ोन|फोन|स्क्रीन) (को )?लॉक( कर| करो| कर दो)?|लॉक (द )?(फ़ोन|फोन|स्क्रीन))""")
        private val torchOn = Regex("""(turn on (the )?(torch|flashlight)|(torch|flashlight|टॉर्च) (on|chalu|jalao|ऑन|चालू|जलाओ)( karo| kar do| करो| कर दो)?)""")
        private val torchOff = Regex("""(turn off (the )?(torch|flashlight)|(torch|flashlight|टॉर्च) (off|band|बंद|ऑफ)( karo| kar do| करो| कर दो)?)""")
        private val volumeUp = Regex("""(volume|आवाज़|आवाज|वॉल्यूम) (up|badhao|badha do|बढ़ाओ|बढ़ा दो)""")
        private val volumeDown = Regex("""(volume|आवाज़|आवाज|वॉल्यूम) (down|kam karo|kam kar do|कम करो|कम कर दो)""")
        private val playFirst = Regex("""(?:please )?(?:play|प्ले) (.+)""")
        private val playLast = Regex("""(.+?) (?:play karo|play kar do|bajao|baja do|chalao|chala do|प्ले करो|प्ले कर दो|बजाओ|बजा दो|चलाओ|चला दो)""")
        private val openFirst = Regex("""(?:please )?(?:open|ओपन) (.+)""")
        private val openLast = Regex("""(.+?) (?:kholo|khol do|khol|open karo|open kar do|open kar|खोलो|खोल दो|खोलिए|खोल|ओपन करो|ओपन कर दो|ओपन कर)""")

        private val spokenApps = mapOf(
        "youtube" to "यूट्यूब यू ट्यूब यूटूब",
        "whatsapp" to "व्हाट्सएप व्हाट्सऐप व्हाट्सप्प वाट्सएप वॉट्सऐप व्हाट्सअप वाट्सअप",
        "instagram" to "इंस्टाग्राम इन्स्टाग्राम इंस्टा insta",
        "facebook" to "फेसबुक",
        "snapchat" to "स्नैपचैट स्नेपचैट",
        "telegram" to "टेलीग्राम टेलिग्राम",
        "camera" to "कैमरा कैमरे",
        "gallery" to "गैलरी गेलरी",
        "settings" to "सेटिंग सेटिंग्स",
        "chrome" to "क्रोम",
        "google" to "गूगल",
        "maps" to "मैप मैप्स",
        "gmail" to "जीमेल",
        "phone" to "फोन फ़ोन",
        "messages" to "मैसेज मैसेजेस",
        "calculator" to "कैलकुलेटर",
        "clock" to "घड़ी क्लॉक",
        "calendar" to "कैलेंडर",
        "photos" to "फोटो फोटोज़ फोटोज",
        "spotify" to "स्पॉटिफाई स्पोटिफाई",
        "playstore" to "प्लेस्टोर प्ले-स्टोर",
        "files" to "फाइल्स फ़ाइल्स",
        "contacts" to "कॉन्टैक्ट कॉन्टैक्ट्स",
        "music" to "म्यूजिक म्यूज़िक",
        ).flatMap { (app, names) -> names.split(" ").map { it to app } }.toMap()

        /** The recogniser writes Hindi speech in Devanagari, but app labels are mostly in English. */
        private fun appName(said: String): String {
            val name = said.replace(Regex("""( (app|ऐप|एप))$"""), "").trim()
            if (name == "प्ले स्टोर" || name == "play store") return "playstore"
            return spokenApps[name] ?: name
        }

        /** Returns null when the sentence is ordinary chat. Only whole sentences count. */
        fun parse(said: String): Command? {
            val text = said.lowercase().trim().trim('.', '!', '?', '।').trim()
                .replace(Regex("""^(hey |hi |हे )?(ultron|अल्ट्रॉन)[, ]+"""), "")
            if (lock.matches(text)) return Lock
            if (torchOn.matches(text)) return Torch(true)
            if (torchOff.matches(text)) return Torch(false)
            if (volumeUp.matches(text)) return Volume(true)
            if (volumeDown.matches(text)) return Volume(false)
            (playFirst.matchEntire(text) ?: playLast.matchEntire(text))?.let { return Play(it.groupValues[1]) }
            (openFirst.matchEntire(text) ?: openLast.matchEntire(text))?.let { return Open(appName(it.groupValues[1])) }
            return null
        }
    }
}
