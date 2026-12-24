package mllhild.fleetreputation;

import java.util.Collection;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.util.Misc;

/** Reputation of each player ship, stored in the save by ship id using plain Java types only. */
public final class FleetReputation {

    private static final String DATA_KEY = "mllhild_fleetreputation_ships";

    private FleetReputation() {}

    public static float setting(String name) {
        return Global.getSettings().getFloat("fleetReputation_" + name);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Float> ships() {
        Map<String, Object> data = Global.getSector().getPersistentData();
        Map<String, Float> ships = (Map<String, Float>) data.get(DATA_KEY);
        if (ships == null) {
            ships = new HashMap<String, Float>();
            data.put(DATA_KEY, ships);
        }
        return ships;
    }

    public static float ofShip(FleetMemberAPI member) {
        Float value = ships().get(member.getId());
        return value == null ? ReputationMath.BASE : value;
    }

    /** Ships that count toward reputation. Civilian ships do not fight in auto-resolve. */
    public static boolean counts(FleetMemberAPI member) {
        return !member.isCivilian() && !member.isMothballed() && !member.isFighterWing();
    }

    /** Hull damage is left out, so that a fight is rated the same before and after it. */
    public static float strength(FleetMemberAPI member) {
        return Misc.getMemberStrength(member, false, true, true);
    }

    /** Average reputation of the player's ships, weighted by ship strength, with extra weight on the flagship. */
    public static float ofFleet(Collection<FleetMemberAPI> members) {
        float flagshipWeight = setting("flagshipWeight");
        float total = 0f;
        float weights = 0f;
        for (FleetMemberAPI member : members) {
            if (member.isAlly() || !counts(member)) continue;
            float weight = strength(member) * (member.isFlagship() ? flagshipWeight : 1f);
            total += ofShip(member) * weight;
            weights += weight;
        }
        return weights <= 0f ? ReputationMath.BASE : total / weights;
    }

    public static float ofPlayerFleet() {
        CampaignFleetAPI fleet = Global.getSector().getPlayerFleet();
        return fleet == null ? ReputationMath.BASE : ofFleet(fleet.getFleetData().getMembersListCopy());
    }

    /** Credits a won battle to every player ship that counts. */
    public static void recordWin(BattleRating rating) {
        float proven = ReputationMath.proven(rating.own, rating.allied, rating.enemy,
                setting("requiredAdvantage"), setting("provenMargin"), setting("max"));
        float gain = setting("gainPerWin");
        for (FleetMemberAPI member : rating.playerShips) {
            float current = ofShip(member);
            float next = ReputationMath.afterWin(current, proven, gain);
            if (next > current) ships().put(member.getId(), next);
        }
    }

    public static String format(float reputation) {
        return String.format(Locale.ROOT, "x%.2f", reputation);
    }
}
