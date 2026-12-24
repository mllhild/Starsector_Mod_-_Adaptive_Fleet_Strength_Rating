package mllhild.fleetreputation;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.impl.campaign.intel.BaseIntelPlugin;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.SectorMapAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;

/** The "Fleet Reputation" entry under "Fleet log" on the intel screen. Never written to the save. */
public class FleetReputationIntel extends BaseIntelPlugin {

    public FleetReputationIntel() {
        neverClicked = null; // not "new" every time a save is loaded
    }

    @Override
    protected String getName() {
        return "Fleet Reputation: " + FleetReputation.format(FleetReputation.ofPlayerFleet());
    }

    @Override
    public String getSmallDescriptionTitle() {
        return "Fleet Reputation";
    }

    @Override
    public String getIcon() {
        return Global.getSettings().getSpriteName("intel", "fleet_log");
    }

    @Override
    public Set<String> getIntelTags(SectorMapAPI map) {
        Set<String> tags = super.getIntelTags(map);
        tags.add(Tags.INTEL_FLEET_LOG);
        return tags;
    }

    @Override
    public IntelSortTier getSortTier() {
        return IntelSortTier.TIER_0;
    }

    @Override
    public boolean hasImportantButton() {
        return false;
    }

    @Override
    public void createSmallDescription(TooltipMakerAPI info, float width, float height) {
        float opad = 10f;
        Color h = Misc.getHighlightColor();

        List<FleetMemberAPI> ships = new ArrayList<FleetMemberAPI>();
        float strength = 0f;
        for (FleetMemberAPI member : Global.getSector().getPlayerFleet().getFleetData().getMembersListCopy()) {
            if (!FleetReputation.counts(member)) continue;
            ships.add(member);
            strength += FleetReputation.strength(member);
        }
        float reputation = FleetReputation.ofFleet(ships);

        info.addPara("Your fleet's reputation is %s. It multiplies your fleet's strength when a battle is auto-resolved, "
                + "and decides which fights your second-in-command can handle for you.",
                opad, h, FleetReputation.format(reputation));
        info.addPara("Fleet strength: %s", opad, h, Misc.getRoundedValueMaxOneAfterDecimal(strength));
        info.addPara("Strength with reputation: %s", 3f, h, Misc.getRoundedValueMaxOneAfterDecimal(strength * reputation));
        info.addPara("Win battles yourself against opposition stronger than your reputation covers to raise it. "
                + "Losing or fleeing from a battle lowers it. Each ship "
                + "carries its own reputation. Stronger ships count for more, and your flagship counts %s as much as "
                + "another ship of its strength.", opad, h,
                Misc.getRoundedValueMaxOneAfterDecimal(FleetReputation.setting("flagshipWeight")) + " times");

        info.addSectionHeading("Ships", Alignment.MID, opad);
        if (ships.isEmpty()) {
            info.addPara("No combat ships in the fleet.", opad);
            return;
        }
        Collections.sort(ships, new Comparator<FleetMemberAPI>() {
            public int compare(FleetMemberAPI a, FleetMemberAPI b) {
                if (a.isFlagship() != b.isFlagship()) return a.isFlagship() ? -1 : 1;
                return Float.compare(FleetReputation.ofShip(b), FleetReputation.ofShip(a));
            }
        });
        for (FleetMemberAPI member : ships) {
            String name = member.getShipName() + ", " + member.getHullSpec().getHullNameWithDashClass();
            if (member.isFlagship()) name += " (flagship)";
            // The name goes in as a parameter because ship names may contain a percent sign.
            info.addPara("%s: %s", 3f, new Color[] { Misc.getTextColor(), h },
                    name, FleetReputation.format(FleetReputation.ofShip(member)));
        }
    }
}
