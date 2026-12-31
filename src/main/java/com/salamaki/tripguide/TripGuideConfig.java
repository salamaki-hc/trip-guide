package com.salamaki.tripguide;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.Keybind;

@ConfigGroup(TripGuideConfig.GROUP)
public interface TripGuideConfig extends Config
{
	String GROUP = "tripguide";
	/** The active trip and stop, saved per RuneScape profile. */
	String ACTIVE = "active";

	@ConfigItem(
		keyName = "nextHotkey",
		name = "Next stop",
		description = "Moves on to the next stop, like the Next button in the panel",
		position = 1
	)
	default Keybind nextHotkey()
	{
		return Keybind.NOT_SET;
	}

	@ConfigItem(
		keyName = "showOverlay",
		name = "Show the current stop",
		description = "Shows where to go and what to do there in a box in the game",
		position = 2
	)
	default boolean showOverlay()
	{
		return true;
	}
}
