package com.salamaki.tripguide;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.eventbus.EventBus;
import org.junit.Before;
import org.junit.Test;

public class TripSessionTest
{
	private static class MemoryStore implements TripSession.Store
	{
		private String value;

		@Override
		public String load()
		{
			return value;
		}

		@Override
		public void save(String value)
		{
			this.value = value;
		}
	}

	private static final TripStop ONE = stop(1, false);
	private static final TripStop TWO = stop(2, false);
	private static final TripStop THREE = stop(3, false);
	private static final Trip TRIP = trip("a.json", ONE, TWO, THREE);

	private final MemoryStore store = new MemoryStore();
	private final ShortestPathClientTest.Listener listener = new ShortestPathClientTest.Listener();
	private TripSession session;

	@Before
	public void setUp()
	{
		EventBus bus = new EventBus();
		bus.register(listener);
		session = new TripSession(new ShortestPathClient(bus), store);
		session.setTrips(result(TRIP));
	}

	private static TripStop stop(int number, boolean arrive)
	{
		return new TripStop("Stop " + number, new WorldPoint(3000 + number * 100, 3000, 0), "", "", arrive, 5);
	}

	private static Trip trip(String fileName, TripStop... stops)
	{
		return new Trip(fileName, "A", "", Arrays.asList(stops));
	}

	private static TripLoader.Result result(Trip... trips)
	{
		return new TripLoader.Result(Arrays.asList(trips), Collections.emptyMap());
	}

	private List<String> messages()
	{
		return listener.seen.stream().map(message -> message.getName()).collect(Collectors.toList());
	}

	private Object lastTarget()
	{
		return listener.seen.get(listener.seen.size() - 1).getData().get("target");
	}

	@Test
	public void startSendsFirstStopAndSaves()
	{
		session.start(TRIP);

		assertEquals(Collections.singletonList("path"), messages());
		assertEquals(ONE.getPoint(), lastTarget());
		assertEquals("0:a.json", store.value);
	}

	@Test
	public void nextAndBackSendAndSaveTheirStop()
	{
		session.start(TRIP);

		session.next();
		assertEquals(TWO.getPoint(), lastTarget());
		assertEquals("1:a.json", store.value);

		session.back();
		assertEquals(ONE.getPoint(), lastTarget());
		assertEquals("0:a.json", store.value);
	}

	@Test
	public void nextOnLastStopClears()
	{
		store.value = "2:a.json";
		session.resume();

		session.next();

		assertEquals(Arrays.asList("path", "clear"), messages());
		assertNull(session.getActive());
		assertNull(store.value);
	}

	@Test
	public void arrivingMovesOnAndFinishes()
	{
		Trip trip = trip("b.json", stop(1, true), stop(2, true));
		session.start(trip);

		session.onPosition(new WorldPoint(1, 1, 0));
		assertEquals("0:b.json", store.value);

		session.onPosition(trip.getStops().get(0).getPoint());
		assertEquals("1:b.json", store.value);
		assertEquals(trip.getStops().get(1).getPoint(), lastTarget());

		session.onPosition(trip.getStops().get(1).getPoint());
		assertNull(session.getActive());
		assertNull(store.value);
		assertEquals(Arrays.asList("path", "path", "clear"), messages());
	}

	@Test
	public void startReplacesTheActiveTrip()
	{
		Trip other = trip("b.json", THREE);
		session.start(TRIP);

		session.start(other);

		assertSame(other, session.getActive().getTrip());
		assertEquals("0:b.json", store.value);
		assertEquals(THREE.getPoint(), lastTarget());
	}

	@Test
	public void stopThenStartSendsPathAgain()
	{
		session.start(TRIP);
		session.stop();
		assertNull(store.value);
		session.start(TRIP);

		assertEquals(Arrays.asList("path", "clear", "path"), messages());
	}

	@Test
	public void resumeRestoresTheStop()
	{
		store.value = "1:a.json";

		session.resume();

		assertEquals(1, session.getActive().getIndex());
		assertEquals(TWO.getPoint(), lastTarget());
	}

	@Test
	public void resumeWithDeletedFileDoesNothing()
	{
		for (String saved : new String[]{"1:gone.json", "x", "", ":", "1", "y:a.json"})
		{
			store.value = saved;

			session.resume();

			assertNull(saved, session.getActive());
			assertEquals(saved, new ArrayList<>(), messages());
		}
	}

	@Test
	public void suspendKeepsTheSavedStop()
	{
		session.start(TRIP);
		session.next();

		session.suspend();
		assertNull(session.getActive());
		assertEquals("1:a.json", store.value);

		session.resume();
		assertEquals(1, session.getActive().getIndex());
		assertEquals(Arrays.asList("path", "path", "clear", "path"), messages());
	}

	@Test
	public void reloadUpdatesTheActiveTrip()
	{
		session.start(TRIP);
		session.next();
		session.next();
		TripStop moved = stop(9, false);
		Trip shorter = trip("a.json", ONE, moved);

		session.setTrips(result(shorter));
		session.resume();

		assertSame(shorter, session.getActive().getTrip());
		assertEquals(1, session.getActive().getIndex());
		assertEquals(moved.getPoint(), lastTarget());
		assertEquals("1:a.json", store.value);
	}

	@Test
	public void reloadKeepsActiveTripWhenItsFileIsBrokenOrGone()
	{
		session.start(TRIP);

		session.setTrips(new TripLoader.Result(Collections.emptyList(), Collections.singletonMap("a.json", "broken")));
		session.resume();
		assertSame(TRIP, session.getActive().getTrip());

		session.setTrips(result());
		session.resume();
		assertSame(TRIP, session.getActive().getTrip());
		assertEquals(Collections.singletonList("path"), messages());
	}

	@Test
	public void forgettingTheActiveTripsFileEndsIt()
	{
		session.start(TRIP);

		session.forget("other.json");
		assertNotNull(session.getActive());

		session.forget("a.json");
		assertNull(session.getActive());
		assertNull(store.value);
		assertEquals(Arrays.asList("path", "clear"), messages());
	}

	@Test
	public void idleSessionSendsNothing()
	{
		session.stop();
		session.suspend();
		session.next();
		session.back();
		session.onPosition(ONE.getPoint());
		session.resume();

		assertNotNull(session.getTrips());
		assertEquals(new ArrayList<>(), messages());
	}
}
