# Adaptive Fleet Strength Rating

A Starsector mod (0.98.5a-RC9). Your fleet's strength rating adapts to the battles you win, so you don't have to fight the same battle 50 times.

## What it does

- Each combat ship has a reputation, starting at x1.00. Winning a hard battle yourself raises it by up to 0.05.
- Losing a battle costs up to 0.25: the full amount if your reputation covered that enemy, less the stronger the enemy was. Fleeing costs 0.1. Reputation never drops below x1.00.
- Fleeing means disengaging from the encounter menu, being pursued, or retreating from combat without losing a ship.
- Ship strength starts from the game's own rating, which includes officers and combat readiness. Each S-mod adds 10% and each D-mod removes 6.7%, for both fleets.
- From x1.25, enemy commanders who know who you are recognize your fleet over the comm link. Each major faction has its own lines, and you can demand they stand down or ask what they have heard. Talking changes nothing in the battle.
- **Fleet Reputation** is the average over your combat ships, weighted by ship strength. Your flagship counts double. You can see it on the intel screen in the "Fleet" tab, shared with the Fleet Conversations mod if you use it.
- Fleet Reputation multiplies your fleet's strength in auto-resolve.
- When a hostile fleet stands and fights, the encounter menu now also has "Order your second-in-command to handle it". It is available once your strength times your reputation is at least 1.5 times the enemy's strength. Until then it is greyed out, and its tooltip shows the reputation you need.

Easy wins and auto-resolved battles don't change reputation. Civilian ships don't count. Stations and battles already in progress between other fleets can't be auto-resolved this way.

This uses the game's own auto-resolve, which never damages your ships. They still lose combat readiness.

## Install

Put this folder in Starsector's `mods` folder and enable the mod in the launcher. It can be added to a running save. The save holds none of the mod's classes, so it can also be removed again.

## Settings

With [LunaLib](https://github.com/Lukas22041/LunaLib) enabled, you can change the victory, fleeing, defeat, S-mod and D-mod values in its settings menu. LunaLib is optional.

All other numbers are in `data/config/settings.json`, with a comment on each.

## Build

`build.ps1` compiles the mod, runs the tests and writes `jars/FleetReputation.jar`. It needs a JDK, version 17 or newer. Use `-Game <path>` if the game is somewhere else, and `-LunaLib <path>` if LunaLib is not in its `mods` folder.
