# Trip Guide

Guides you through planned trips stop by stop. A trip is a file with an ordered list of stops. For each stop the plugin shows how to get there and what to do, and draws the way with the [Shortest Path](https://github.com/Skretzo/shortest-path) plugin.

Install Shortest Path from the Plugin Hub as well. Without it you still get the notes, but no path.

## Use

1. Copy a trip someone shared, or one you wrote in the format below.
2. Open the panel from the sidebar and press **Paste trip**. If you already have a trip with that name, it asks before replacing it.
3. Log in and press **Start** on a trip.
4. Press **Next** when you are done at a stop. You can also set a hotkey for it in the plugin's settings.

**Back** returns to the previous stop, and **Stop** ends the trip. Next on the last stop ends it too. The active trip and its stop are saved per account, so you can log out or restart the client and carry on.

**Copy** puts a trip on the clipboard, so you can share it. **Delete** removes its file, after asking. If you are following that trip, it ends.

Trips are saved in `.runelite/trip-guide/trips/`, one `.json` file each. You can also add or edit files there yourself, and press **Reload** to read them again.

A file with a mistake is listed in the panel with the reason, and the other trips still work. If you edit the active trip's file, Reload picks up the changes.

## Trip files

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
| `setup` | no | name of the Inventory Setup to load first. It is only shown, not loaded |
| `stops` | yes | at least one |
| stop `name`, `point` | yes | `point` is `[x, y, plane]`, three whole numbers, plane 0 to 3 |
| stop `travel`, `todo` | no | how to get there, what to do there |
| stop `advance` | no | `manual` (default): you press Next. `arrive`: moves on by itself once you are there |
| stop `radius` | no | how many tiles away counts as arrived, default 5, at least 0 |

## Good to know

- Shortest Path picks its own route, which may not use the teleport in the notes. Take the teleport anyway: Shortest Path works out the way again from where you land.
- Make stops only for places where you do something. Shortest Path finds the transports on the way. If you want a route to go through a specific one anyway, add an `arrive` stop at it.
- The plugin only shows information. It never clicks or types for you.
