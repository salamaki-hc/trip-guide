package com.salamaki.tripguide;

import java.util.Collections;
import javax.annotation.Nullable;
import lombok.Getter;
import net.runelite.api.coords.WorldPoint;

/** The loaded trips and the one being followed. Client thread only. */
class TripSession
{
	/** Remembers one value for the logged in account. */
	interface Store
	{
		@Nullable
		String load();

		/** Null removes the value. */
		void save(@Nullable String value);
	}

	private final ShortestPathClient path;
	private final Store store;

	@Getter
	private TripLoader.Result trips = new TripLoader.Result(Collections.emptyList(), Collections.emptyMap());
	/** Null when no trip is active. Never a finished trip. */
	@Getter
	@Nullable
	private TripProgress active;

	TripSession(ShortestPathClient path, Store store)
	{
		this.path = path;
		this.store = store;
	}

	/**
	 * Replaces the loaded trips. The active trip takes over its file's new version, or stays as it is
	 * when that file is broken or gone. Call {@link #resume()} afterwards to send a changed stop.
	 */
	void setTrips(TripLoader.Result trips)
	{
		this.trips = trips;
		Trip updated = active == null ? null : find(active.getTrip().getFileName());
		if (updated != null)
		{
			active = new TripProgress(updated, active.getIndex());
			save();
		}
	}

	void start(Trip trip)
	{
		active = new TripProgress(trip, 0);
		show();
	}

	void next()
	{
		if (active != null)
		{
			active.next();
			show();
		}
	}

	void back()
	{
		if (active != null)
		{
			active.back();
			show();
		}
	}

	void stop()
	{
		if (active != null)
		{
			store.save(null);
			suspend();
		}
	}

	/** Ends the active trip if it came from this file, for when the file is deleted. */
	void forget(String fileName)
	{
		if (active != null && active.getTrip().getFileName().equals(fileName))
		{
			stop();
		}
	}

	void onPosition(WorldPoint player)
	{
		if (active != null && active.arrivedAt(player))
		{
			show();
		}
	}

	/** Restores the saved trip if none is active, and sends the current stop if Shortest Path does not have it yet. */
	void resume()
	{
		if (active == null)
		{
			active = restore(store.load());
		}
		if (active != null)
		{
			path.pathTo(active.current().getPoint());
		}
	}

	/** Forgets the active trip but keeps it saved, so {@link #resume()} can bring it back. */
	void suspend()
	{
		if (active != null)
		{
			active = null;
			path.clear();
		}
	}

	/** Saves and sends the stop the active trip is on now, or ends the trip. */
	private void show()
	{
		if (active.isFinished())
		{
			stop();
			return;
		}
		save();
		path.pathTo(active.current().getPoint());
	}

	private void save()
	{
		store.save(active.getIndex() + ":" + active.getTrip().getFileName());
	}

	@Nullable
	private TripProgress restore(@Nullable String saved)
	{
		int colon = saved == null ? -1 : saved.indexOf(':');
		Trip trip = colon < 0 ? null : find(saved.substring(colon + 1));
		if (trip == null)
		{
			return null;
		}
		try
		{
			return new TripProgress(trip, Integer.parseInt(saved.substring(0, colon)));
		}
		catch (NumberFormatException e)
		{
			return null;
		}
	}

	@Nullable
	private Trip find(String fileName)
	{
		return trips.getTrips().stream()
			.filter(trip -> trip.getFileName().equals(fileName))
			.findFirst()
			.orElse(null);
	}
}
