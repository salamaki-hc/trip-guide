package com.salamaki.tripguide;

import java.util.List;
import lombok.Value;

/** An ordered list of stops, read from one file. It has at least one stop. */
@Value
class Trip
{
	String fileName;
	String name;
	/** The Inventory Setup to load first, or empty. */
	String setup;
	List<TripStop> stops;
}
