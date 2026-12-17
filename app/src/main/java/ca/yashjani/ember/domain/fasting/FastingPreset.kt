package ca.yashjani.ember.domain.fasting

/** Preset rhythms (plan §2.2). `fastMinutes` is the fasting window; the rest of the day is the eating window. */
enum class FastingPreset(val id: String, val label: String, val fastMinutes: Int, val blurb: String) {
    P13_11("13:11", "13:11", 13 * 60, "A gentle start: a long overnight fast with an early dinner."),
    P14_10("14:10", "14:10", 14 * 60, "Easy to keep: skip late-night snacks and have a slightly later breakfast."),
    P16_8("16:8", "16:8", 16 * 60, "The classic: an 8-hour eating window, often noon to 8 pm."),
    P18_6("18:6", "18:6", 18 * 60, "A tighter 6-hour eating window for people used to fasting."),
    P20_4("20:4", "20:4", 20 * 60, "A 4-hour eating window. Best once 16:8 feels comfortable."),
    OMAD("omad", "OMAD 23:1", 23 * 60, "One meal a day. Demanding — check in with how you feel."),
    H36(
        "36h",
        "36 hours",
        36 * 60,
        "An extended fast across a full day. Talk to a doctor first if you have health conditions."
    )
    ;

    companion object {
        val DEFAULT = P16_8

        fun fromId(id: String?): FastingPreset? = entries.firstOrNull { it.id == id }
    }
}
