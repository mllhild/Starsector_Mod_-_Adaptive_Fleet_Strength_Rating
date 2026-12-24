package mllhild.fleetreputation;

import com.fs.starfarer.api.BaseModPlugin;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.comm.IntelManagerAPI;

/** Registers everything as transient, so saves hold no classes from this mod and it can be removed at any time. */
public class FleetReputationModPlugin extends BaseModPlugin {

    private FleetReputationIntel intel;

    @Override
    public void onGameLoad(boolean newGame) {
        EncounterScript script = new EncounterScript();
        Global.getSector().addTransientScript(script);
        Global.getSector().addTransientListener(script);
        Global.getSector().getListenerManager().addListener(script, true);

        intel = new FleetReputationIntel();
        showIntel();
    }

    @Override
    public void beforeGameSave() {
        if (intel != null) Global.getSector().getIntelManager().removeIntel(intel);
    }

    @Override
    public void afterGameSave() {
        showIntel();
    }

    @Override
    public void onGameSaveFailed() {
        showIntel();
    }

    private void showIntel() {
        IntelManagerAPI manager = Global.getSector().getIntelManager();
        if (intel != null && !manager.hasIntel(intel)) manager.addIntel(intel, true);
    }
}
