package com.bookah.ash.data

import kotlin.random.Random

/**
 * Short quitting tips, drawn from NHS, HSE (Ireland), WHO and Cochrane advice.
 * Shown one at a time on the Smokes tab.
 */
object Tips {
    val ALL = listOf(
        "A craving peaks and passes in a few minutes. Wait it out.",
        "Craving? Breathe in for 4, out for 6, ten times.",
        "Sip a glass of cold water slowly when the urge hits.",
        "A few minutes of brisk walking cuts cravings fast.",
        "Cut the smokes you'd barely miss first: boredom, phone, \"just because\".",
        "Push your first smoke of the day a little later every few days.",
        "Never light up straight out of bed: shower and eat first.",
        "After a meal, get up from the table straight away.",
        "Have your coffee somewhere you don't usually smoke.",
        "Keep no cigarettes or lighter in the car.",
        "Tell people your quit day and ask smokers not to offer.",
        "The night before quit day, bin cigarettes, lighters and ashtrays.",
        "A patch plus gum or lozenges works better than either alone.",
        "Varenicline and cytisine are among the most effective quit aids: ask your doctor.",
        "Starting nicotine replacement before quit day may help a little more.",
        "Free phone support from a quit line raises your chances.",
        "Withdrawal is worst in the first 3 days and fades over 2 to 4 weeks.",
        "Go easy on alcohol at first: it's one of the biggest triggers for slips.",
        "One cigarette is a slip, not a relapse. Just don't have the next one.",
        "Over today's limit? Don't make it up tomorrow — just aim for tomorrow's number.",
        "Keep your hands busy: a water bottle, a pen, a stress ball.",
        "12 hours after your last cigarette, carbon monoxide in your blood is back to normal.",
        "Within 2 to 12 weeks of quitting, circulation and lung function improve.",
        "Write down why you're quitting and read it when a craving hits.",
        "Money not spent on tobacco adds up fast: Ash shows how much.",
    )

    /** A tip that changes every half hour but stays put in between; [shuffle] steps to another. */
    fun at(now: Long, shuffle: Int = 0): String {
        val slot = now / (30 * 60_000L)
        val first = Random(slot).nextInt(ALL.size)
        return ALL[(first + shuffle) % ALL.size]
    }
}
