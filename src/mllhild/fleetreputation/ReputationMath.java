package mllhild.fleetreputation;

/** The reputation formulas, kept free of game classes. Reputation is a strength multiplier; 1 is an unproven ship. */
public final class ReputationMath {

    public static final float BASE = 1f;

    private ReputationMath() {}

    /** Strength of a ship with S-mods and D-mods compared to a clean one. Bonus and penalty are percent per mod. */
    public static float modMultiplier(int sMods, int dMods, float sModBonus, float dModPenalty) {
        return Math.max(0.2f, 1f + (sMods * sModBonus - dMods * dModPenalty) / 100f);
    }

    /** The fleet reputation at which auto-resolve is offered against this enemy. */
    public static float required(float own, float allied, float enemy, float requiredAdvantage) {
        if (own <= 0f) return Float.POSITIVE_INFINITY;
        return (enemy * requiredAdvantage - allied) / own;
    }

    /** The reputation that beating this enemy proves: enough to be offered a slightly harder fight. */
    public static float proven(float own, float allied, float enemy, float requiredAdvantage, float margin, float max) {
        if (own <= 0f) return BASE;
        float value = required(own, allied, enemy * margin, requiredAdvantage);
        return Math.max(BASE, Math.min(max, value));
    }

    /** Raises a ship toward the proven value, by at most maxGain. Never lowers it, so easy wins do not hurt. */
    public static float afterWin(float current, float proven, float maxGain) {
        if (proven <= current) return current;
        // Rounded so that many small gains do not drift just below a threshold.
        return Math.min(proven, Math.round((current + maxGain) * 10000f) / 10000f);
    }

    /**
     * What a defeat costs: all of maxLoss for a fight the fleet's reputation covered, and proportionally less the
     * further the enemy was beyond that.
     */
    public static float defeatLoss(float reputation, float required, float maxLoss) {
        if (required <= reputation) return maxLoss;
        return maxLoss * reputation / required;
    }

    /** Lowers a ship by the given amount, but not below min. */
    public static float afterLoss(float current, float loss, float min) {
        return Math.min(current, Math.max(min, current - loss));
    }
}
