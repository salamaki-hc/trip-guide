package com.salamaki.tripguide;

import lombok.Value;
import net.runelite.api.coords.WorldPoint;

/** One place on a trip, and what to do there. */
@Value
class TripStop
{
	String name;
	WorldPoint point;
	/** How to get there, or empty. */
	String travel;
	/** What to do there, or empty. */
	String todo;
	/** Whether getting there is enough to move on to the next stop. */
	boolean advanceOnArrival;
	/** How many tiles away counts as arrived. */
	int radius;
}
