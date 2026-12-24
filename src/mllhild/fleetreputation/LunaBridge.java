package mllhild.fleetreputation;

import lunalib.lunaSettings.LunaSettings;

/** Reads the LunaLib settings menu. Only touch this class when LunaLib is enabled, or it fails to load. */
final class LunaBridge {

    private LunaBridge() {}

    /** Null if the menu has no such setting. */
    static Float get(String id) {
        return LunaSettings.getFloat("mllhild_fleetreputation", id);
    }
}
