package mllhild.fleetreputation;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.DModManager;
import com.fs.starfarer.api.util.Misc;

/** Reputation of each player ship, stored in the save by ship id using plain Java types only. */
public final class FleetReputation {

    /** The settings listed in data/config/LunaSettings.csv. */
    private static final Set<String> LUNA_SETTINGS = new HashSet<String>(Arrays.asList(
            "maxGainPerBattle", "fleeLoss", "maxLossPerBattle", "sModBonus", "dModPenalty"));

    private static final String DATA_KEY = "mllhild_fleetreputation_ships";

    private FleetReputation() {}

    /** The value from LunaLib's settings menu if it has one, otherwise from data/config/settings.json. */
    public static float setting(String name) {
        String id = "fleetReputation_" + name;
        if (LUNA_SETTINGS.contains(name) && Global.getSettings().getModManager().isModEnabled("lunalib")) {
            Float value = LunaBridge.get(id);
            if (value != null) return value;
        }
        return Global.getSettings().getFloat(id);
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
        float modMult = ReputationMath.modMultiplier(member.getVariant().getSMods().size(),
                DModManager.getNumDMods(member.getVariant()), setting("sModBonus"), setting("dModPenalty"));
        return Misc.getMemberStrength(member, false, false, true) * modMult;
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
        float maxGain = setting("maxGainPerBattle");
        for (FleetMemberAPI member : rating.playerShips) {
            float current = ofShip(member);
            float next = ReputationMath.afterWin(current, proven, maxGain);
            if (next > current) ships().put(member.getId(), next);
        }
    }

    /** Takes reputation from every player ship that counts, after a defeat or after fleeing. */
    public static void recordSetback(BattleRating rating, boolean fled) {
        float loss = fled ? setting("fleeLoss")
                : ReputationMath.defeatLoss(rating.reputation(), rating.requiredReputation(), setting("maxLossPerBattle"));
        float min = setting("min");
        for (FleetMemberAPI member : rating.playerShips) {
            float current = ofShip(member);
            float next = ReputationMath.afterLoss(current, loss, min);
            if (next < current) ships().put(member.getId(), next);
        }
    }

    public static String format(float reputation) {
        return String.format(Locale.ROOT, "x%.2f", reputation);
    }
}
