package mllhild.fleetreputation;

/** The reputation formulas, kept free of game classes. Reputation is a strength multiplier; 1 is an unproven ship. */
public final class ReputationMath {

    public static final float BASE = 1f;

    private ReputationMath() {}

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

    /** Moves a ship toward the proven value. Never lowers it, so easy wins neither help nor hurt. */
    public static float afterWin(float current, float proven, float gain) {
        if (proven <= current) return current;
        return current + (proven - current) * Math.max(0f, Math.min(1f, gain));
    }
}
