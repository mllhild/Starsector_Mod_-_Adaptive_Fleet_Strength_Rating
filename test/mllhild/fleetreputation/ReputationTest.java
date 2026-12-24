package mllhild.fleetreputation;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.BattleAPI;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.OptionPanelAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.TextPanelAPI;
import com.fs.starfarer.api.campaign.ai.CampaignFleetAIAPI;
import com.fs.starfarer.api.combat.EngagementResultAPI;
import com.fs.starfarer.api.campaign.EngagementResultForFleetAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetGoal;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.BattleAutoresolverPluginImpl.FleetAutoresolveData;
import com.fs.starfarer.api.impl.campaign.BattleAutoresolverPluginImpl.FleetMemberAutoresolveData;
import com.fs.starfarer.api.impl.campaign.FleetEncounterContext;
import com.fs.starfarer.api.impl.campaign.FleetInteractionDialogPluginImpl;
import com.fs.starfarer.api.impl.campaign.FleetInteractionDialogPluginImpl.OptionId;

/** Runs the mod against the game's real classes, with stand-ins for the parts only the running game provides. */
public class ReputationTest {

    // ---- stand-ins: an interface whose methods return the given values, or 0/false/null/an empty list
    static Object stub(Class<?> type, Object... namesAndValues) {
        final Map<String, Object> values = new HashMap<String, Object>();
        for (int i = 0; i < namesAndValues.length; i += 2) values.put((String) namesAndValues[i], namesAndValues[i + 1]);
        return Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] { type }, new InvocationHandler() {
            public Object invoke(Object self, Method m, Object[] args) throws Throwable {
                String n = m.getName();
                if (n.equals("equals")) return self == args[0];
                if (n.equals("hashCode")) return System.identityHashCode(self);
                if (n.equals("toString")) return "stub";
                Object v = values.get(n);
                if (v instanceof Call) return ((Call) v).call(args);
                if (v != null) return v;
                Class<?> r = m.getReturnType();
                if (r == boolean.class) return false;
                if (r == float.class) return 0f;
                if (r == int.class) return 0;
                if (r == long.class) return 0L;
                if (java.util.Collection.class.isAssignableFrom(r) && r.isAssignableFrom(ArrayList.class)) return new ArrayList<Object>();
                return null;
            }
        });
    }

    interface Call { Object call(Object[] args); }

    static FleetMemberAPI ship(String id, float strength, boolean flagship, boolean civilian, boolean ally) {
        return (FleetMemberAPI) stub(FleetMemberAPI.class, "getId", id, "getMemberStrength", strength,
                "isFlagship", flagship, "isCivilian", civilian, "isAlly", ally, "canBeDeployedForCombat", true,
                "getVariant", stub(ShipVariantAPI.class));
    }

    static CampaignFleetAPI fleet(List<FleetMemberAPI> ships, boolean hostile) {
        return (CampaignFleetAPI) stub(CampaignFleetAPI.class,
                "getFleetData", stub(FleetDataAPI.class, "getMembersListCopy", ships),
                "getAI", stub(CampaignFleetAIAPI.class, "isHostileTo", hostile));
    }

    static CampaignFleetAPI playerFleet;
    static InteractionDialogAPI dialog;
    static final Map<String, Object> saved = new HashMap<String, Object>();
    static final Map<Object, Boolean> shownOptions = new HashMap<Object, Boolean>();
    static final List<String> messages = new ArrayList<String>();
    static int passed;

    static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
        passed++;
        System.out.println("ok: " + what);
    }

    static void near(float expected, float actual, String what) {
        check(Math.abs(expected - actual) < 0.001f, what + " (" + actual + ")");
    }

    static void setUpGame() {
        final Map<String, Float> settings = new HashMap<String, Float>();
        settings.put("fleetReputation_requiredAdvantage", 1.5f);
        settings.put("fleetReputation_provenMargin", 1.2f);
        settings.put("fleetReputation_gainPerWin", 0.5f);
        settings.put("fleetReputation_flagshipWeight", 2f);
        settings.put("fleetReputation_max", 5f);
        Global.setSettings((SettingsAPI) stub(SettingsAPI.class,
                "getFloat", (Call) a -> settings.getOrDefault(a[0], 0f),
                "getColor", java.awt.Color.WHITE));
        Global.setFactory((com.fs.starfarer.api.FactoryAPI) stub(com.fs.starfarer.api.FactoryAPI.class));
        Global.setSector((SectorAPI) stub(SectorAPI.class,
                "getPersistentData", saved,
                "isPaused", true,
                "getPlayerFleet", (Call) a -> playerFleet,
                "getCampaignUI", stub(CampaignUIAPI.class, "getCurrentInteractionDialog", (Call) a -> dialog)));
    }

    /** Opens an encounter with the given sides; the menu starts out with "Move in to engage", as in the game. */
    static BattleAPI encounter(List<FleetMemberAPI> own, List<FleetMemberAPI> enemies, boolean hostile, boolean station) {
        playerFleet = fleet(own, false);
        CampaignFleetAPI enemy = fleet(enemies, hostile);
        BattleAPI battle = (BattleAPI) stub(BattleAPI.class, "isPlayerInvolved", true,
                "getPlayerCombined", playerFleet, "getNonPlayerCombined", enemy, "isStationInvolved", station);
        final FleetEncounterContext encounter = new FleetEncounterContext();
        encounter.setBattle(battle);
        openMenu();
        dialog = (InteractionDialogAPI) stub(InteractionDialogAPI.class,
                "getPlugin", new FleetInteractionDialogPluginImpl() {
                    @Override
                    public Object getContext() {
                        return encounter;
                    }
                },
                "getOptionPanel", stub(OptionPanelAPI.class,
                        "hasOption", (Call) a -> shownOptions.containsKey(a[0]),
                        "addOption", (Call) a -> shownOptions.put(a[1], true),
                        "setEnabled", (Call) a -> shownOptions.put(a[0], (Boolean) a[1])),
                "getTextPanel", stub(TextPanelAPI.class, "addPara", (Call) a -> messages.add((String) a[0]) ? null : null));
        return battle;
    }

    static void openMenu() {
        shownOptions.clear();
        shownOptions.put(OptionId.ENGAGE, true);
    }

    static boolean offered() {
        return Boolean.TRUE.equals(shownOptions.get(OptionId.AUTORESOLVE_PURSUE));
    }

    static EngagementResultAPI result(BattleAPI battle, boolean won, FleetGoal goal) {
        return (EngagementResultAPI) stub(EngagementResultAPI.class, "getBattle", battle, "didPlayerWin", won,
                "getWinnerResult", stub(EngagementResultForFleetAPI.class, "getGoal", goal));
    }

    static List<FleetMemberAPI> list(FleetMemberAPI... ships) {
        return new ArrayList<FleetMemberAPI>(java.util.Arrays.asList(ships));
    }

    public static void main(String[] args) {
        setUpGame();
        EncounterScript script = new EncounterScript();

        // The case the mod was asked for: a frigate and two cargo ships against the same small frigate fleet.
        FleetMemberAPI frigate = ship("frigate", 10f, true, false, false);
        List<FleetMemberAPI> own = list(frigate, ship("cargo1", 3f, false, true, false), ship("cargo2", 3f, false, true, false));
        List<FleetMemberAPI> pirates = list(ship("p1", 7f, false, false, false), ship("p2", 7f, false, false, false));
        int fights = 0;
        while (true) {
            BattleAPI battle = encounter(own, pirates, true, false);
            script.advance(0f);
            if (offered()) break;
            check(shownOptions.containsKey(OptionId.AUTORESOLVE_PURSUE), "unproven fleet sees the option greyed out");
            script.reportPlayerEngagement(result(battle, true, FleetGoal.ATTACK));
            if (++fights > 10) break;
        }
        check(fights >= 1 && fights <= 3, "same fight can be auto-resolved after " + fights + " manual wins");
        check(!messages.isEmpty(), "the player is told that reputation rose");

        float reputation = FleetReputation.ofPlayerFleet();
        encounter(own, list(ship("big", 60f, false, false, false)), true, false);
        script.advance(0f);
        check(!offered(), "a far stronger fleet still has to be fought manually");
        encounter(own, pirates, false, false);
        script.advance(0f);
        check(!shownOptions.containsKey(OptionId.AUTORESOLVE_PURSUE), "not offered against non-hostile fleets");
        encounter(own, pirates, true, true);
        script.advance(0f);
        check(!shownOptions.containsKey(OptionId.AUTORESOLVE_PURSUE), "not offered against stations");

        // What must not raise reputation.
        List<FleetMemberAPI> strong = list(ship("s1", 25f, false, false, false));
        BattleAPI battle = encounter(own, strong, true, false);
        script.advance(0f);
        script.reportPlayerEngagement(result(battle, false, FleetGoal.ATTACK));
        near(reputation, FleetReputation.ofPlayerFleet(), "a defeat leaves reputation alone");
        battle = encounter(own, strong, true, false);
        script.advance(0f);
        script.reportPlayerEngagement(result(battle, true, FleetGoal.ESCAPE));
        near(reputation, FleetReputation.ofPlayerFleet(), "escaping is not a win");
        battle = encounter(own, list(ship("weak", 1f, false, false, false)), true, false);
        script.advance(0f);
        script.reportPlayerEngagement(result(battle, true, FleetGoal.ATTACK));
        near(reputation, FleetReputation.ofPlayerFleet(), "an easy win leaves reputation alone");

        // Auto-resolving uses reputation as strength, and earns none.
        battle = encounter(own, strong, true, false);
        script.advance(0f);
        FleetAutoresolveData data = new FleetAutoresolveData();
        FleetMemberAutoresolveData shipData = new FleetMemberAutoresolveData();
        shipData.member = frigate;
        shipData.strength = 10f;
        shipData.combatReady = true;
        data.members.add(shipData);
        data.fightingStrength = 80f;
        script.modifyDataForFleet(data);
        near(80f * reputation, data.fightingStrength, "auto-resolve strength is multiplied by reputation");
        script.reportPlayerEngagement(result(battle, true, FleetGoal.ATTACK));
        near(reputation, FleetReputation.ofPlayerFleet(), "auto-resolved wins earn no reputation");
        data.members.clear();
        shipData.member = strong.get(0);
        data.members.add(shipData);
        data.fightingStrength = 80f;
        script.modifyDataForFleet(data);
        near(80f, data.fightingStrength, "other fleets' auto-resolve is untouched");
        script.advance(0f);

        // One credit per battle, even over several engagements.
        battle = encounter(own, strong, true, false);
        script.advance(0f);
        script.reportPlayerEngagement(result(battle, true, FleetGoal.ATTACK));
        float once = FleetReputation.ofPlayerFleet();
        check(once > reputation, "beating a superior fleet raises reputation");
        openMenu();
        script.advance(0f);
        script.reportPlayerEngagement(result(battle, true, FleetGoal.ATTACK));
        near(once, FleetReputation.ofPlayerFleet(), "a second engagement in the same battle gives no extra credit");

        // Weighting: flagship at rep r, equal new ship at 1, flagship counted twice.
        List<FleetMemberAPI> pair = list(frigate, ship("new", 10f, false, false, false));
        near((2f * once + 1f) / 3f, FleetReputation.ofFleet(pair), "the flagship counts double");
        near(once, FleetReputation.ofFleet(own), "cargo ships do not dilute reputation");
        for (int i = 0; i < 50; i++) FleetReputation.recordWin(BattleRating.of(encounter(own, list(ship("x", 900f, false, false, false)), true, false), true));
        check(FleetReputation.ofPlayerFleet() <= 5f, "reputation is capped");

        System.out.println(passed + " checks passed");
    }
}
