package com.salamaki.tripguide;

import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import javax.annotation.Nullable;
import lombok.Value;

/** The folder with trip files, and moving trips in and out of it as text. */
class TripLibrary
{
	private static final String EXTENSION = ".json";
	private static final int MAX_FILE_NAME = 60;

	private final TripLoader loader;
	private final Path directory;

	TripLibrary(TripLoader loader, Path directory)
	{
		this.loader = loader;
		this.directory = directory;
	}

	/** A valid trip that is not saved yet. */
	@Value
	static class Pasted
	{
		/** Already has the file name it will get. */
		Trip trip;
		String text;
		/** Whether saving overwrites a trip with the same name. */
		boolean replacing;
	}

	TripLoader.Result load()
	{
		return loader.load(directory);
	}

	/** Checks pasted text and picks its file: the one of the trip with the same name, or a new one. */
	Pasted read(@Nullable String text) throws TripLoader.InvalidTripException
	{
		if (text == null || text.trim().isEmpty())
		{
			throw new TripLoader.InvalidTripException("There is no text on the clipboard");
		}
		String name;
		try
		{
			name = loader.parse("", new StringReader(text)).getName();
		}
		catch (TripLoader.InvalidTripException e)
		{
			throw new TripLoader.InvalidTripException("The clipboard is not a trip. " + e.getMessage());
		}
		String existing = load().getTrips().stream()
			.filter(trip -> trip.getName().equalsIgnoreCase(name))
			.map(Trip::getFileName)
			.findFirst()
			.orElse(null);
		String fileName = existing == null ? newFileName(name) : existing;
		return new Pasted(loader.parse(fileName, new StringReader(text)), text.trim(), existing != null);
	}

	void save(Pasted pasted) throws IOException
	{
		Files.createDirectories(directory);
		// Written next to it first, so a failure never leaves half a trip behind.
		Path temporary = Files.createTempFile(directory, "trip", ".tmp");
		try
		{
			Files.write(temporary, pasted.getText().getBytes(StandardCharsets.UTF_8));
			Files.move(temporary, directory.resolve(pasted.getTrip().getFileName()), StandardCopyOption.REPLACE_EXISTING);
		}
		finally
		{
			Files.deleteIfExists(temporary);
		}
	}

	/** The trip's file as text, which {@link #read} accepts. */
	String copy(Trip trip) throws IOException
	{
		return new String(Files.readAllBytes(directory.resolve(trip.getFileName())), StandardCharsets.UTF_8);
	}

	/** Deletes a trip file. One that is already gone is fine. */
	void delete(String fileName) throws IOException
	{
		Files.deleteIfExists(directory.resolve(fileName));
	}

	/** Only plain letters, digits and dashes, so a name from someone else can never point outside the folder. */
	private String newFileName(String name)
	{
		String base = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-");
		base = base.substring(0, Math.min(base.length(), MAX_FILE_NAME)).replaceAll("^-|-$", "");
		if (base.isEmpty())
		{
			base = "trip";
		}
		String fileName = base + EXTENSION;
		for (int i = 2; Files.exists(directory.resolve(fileName)); i++)
		{
			fileName = base + "-" + i + EXTENSION;
		}
		return fileName;
	}
}
