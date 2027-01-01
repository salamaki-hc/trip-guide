package com.salamaki.tripguide;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.google.gson.Gson;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class TripLibraryTest
{
	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private Path trips;
	private TripLibrary library;

	@Before
	public void setUp()
	{
		// Not created yet, as on a first run.
		trips = folder.getRoot().toPath().resolve("trip-guide").resolve("trips");
		library = new TripLibrary(new TripLoader(new Gson()), trips);
	}

	private static String trip(String name, String stop)
	{
		return "{\"version\":1,\"name\":\"" + name + "\",\"stops\":[{\"name\":\"" + stop + "\",\"point\":[1,2,0]}]}";
	}

	private TripLibrary.Pasted paste(String text) throws Exception
	{
		TripLibrary.Pasted pasted = library.read(text);
		library.save(pasted);
		return pasted;
	}

	private String file(String name) throws IOException
	{
		return new String(Files.readAllBytes(trips.resolve(name)), StandardCharsets.UTF_8);
	}

	@Test
	public void aPastedTripIsSavedAndLoaded() throws Exception
	{
		TripLibrary.Pasted pasted = paste("\n " + trip("STASH trip 1: café!", "Tent") + "\n");

		assertFalse(pasted.isReplacing());
		assertEquals("stash-trip-1-caf.json", pasted.getTrip().getFileName());
		assertEquals("STASH trip 1: café!", library.load().getTrips().get(0).getName());
	}

	@Test
	public void readingSavesNothing() throws Exception
	{
		library.read(trip("A", "Tent"));

		assertTrue(library.load().getTrips().isEmpty());
	}

	@Test
	public void theSameNameReplacesThatTripsFile() throws Exception
	{
		Files.createDirectories(trips);
		Files.write(trips.resolve("my-own-name.json"), trip("Banks", "Old").getBytes(StandardCharsets.UTF_8));

		TripLibrary.Pasted pasted = paste(trip("banks", "New"));

		assertTrue(pasted.isReplacing());
		assertEquals("my-own-name.json", pasted.getTrip().getFileName());
		assertEquals(1, library.load().getTrips().size());
		assertEquals("New", library.load().getTrips().get(0).getStops().get(0).getName());
	}

	@Test
	public void anotherTripsFileIsNeverOverwritten() throws Exception
	{
		paste(trip("Banks!", "One"));
		Files.write(trips.resolve("banks-2.json"), "broken".getBytes(StandardCharsets.UTF_8));

		TripLibrary.Pasted pasted = paste(trip("Banks?", "Two"));

		assertFalse(pasted.isReplacing());
		assertEquals("banks-3.json", pasted.getTrip().getFileName());
		assertEquals("broken", file("banks-2.json"));
		assertEquals(2, library.load().getTrips().size());
	}

	@Test
	public void theNameCannotLeaveTheFolder() throws Exception
	{
		assertEquals("evil.json", paste(trip("../../evil", "A")).getTrip().getFileName());
		assertEquals("trip.json", paste(trip("旅", "A")).getTrip().getFileName());
	}

	@Test
	public void badTextIsExplained() throws Exception
	{
		String[][] cases = {
			{null, "no text"},
			{"  \n", "no text"},
			{"hello there", "not a trip"},
			{"{\"setup\":{},\"layout\":[]}", "not a trip"},
			{"{\"version\":1,\"name\":\"A\",\"stops\":[{\"name\":\"B\",\"point\":[1,2]}]}", "Stop 1: point"},
		};
		for (String[] example : cases)
		{
			try
			{
				library.read(example[0]);
				fail("Accepted " + example[0]);
			}
			catch (TripLoader.InvalidTripException e)
			{
				assertTrue(example[0] + " gave: " + e.getMessage(), e.getMessage().contains(example[1]));
			}
		}
	}

	@Test
	public void deletingRemovesOnlyThatTrip() throws Exception
	{
		paste(trip("Banks", "One"));
		paste(trip("Shops", "Two"));

		library.delete("banks.json");
		library.delete("banks.json");

		assertEquals(1, library.load().getTrips().size());
		assertEquals("Shops", library.load().getTrips().get(0).getName());
	}

	@Test
	public void aCopiedTripCanBePastedElsewhere() throws Exception
	{
		String text = trip("Banks", "Aris' tent");
		Trip saved = paste(text).getTrip();

		assertEquals(text, library.copy(saved));
	}
}
