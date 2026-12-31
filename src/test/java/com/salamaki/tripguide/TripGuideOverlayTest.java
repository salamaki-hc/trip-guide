package com.salamaki.tripguide;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;
import net.runelite.api.coords.WorldPoint;
import org.junit.Test;

public class TripGuideOverlayTest
{
	private static final WorldPoint HERE = new WorldPoint(3200, 3200, 0);
	private static final TripStop FULL = new TripStop("Tent", HERE, "Teleport", "Build it", false, 5);
	private static final TripStop BARE = new TripStop("Glider", HERE, "", "", true, 5);

	@Test
	public void theFirstStopShowsTheSetup()
	{
		TripProgress progress = new TripProgress(new Trip("a.json", "A", "STASH", Arrays.asList(FULL, BARE)), 0);

		assertEquals(Arrays.asList("Setup: STASH", "Stop 1/2", "Tent", "Teleport", "Build it"),
			TripGuideOverlay.lines(progress));
	}

	@Test
	public void emptyLinesAreLeftOut()
	{
		assertEquals(Arrays.asList("Stop 2/2", "Glider"),
			TripGuideOverlay.lines(new TripProgress(new Trip("a.json", "A", "STASH", Arrays.asList(FULL, BARE)), 1)));
		assertEquals(Arrays.asList("Stop 1/1", "Glider"),
			TripGuideOverlay.lines(new TripProgress(new Trip("a.json", "A", "", Arrays.asList(BARE)), 0)));
	}
}
