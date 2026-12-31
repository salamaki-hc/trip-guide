package com.salamaki.tripguide;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import net.runelite.api.coords.WorldPoint;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class TripLoaderTest
{
	private static final String EXAMPLE = "{\n"
		+ "  \"version\": 1,\n"
		+ "  \"name\": \"STASH trip 1\",\n"
		+ "  \"setup\": \"STASH trip 1\",\n"
		+ "  \"stops\": [\n"
		+ "    {\"name\": \"Aris' tent, Varrock Square\", \"point\": [3206, 3422, 0], \"travel\": \"Varrock Teleport (city centre)\", \"todo\": \"Build (2 planks, 10 nails). Put in gold ring, gold necklace.\"},\n"
		+ "    {\"name\": \"Al Kharid glider\", \"point\": [3282, 3212, 0], \"travel\": \"Ring of dueling: Emir's Arena, run south-west\", \"advance\": \"arrive\"},\n"
		+ "    {\"name\": \"White Wolf Mountain glider\", \"point\": [2849, 3496, 0], \"travel\": \"Glider to Sindarpos\", \"todo\": \"Build (2 teak planks, 10 nails). Put in mithril platelegs, ring of life, rune axe.\"}\n"
		+ "  ]\n"
		+ "}\n";

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private final TripLoader loader = new TripLoader(new Gson());

	private void write(String fileName, String content) throws IOException
	{
		Files.write(folder.getRoot().toPath().resolve(fileName), content.getBytes(StandardCharsets.UTF_8));
	}

	private static String trip(String name)
	{
		return "{\"version\":1,\"name\":\"" + name + "\",\"stops\":[{\"name\":\"A\",\"point\":[1,2,0]}]}";
	}

	private static String tripWithStop(String stop)
	{
		return "{\"version\":1,\"name\":\"T\",\"stops\":[{\"name\":\"A\",\"point\":[1,2,0]}," + stop + "]}";
	}

	@Test
	public void loadsTheExampleTrip() throws IOException
	{
		write("stash-trip-1.json", EXAMPLE);

		TripLoader.Result result = loader.load(folder.getRoot().toPath());

		assertTrue(result.getErrors().toString(), result.getErrors().isEmpty());
		assertEquals(1, result.getTrips().size());
		Trip trip = result.getTrips().get(0);
		assertEquals("stash-trip-1.json", trip.getFileName());
		assertEquals("STASH trip 1", trip.getName());
		assertEquals("STASH trip 1", trip.getSetup());
		assertEquals(3, trip.getStops().size());
		TripStop first = trip.getStops().get(0);
		assertEquals("Aris' tent, Varrock Square", first.getName());
		assertEquals(new WorldPoint(3206, 3422, 0), first.getPoint());
		assertEquals("Varrock Teleport (city centre)", first.getTravel());
		assertFalse(first.isAdvanceOnArrival());
		assertEquals(5, first.getRadius());
		TripStop second = trip.getStops().get(1);
		assertTrue(second.isAdvanceOnArrival());
		assertEquals("", second.getTodo());
	}

	@Test
	public void sortsTripsByNameAndReadsUtf8() throws IOException
	{
		write("1.json", trip("Zeah"));
		write("2.json", trip("café"));

		TripLoader.Result result = loader.load(folder.getRoot().toPath());

		assertEquals("café", result.getTrips().get(0).getName());
		assertEquals("Zeah", result.getTrips().get(1).getName());
		assertEquals("", result.getTrips().get(0).getSetup());
	}

	@Test
	public void brokenFileDoesNotHideGoodOnes() throws IOException
	{
		write("good.json", trip("Good"));
		write("bad.json", "{\"version\":1,");

		TripLoader.Result result = loader.load(folder.getRoot().toPath());

		assertEquals(1, result.getTrips().size());
		assertEquals("Good", result.getTrips().get(0).getName());
		assertEquals(1, result.getErrors().size());
		assertTrue(result.getErrors().containsKey("bad.json"));
	}

	@Test
	public void rejectsInvalidTrips() throws IOException
	{
		String stops = "\"stops\":[{\"name\":\"A\",\"point\":[1,2,0]}]";
		Map<String, String> cases = new LinkedHashMap<>();
		cases.put("{\"version\":2,\"name\":\"T\"," + stops + "}", "version");
		cases.put("{\"name\":\"T\"," + stops + "}", "version");
		cases.put("{\"version\":1," + stops + "}", "name");
		cases.put("{\"version\":1,\"name\":\"T\"}", "stops");
		cases.put("{\"version\":1,\"name\":\"T\",\"stops\":[]}", "stops");
		cases.put(tripWithStop("{\"point\":[1,2,0]}"), "Stop 2: name");
		cases.put(tripWithStop("{\"name\":\"B\"}"), "Stop 2: point needs [x, y, plane]");
		cases.put(tripWithStop("{\"name\":\"B\",\"point\":[1,2]}"), "Stop 2: point needs [x, y, plane]");
		cases.put(tripWithStop("{\"name\":\"B\",\"point\":[1.5,2,0]}"), "Stop 2: point needs [x, y, plane]");
		cases.put(tripWithStop("{\"name\":\"B\",\"point\":[1,2,4]}"), "Stop 2: plane");
		cases.put(tripWithStop("{\"name\":\"B\",\"point\":[1,2,0],\"advance\":\"later\"}"), "Stop 2: advance");
		cases.put(tripWithStop("{\"name\":\"B\",\"point\":[1,2,0],\"radius\":-1}"), "Stop 2: radius");
		cases.put(tripWithStop("null"), "Stop 2");
		cases.put("", "empty");
		for (Map.Entry<String, String> entry : cases.entrySet())
		{
			write("trip.json", entry.getKey());

			TripLoader.Result result = loader.load(folder.getRoot().toPath());

			assertTrue(entry.getKey(), result.getTrips().isEmpty());
			assertEquals(entry.getKey(), 1, result.getErrors().size());
			String error = result.getErrors().get("trip.json");
			assertTrue(entry.getKey() + " gave: " + error, error.contains(entry.getValue()));
		}
	}

	@Test
	public void missingFolderIsEmpty()
	{
		Path missing = folder.getRoot().toPath().resolve("missing");

		TripLoader.Result result = loader.load(missing);

		assertTrue(result.getTrips().isEmpty());
		assertTrue(result.getErrors().isEmpty());
	}

	@Test
	public void ignoresOtherFiles() throws IOException
	{
		write("notes.txt", "hello");

		TripLoader.Result result = loader.load(folder.getRoot().toPath());

		assertTrue(result.getTrips().isEmpty());
		assertTrue(result.getErrors().isEmpty());
	}
}
