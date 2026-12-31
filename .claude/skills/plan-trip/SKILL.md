---
name: plan-trip
description: Use when planning an OSRS trip or route with two or more stops (STASH units, diary tasks, quest item runs, clue prep, shop runs), when the user asks to be guided or navigated somewhere in game, or when a Trip Guide trip file needs to be written, changed, fixed or removed, including when a trip shows an error or does not move on.
---

# Plan a trip for Trip Guide

Trip Guide is a RuneLite plugin that leads the player through a trip stop by stop. It reads trip files, draws the way to each stop with the Shortest Path plugin, and shows how to get there and what to do. A session plans the trip and hands it over. The player presses the buttons.

Trips are saved in `~/.runelite/trip-guide/trips/`, one trip per `.json` file.

## Steps

1. **Check the account** if the trip depends on levels, quests, teleports or items (`AGENTS.md` in the OSRS hub folder says how). Do not plan a teleport or shortcut the player cannot use.
2. **Order the stops** to keep walking and banking low. Say which stop the trip starts from and which items it needs in total.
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
    {"name": "Al Kharid glider", "point": [3282, 3212, 0], "travel": "Ring of dueling: Emir's Arena, run south-west", "advance": "arrive"},
    {"name": "White Wolf Mountain glider", "point": [2849, 3496, 0], "travel": "Glider to Sindarpos", "todo": "Build (2 teak planks, 10 nails). Put in mithril platelegs, ring of life, rune axe."}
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
| stop `travel` | no | how to get there: the teleport first, then the direction to walk |
| stop `todo` | no | what to do there, with items and amounts |
| stop `advance` | no | `manual` (default) or `arrive`, see below |
| stop `radius` | no | tiles that count as arrived, a whole number, default 5 |

Keep `travel` and `todo` to a sentence or two each. They are read in a small box in the game.

## `manual` or `arrive`

| The stop is | Use |
|---|---|
| a place with something to do (build, buy, talk, bank) | `manual`: the player presses Next when done |
| only on the way (a glider, fairy ring, boat, shortcut) | `arrive`: moves on by itself |
| at sea, on a Sailing boat | `manual`: `arrive` does not trigger there |

Shortest Path picks its own route and may ignore the teleport in `travel`. That is fine: it works out the way again from where the player lands. When the route must go through a specific transport, make that transport its own `arrive` stop, and put how to use it in the **next** stop's `travel`, because the box has already moved on by then.

## How it behaves

- Next on the last stop ends the trip. Back goes one stop back. Stop ends it.
- One trip is active at a time, and starting another replaces it. The active trip and stop are saved per account, and come back after a relog or restart.
- Every button except Reload needs the player to be logged in.
- **Copy** on a trip puts its JSON on the clipboard, to share it or to send it back for changes.
- After replacing the active trip, or editing its file and pressing Reload, it keeps the stop number and uses the new version. Adding or removing stops before the current one therefore moves the player to a different stop, so say so.
- Deleting a file removes the trip from the list after Reload. An active trip stays in memory until it is stopped.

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
