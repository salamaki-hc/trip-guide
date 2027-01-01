---
name: plan-trip
description: Use when planning an OSRS trip or route with two or more stops (STASH units, diary tasks, quest item runs, clue prep, shop runs), when the user asks to be guided or navigated somewhere in game, or when a Trip Guide trip file needs to be written, changed, fixed or removed, including when a trip shows an error or does not move on.
---

# Plan a trip for Trip Guide

Trip Guide is a RuneLite plugin that leads the player through a trip stop by stop. It reads trip files, draws the way to each stop with the Shortest Path plugin, and shows how to get there and what to do. A session plans the trip and hands it over. The player presses the buttons.

Trips are saved in `~/.runelite/trip-guide/trips/`, one trip per `.json` file.

## Steps

1. **Check the account** if the trip depends on levels, quests, teleports or items (`AGENTS.md` in the OSRS hub folder says how). Do not plan a teleport or shortcut the player cannot use.
2. **List only the places where the player does something**, and order them to keep walking and banking low. Never add a stop for a spirit tree, fairy ring, glider, boat or teleport spot on the way: see "Only real destinations are stops". Say which stop the trip starts from and which items it needs in total.
3. **Look up every coordinate** on the OSRS wiki or in a plugin's data. Never use one from memory. The raw wiki page has it in its `{{Map}}` or location template:
   ```
   curl -s "https://oldschool.runescape.wiki/w/Varrock_west_bank?action=raw" | grep -i map
   ```
   The point must be where the player ends up standing or the thing they use, on the right plane. An area page such as "Varrock Square" gives its centre, which may not be the spot you mean.
4. **Write the trip** in the format below. Look at the names already in the trips folder first: pasting a trip with the same name offers to replace the old one, so only reuse a name to update that trip.
5. **Check it** with `python3 -m json.tool` on a scratch copy, then go through the field table below.
6. **Hand it over** in this order:
   - the Inventory Setups import JSON, if the trip needs items, with the same name as `setup`
   - the trip JSON in its own code block, with nothing else in the block
   - what to press: copy it, **Paste trip** in the Trip Guide panel, then **Start** while logged in

If the user asks for the file to be written instead, save it as `~/.runelite/trip-guide/trips/<short-name>.json` without overwriting another trip, and tell them to press **Reload**.

## Format

```json
{
  "version": 1,
  "name": "STASH trip 1",
  "setup": "STASH trip 1",
  "stops": [
    {"name": "Aris' tent, Varrock Square", "point": [3206, 3422, 0], "travel": "Varrock Teleport (city centre)", "todo": "Build (2 planks, 10 nails). Put in gold ring, gold necklace."},
    {"name": "White Wolf Mountain glider", "point": [2849, 3496, 0], "travel": "Ring of dueling: Emir's Arena, run south-west to the Al Kharid glider, fly to Sindarpos", "todo": "Build (2 teak planks, 10 nails). Put in mithril platelegs, ring of life, rune axe."}
  ]
}
```

| Field | Required | Meaning |
|---|---|---|
| `version` | yes | must be 1 |
| `name` | yes | shown in the panel and overlay |
| `setup` | no | name of the Inventory Setup to load first. Only shown at stop 1, never loaded |
| `stops` | yes | at least one |
| stop `name` | yes | the exact place, not just the area |
| stop `point` | yes | `[x, y, plane]`, three whole numbers, plane 0 to 3 |
| stop `travel` | no | the whole way there from the previous stop: teleport, transports with their code or destination, then the direction to walk |
| stop `todo` | no | what to do there, with items and amounts |
| stop `advance` | no | `manual` (default) or `arrive`, see below |
| stop `radius` | no | tiles that count as arrived, a whole number, default 5 |

Keep `travel` and `todo` to a sentence or two each. They are read in a small box in the game.

## Only real destinations are stops

A stop is a place where the player does something: build, buy, talk, bank, pick up. Point straight at it, however far away it is. Shortest Path knows the spirit trees, fairy rings, gliders, boats, teleports and shortcuts, and finds the best way from wherever the player is. A stop at a transport forces a route that may be slower.

| Going from Varrock to Rometti in the Grand Tree | |
|---|---|
| Wrong | stop "Spirit tree, Grand Exchange" (`arrive`), then stop "Rometti's Fine Fashions" |
| Right | one stop "Rometti's Fine Fashions", with `travel`: "Spirit tree to Gnome Stronghold, north-east into the Grand Tree, climb one floor" |

`travel` is a suggestion. Shortest Path may draw another way, and the player can follow either: it works out the way again from where they land. Items the way needs (Dramen staff, teleport runes, boat fare) still belong in the setup.

Add a stop on the way only when Shortest Path cannot do that part itself:

- its data lacks the transport or passage. Check, do not assume: `https://raw.githubusercontent.com/Skretzo/shortest-path/master/src/main/resources/transports/` has one `.tsv` per kind, such as `spirit_trees.tsv`, `fairy_rings.tsv`, `gnome_gliders.tsv` and `ships.tsv`, and `transports.tsv` for ladders, doors and caves
- the user asked to go that way
- the user reported that the drawn route is wrong or unusable there

Make that stop `arrive`, tell the user why it is there, and put how to use the transport in the **next** stop's `travel`, because the box has already moved on by then.

## `manual` or `arrive`

Use `manual`, the default, for every real destination: the player presses Next when done. `arrive` moves on by itself, and is only for the exceptions above. It does not trigger on a Sailing boat, so a stop at sea is always `manual`.

## How it behaves

- Next on the last stop ends the trip. Back goes one stop back. Stop ends it.
- One trip is active at a time, and starting another replaces it. The active trip and stop are saved per account, and come back after a relog or restart.
- Start, Next, Back and Stop need the player to be logged in. The other buttons do not.
- **Copy** on a trip puts its JSON on the clipboard, to share it or to send it back for changes.
- After replacing the active trip, or editing its file and pressing Reload, it keeps the stop number and uses the new version. Adding or removing stops before the current one therefore moves the player to a different stop, so say so.
- **Delete** on a trip, or on a file with errors, removes its file after asking, and ends the trip if it is active. Leave deleting finished trips to the player.
- Deleting a file by hand removes the trip from the list after Reload. An active trip stays in memory until it is stopped.

## When something is wrong

| Symptom | Cause |
|---|---|
| The file is under "Files with errors" | The reason is next to it. `Stop 2: ...` counts from 1. "Not valid JSON" can also mean a wrong type, such as text in `radius` |
| Paste trip shows an error | Nothing was saved. The reason is the same kind as above. "Expected BEGIN_OBJECT" or "Expected a string" often means the Inventory Setups JSON was still on the clipboard |
| The trip is not listed | Reload was not pressed, the name does not end in `.json`, or the file is in the wrong folder |
| Notes show but no path | Shortest Path is off, or the player is already at the stop: it removes the path on arrival |
| An `arrive` stop does not move on | Wrong plane, `radius` too small, or the player is on a boat |
| The plugin is not in the sidebar | It is not on the Plugin Hub. Start the client with `osrs`, which builds it from source |

Never control the game client. The user starts trips and checks them in game.
