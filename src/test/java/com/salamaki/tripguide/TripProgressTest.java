package com.salamaki.tripguide;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import net.runelite.api.coords.WorldPoint;
import org.junit.Test;

public class TripProgressTest
{
	private static final WorldPoint HERE = new WorldPoint(3200, 3200, 0);

	private static TripStop manual(String name)
	{
		return new TripStop(name, HERE, "", "", false, 5);
	}

	private static TripStop arrive(String name)
	{
		return new TripStop(name, HERE, "", "", true, 5);
	}

	private static Trip trip(TripStop... stops)
	{
		return new Trip("a.json", "A", "", Arrays.asList(stops));
	}

	@Test
	public void nextWalksThroughAndFinishes()
	{
		TripProgress progress = new TripProgress(trip(manual("1"), manual("2")), 0);
		assertEquals("1", progress.current().getName());

		progress.next();
		assertEquals("2", progress.current().getName());
		assertFalse(progress.isFinished());

		progress.next();
		assertTrue(progress.isFinished());
		assertNull(progress.current());

		int index = progress.getIndex();
		progress.next();
		assertTrue(progress.isFinished());
		assertEquals(index, progress.getIndex());
	}

	@Test
	public void backStopsAtFirst()
	{
		TripProgress progress = new TripProgress(trip(manual("1"), manual("2")), 1);

		progress.back();
		assertEquals(0, progress.getIndex());

		progress.back();
		assertEquals(0, progress.getIndex());
	}

	@Test
	public void arrivalAdvancesOnlyArriveStops()
	{
		TripProgress onManual = new TripProgress(trip(manual("1"), manual("2")), 0);
		assertFalse(onManual.arrivedAt(HERE));
		assertEquals(0, onManual.getIndex());

		TripProgress onArrive = new TripProgress(trip(arrive("1"), manual("2")), 0);
		assertTrue(onArrive.arrivedAt(HERE));
		assertEquals(1, onArrive.getIndex());
	}

	@Test
	public void arrivalUsesRadiusAndPlane()
	{
		TripProgress progress = new TripProgress(trip(arrive("1"), manual("2")), 0);

		assertFalse(progress.arrivedAt(new WorldPoint(3206, 3200, 0)));
		assertFalse(progress.arrivedAt(new WorldPoint(3200, 3200, 1)));
		assertTrue(progress.arrivedAt(new WorldPoint(3205, 3200, 0)));
	}

	@Test
	public void overlappingArriveStopsAdvanceOneAtATime()
	{
		TripProgress progress = new TripProgress(trip(arrive("1"), arrive("2")), 0);

		assertTrue(progress.arrivedAt(HERE));
		assertEquals("2", progress.current().getName());
		assertTrue(progress.arrivedAt(HERE));
		assertTrue(progress.isFinished());
		assertFalse(progress.arrivedAt(HERE));
	}

	@Test
	public void savedIndexIsClamped()
	{
		Trip trip = trip(manual("1"), manual("2"), manual("3"));

		assertEquals(2, new TripProgress(trip, 9).getIndex());
		assertEquals(0, new TripProgress(trip, -1).getIndex());
	}
}
