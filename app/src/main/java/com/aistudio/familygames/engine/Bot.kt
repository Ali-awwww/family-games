package com.aistudio.familygames.engine

/**
 * FAIR-AI CONTRACT (SPEC §5). Difficulty changes ONLY the bot's decision
 * quality. Same spawn rules, same information, same speed caps as a human.
 * No frozen start, no perfect information, no rigged spawns.
 *
 * Global numbers (§5.1) are binding:
 *  Easy   700–1100 ms reaction, 35% error
 *  Medium 400–650 ms reaction, 15% error
 *  Hard   250–400 ms reaction, 5% error — floor 250 ms is SLOWER than a
 *         good human's ~200 ms, so the bot wins by better decisions.
 */
enum class BotDifficulty(
    /** Reaction delay range in ms (uniform random per action). */
    val reactionDelayMs: IntRange,
    /** Decision error rate: wrong target / direction / mistimed action. */
    val errorRate: Double,
    /** Movement speed cap as a factor of the human max speed — always 1.0. */
    val speedCapFactor: Float = 1.0f,
    /** Fire/shove/turn cooldown in ms — identical to the human cooldown. */
    val fireCooldownMs: Long = 800L,
    /** Frozen time at match start — always 0 (SPEC §5.1 forbids the freeze). */
    val startFreezeMs: Long = 0L,
    /** G3 Racing: probability of lifting off before an oil slick. Never 1.0. */
    val slickLiftOffProbability: Double,
    /** G8 Catch the Moment: timing error as a fraction of the gauge. Never 0. */
    val catchMomentTimingError: Double,
    /** G2 Tanks: aiming error in degrees; null on Easy = fire in a RANDOM
     * direction, never aim (§5.2 G2). Medium ±20°, Hard ±6°. */
    val tankAimErrorDegrees: Double?,
    /** G6 Air hockey: mallet positioning error in table units (§5.2 G6).
     * Easy ±10, Medium ±4.8, Hard ±2 — its own field, NOT the G8 timing
     * error (fix-round F4). Never 0. */
    val airHockeyPositionError: Float
) {
    EASY(
        reactionDelayMs = 700..1100,
        errorRate = 0.35,
        slickLiftOffProbability = 0.40,
        catchMomentTimingError = 0.25,
        tankAimErrorDegrees = null,
        airHockeyPositionError = 10f
    ),
    MEDIUM(
        reactionDelayMs = 400..650,
        errorRate = 0.15,
        slickLiftOffProbability = 0.70,
        catchMomentTimingError = 0.12,
        tankAimErrorDegrees = 20.0,
        airHockeyPositionError = 4.8f
    ),
    HARD(
        reactionDelayMs = 250..400,
        errorRate = 0.05,
        slickLiftOffProbability = 0.90,
        catchMomentTimingError = 0.05,
        tankAimErrorDegrees = 6.0,
        airHockeyPositionError = 2f
    );

    /** Sample one reaction delay inside the declared range. */
    fun sampleReactionDelayMs(random: java.util.Random): Int {
        val span = reactionDelayMs.last - reactionDelayMs.first + 1
        return reactionDelayMs.first + random.nextInt(span)
    }

    /** Roll one decision error: true means the bot makes a mistake this action. */
    fun rollError(random: java.util.Random): Boolean = random.nextDouble() < errorRate
}
