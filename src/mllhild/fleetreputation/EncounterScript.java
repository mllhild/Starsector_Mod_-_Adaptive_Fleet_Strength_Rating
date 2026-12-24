package mllhild.fleetreputation;

import java.util.List;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BaseCampaignEventListener;
import com.fs.starfarer.api.campaign.BattleAPI;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.OptionPanelAPI;
import com.fs.starfarer.api.campaign.listeners.CoreAutoresolveListener;
import com.fs.starfarer.api.combat.EngagementResultAPI;
import com.fs.starfarer.api.fleet.FleetGoal;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.BattleAutoresolverPluginImpl.FleetAutoresolveData;
import com.fs.starfarer.api.impl.campaign.BattleAutoresolverPluginImpl.FleetMemberAutoresolveData;
import com.fs.starfarer.api.impl.campaign.FleetEncounterContext;
import com.fs.starfarer.api.impl.campaign.FleetInteractionDialogPluginImpl;
import com.fs.starfarer.api.impl.campaign.FleetInteractionDialogPluginImpl.OptionId;
import com.fs.starfarer.api.util.Misc;

/**
 * Adds the game's own auto-resolve option to the fleet encounter menu, applies reputation to auto-resolve strength,
 * and credits manually won battles.
 *
 * It works on whatever fleet encounter dialog is open instead of replacing it, so it also works with mods that
 * bring their own version of that dialog, such as Nexerelin.
 */
public class EncounterScript extends BaseCampaignEventListener implements EveryFrameScript, CoreAutoresolveListener {

    private BattleAPI battle;
    private BattleRating rating;
    private boolean fought;
    private boolean credited;
    private boolean autoresolvedBattle;
    private boolean autoresolving;

    public EncounterScript() {
        super(false);
    }

    public boolean isDone() {
        return false;
    }

    public boolean runWhilePaused() {
        return true;
    }

    public void advance(float amount) {
        autoresolving = false;

        InteractionDialogAPI dialog = Global.getSector().getCampaignUI().getCurrentInteractionDialog();
        if (dialog == null) {
            if (!Global.getSector().isPaused()) track(null);
            return;
        }
        if (!(dialog.getPlugin() instanceof FleetInteractionDialogPluginImpl)) return;
        Object context = dialog.getPlugin().getContext();
        if (!(context instanceof FleetEncounterContext)) return;

        FleetEncounterContext encounter = (FleetEncounterContext) context;
        BattleAPI current = encounter.getBattle();
        if (current == null || !current.isPlayerInvolved()) return;

        track(current);
        // Rate the fight as it stood before the first engagement.
        if (!fought) rating = BattleRating.of(current, true);

        offerAutoresolve(dialog.getOptionPanel(), encounter);
    }

    private void track(BattleAPI current) {
        if (battle == current) return;
        battle = current;
        rating = null;
        fought = false;
        credited = false;
        autoresolvedBattle = false;
    }

    private void offerAutoresolve(OptionPanelAPI options, FleetEncounterContext encounter) {
        if (!options.hasOption(OptionId.ENGAGE) || options.hasOption(OptionId.AUTORESOLVE_PURSUE)) return;
        if (battle.isStationInvolved(battle.getNonPlayerSide())) return;

        CampaignFleetAPI enemy = battle.getNonPlayerCombined();
        boolean hostile = encounter.isEngagedInHostilities()
                || (enemy.getAI() != null && enemy.getAI().isHostileTo(battle.getPlayerCombined()));
        if (!hostile) return;

        BattleRating now = fought ? BattleRating.of(battle, true) : rating;
        if (now.own <= 0f || now.enemy <= 0f) return;

        float required = now.requiredReputation();
        float reputation = now.reputation();
        boolean offered = reputation >= required;
        String tooltip;
        if (offered) {
            tooltip = "Your crews have proven they can win fights like this one. Your second-in-command will lead the "
                    + "ships you pick, and the battle is resolved automatically.\n\nFleet Reputation: "
                    + FleetReputation.format(reputation);
        } else {
            tooltip = "Your fleet has not yet proven itself against opposition this strong. Winning this battle yourself "
                    + "will raise your Fleet Reputation.\n\nFleet Reputation: " + FleetReputation.format(reputation)
                    + ", needed: " + FleetReputation.format(required);
        }
        options.addOption("Order your second-in-command to handle it", OptionId.AUTORESOLVE_PURSUE, tooltip);
        if (offered) {
            // The game normally does this on the pre-battle screen, which this option skips. It sets the XP bonus.
            encounter.computeBattleDifficulty();
        } else {
            options.setEnabled(OptionId.AUTORESOLVE_PURSUE, false);
        }
    }

    /** Called by the game for each side of every auto-resolved battle, including those between AI fleets. */
    public void modifyDataForFleet(FleetAutoresolveData data) {
        CampaignFleetAPI player = Global.getSector().getPlayerFleet();
        if (player == null) return;

        List<FleetMemberAPI> playerShips = player.getFleetData().getMembersListCopy();
        float own = 0f;
        float total = 0f;
        for (FleetMemberAutoresolveData ship : data.members) {
            if (!ship.combatReady) continue;
            total += ship.strength;
            if (playerShips.contains(ship.member)) own += ship.strength;
        }
        if (own <= 0f) return;

        autoresolving = true;
        float reputation = FleetReputation.ofFleet(playerShips);
        data.fightingStrength *= 1f + (reputation - 1f) * own / total;
    }

    @Override
    public void reportPlayerEngagement(EngagementResultAPI result) {
        BattleAPI current = result.getBattle();
        if (current == null) return;
        track(current);

        if (autoresolving) autoresolvedBattle = true;
        autoresolving = false;
        if (rating == null) rating = BattleRating.of(current, false);
        fought = true;

        if (credited || autoresolvedBattle || !result.didPlayerWin()) return;
        if (result.getWinnerResult().getGoal() == FleetGoal.ESCAPE) return;
        if (rating.own <= 0f || rating.enemy <= 0f) return;
        credited = true;

        float before = rating.reputation();
        FleetReputation.recordWin(rating);
        float after = rating.reputation();

        InteractionDialogAPI dialog = Global.getSector().getCampaignUI().getCurrentInteractionDialog();
        if (dialog != null && !FleetReputation.format(before).equals(FleetReputation.format(after))) {
            dialog.getTextPanel().addPara("Fleet Reputation increased from %s to %s", Misc.getPositiveHighlightColor(),
                    Misc.getHighlightColor(), FleetReputation.format(before), FleetReputation.format(after));
        }
    }
}
