package mllhild.fleetreputation.rulecmd;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.impl.campaign.rulecmd.BaseCommandPlugin;
import com.fs.starfarer.api.util.Misc.Token;

import mllhild.fleetreputation.FleetReputation;

/** Rule condition: does this enemy know who the player is, and has the player's fleet made a name for itself? */
public class FleetRepRecognized extends BaseCommandPlugin {

    /** Machines, monsters and the like, which have their own lines. */
    private static final Set<String> NOT_TALKATIVE = new HashSet<String>(Arrays.asList(
            "remnant", "derelict", "omega", "threat", "dweller", "sleeper", "player", "uaf_mimic"));

    /** Quest fleets whose own conversation must not be replaced. */
    private static final String[] QUEST_FLAGS = { "$KOLT_armada", "$sdtu_interceptFleet", "$rogueMiner" };

    public boolean execute(String ruleId, InteractionDialogAPI dialog, List<Token> params, Map<String, MemoryAPI> memoryMap) {
        SectorEntityToken target = dialog == null ? null : dialog.getInteractionTarget();
        if (!(target instanceof CampaignFleetAPI)) return false;
        CampaignFleetAPI fleet = (CampaignFleetAPI) target;
        if (fleet.getFaction() == null || NOT_TALKATIVE.contains(fleet.getFaction().getId())) return false;

        CampaignFleetAPI player = Global.getSector().getPlayerFleet();
        if (!fleet.knowsWhoPlayerIs() && !player.isTransponderOn()) return false;

        for (String flag : QUEST_FLAGS) {
            if (fleet.getMemoryWithoutUpdate().contains(flag)) return false;
        }
        PersonAPI commander = fleet.getCommander();
        if (commander == null || commander.isAICore()) return false;
        // Named characters speak for themselves.
        if (Global.getSector().getImportantPeople().containsPerson(commander)) return false;

        return FleetReputation.ofPlayerFleet() >= FleetReputation.setting("recognizedAt");
    }
}
