package com.salamaki.tripguide;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import javax.inject.Inject;
import lombok.Value;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.coords.WorldPoint;

/** Reads every trip file in a folder. A broken file becomes an error and never hides the others. */
@Slf4j
class TripLoader
{
	private static final int VERSION = 1;
	private static final int DEFAULT_RADIUS = 5;
	private static final int MAX_PLANE = 3;

	private final Gson gson;

	@Inject
	TripLoader(Gson gson)
	{
		this.gson = gson;
	}

	@Value
	static class Result
	{
		/** Sorted by name. */
		List<Trip> trips;
		/** What is wrong with each broken file, by file name. */
		Map<String, String> errors;
	}

	Result load(Path directory)
	{
		List<Trip> trips = new ArrayList<>();
		Map<String, String> errors = new TreeMap<>();
		for (Path file : tripFiles(directory, errors))
		{
			String fileName = file.getFileName().toString();
			try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8))
			{
				trips.add(parse(fileName, reader));
			}
			catch (InvalidTripException e)
			{
				errors.put(fileName, e.getMessage());
			}
			catch (IOException e)
			{
				log.debug("Could not read {}", file, e);
				errors.put(fileName, "Could not read the file. Is it saved as UTF-8?");
			}
		}
		trips.sort(Comparator.comparing(Trip::getName, String.CASE_INSENSITIVE_ORDER).thenComparing(Trip::getFileName));
		return new Result(Collections.unmodifiableList(trips), Collections.unmodifiableMap(errors));
	}

	/** Reads one trip. The file name is only what the trip will be known by. */
	Trip parse(String fileName, Reader reader) throws InvalidTripException
	{
		try
		{
			return toTrip(fileName, gson.fromJson(reader, RawTrip.class));
		}
		catch (JsonParseException e)
		{
			throw new InvalidTripException("Not valid JSON: " + e.getMessage());
		}
	}

	private static List<Path> tripFiles(Path directory, Map<String, String> errors)
	{
		if (!Files.isDirectory(directory))
		{
			return Collections.emptyList();
		}
		try (Stream<Path> files = Files.list(directory))
		{
			return files
				.filter(file -> file.getFileName().toString().endsWith(".json") && Files.isRegularFile(file))
				.collect(Collectors.toList());
		}
		catch (IOException e)
		{
			log.warn("Could not list {}", directory, e);
			errors.put(directory.getFileName().toString(), "Could not list the folder");
			return Collections.emptyList();
		}
	}

	private static Trip toTrip(String fileName, @Nullable RawTrip raw) throws InvalidTripException
	{
		require(raw != null, "The file is empty");
		require(raw.version != null && raw.version == VERSION, "version needs to be " + VERSION);
		require(!text(raw.name).isEmpty(), "name is missing");
		require(raw.stops != null && !raw.stops.isEmpty(), "stops needs at least one stop");
		List<TripStop> stops = new ArrayList<>();
		for (RawStop stop : raw.stops)
		{
			stops.add(toStop("Stop " + (stops.size() + 1) + ": ", stop));
		}
		return new Trip(fileName, text(raw.name), text(raw.setup), Collections.unmodifiableList(stops));
	}

	private static TripStop toStop(String where, @Nullable RawStop raw) throws InvalidTripException
	{
		require(raw != null, where + "it is empty");
		require(!text(raw.name).isEmpty(), where + "name is missing");
		require(raw.point != null && raw.point.size() == 3 && raw.point.stream().allMatch(TripLoader::isInteger),
			where + "point needs [x, y, plane]");
		int plane = raw.point.get(2).intValue();
		require(plane >= 0 && plane <= MAX_PLANE, where + "plane needs to be 0 to " + MAX_PLANE);
		require(raw.advance == null || raw.advance.equals("manual") || raw.advance.equals("arrive"),
			where + "advance needs to be manual or arrive");
		require(raw.radius == null || isInteger(raw.radius) && raw.radius >= 0,
			where + "radius needs to be a whole number, at least 0");
		return new TripStop(
			text(raw.name),
			new WorldPoint(raw.point.get(0).intValue(), raw.point.get(1).intValue(), plane),
			text(raw.travel),
			text(raw.todo),
			"arrive".equals(raw.advance),
			raw.radius == null ? DEFAULT_RADIUS : raw.radius.intValue());
	}

	private static boolean isInteger(@Nullable Double value)
	{
		return value != null && value == value.intValue();
	}

	private static String text(@Nullable String value)
	{
		return value == null ? "" : value.trim();
	}

	private static void require(boolean valid, String problem) throws InvalidTripException
	{
		if (!valid)
		{
			throw new InvalidTripException(problem);
		}
	}

	/** Its message tells the player what to fix. */
	static class InvalidTripException extends Exception
	{
		InvalidTripException(String message)
		{
			super(message);
		}
	}

	/** The file as written, before any checks. */
	private static class RawTrip
	{
		Integer version;
		String name;
		String setup;
		List<RawStop> stops;
	}

	private static class RawStop
	{
		String name;
		List<Double> point;
		String travel;
		String todo;
		String advance;
		Double radius;
	}
}
