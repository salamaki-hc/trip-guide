package com.salamaki.tripguide;

import javax.annotation.Nullable;
import lombok.Getter;
import net.runelite.api.coords.WorldPoint;

/** Which stop of a trip the player is on. */
@Getter
class TripProgress
{
	private final Trip trip;
	/** One past the last stop once the trip is finished. */
	private int index;

	/** Starts at a stop. An index outside the trip becomes its nearest stop. */
	TripProgress(Trip trip, int index)
	{
		this.trip = trip;
		this.index = Math.max(0, Math.min(index, trip.getStops().size() - 1));
	}

	boolean isFinished()
	{
		return index >= trip.getStops().size();
	}

	/** The stop to go to, or null once finished. */
	@Nullable
	TripStop current()
	{
		return isFinished() ? null : trip.getStops().get(index);
	}

	void next()
	{
		if (!isFinished())
		{
			index++;
		}
	}

	void back()
	{
		if (index > 0)
		{
			index--;
		}
	}

	/** Moves on, by one stop at most, if this stop only needs the player to get there. Returns whether it did. */
	boolean arrivedAt(WorldPoint player)
	{
		TripStop stop = current();
		// The distance to another plane is Integer.MAX_VALUE, which even the largest radius must not match.
		if (stop == null || !stop.isAdvanceOnArrival() || player.getPlane() != stop.getPoint().getPlane()
			|| player.distanceTo(stop.getPoint()) > stop.getRadius())
		{
			return false;
		}
		next();
		return true;
	}
}
