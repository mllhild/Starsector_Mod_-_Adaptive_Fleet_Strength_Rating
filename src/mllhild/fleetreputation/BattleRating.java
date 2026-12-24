package mllhild.fleetreputation;

import java.util.ArrayList;
import java.util.List;

import com.fs.starfarer.api.campaign.BattleAPI;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;

/** Strengths of both sides of a player battle, using the same ship rating as the game's auto-resolve. */
public final class BattleRating {

    public float own;
    public float allied;
    public float enemy;
    /** Every player ship that counts toward reputation, including ones not ready for combat. */
    public final List<FleetMemberAPI> playerShips = new ArrayList<FleetMemberAPI>();

    /**
     * @param readyOnly leave out ships that cannot be deployed right now; must be false once a battle was fought,
     *                  because ships lost in it can no longer be deployed
     */
    public static BattleRating of(BattleAPI battle, boolean readyOnly) {
        BattleRating rating = new BattleRating();
        CampaignFleetAPI player = battle.getPlayerCombined();
        CampaignFleetAPI enemy = battle.getNonPlayerCombined();
        if (player == null || enemy == null) return rating;

        for (FleetMemberAPI member : player.getFleetData().getMembersListCopy()) {
            if (!FleetReputation.counts(member)) continue;
            boolean usable = !readyOnly || member.canBeDeployedForCombat();
            float strength = usable ? FleetReputation.strength(member) : 0f;
            if (member.isAlly()) {
                rating.allied += strength;
            } else {
                rating.own += strength;
                rating.playerShips.add(member);
            }
        }
        for (FleetMemberAPI member : enemy.getFleetData().getMembersListCopy()) {
            if (!FleetReputation.counts(member)) continue;
            if (readyOnly && !member.canBeDeployedForCombat()) continue;
            rating.enemy += FleetReputation.strength(member);
        }
        return rating;
    }

    public float reputation() {
        return FleetReputation.ofFleet(playerShips);
    }

    public float requiredReputation() {
        return ReputationMath.required(own, allied, enemy, FleetReputation.setting("requiredAdvantage"));
    }
}
