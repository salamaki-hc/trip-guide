package com.salamaki.tripguide;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LineComponent;

/** A small box with the current stop and what to do there. */
class TripGuideOverlay extends OverlayPanel
{
	private final TripGuideConfig config;
	private final Supplier<TripProgress> active;

	/** Active gives null when there is no trip to show. */
	TripGuideOverlay(TripGuideConfig config, Supplier<TripProgress> active)
	{
		this.config = config;
		this.active = active;
		setPosition(OverlayPosition.TOP_LEFT);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		TripProgress progress = active.get();
		if (progress == null || !config.showOverlay())
		{
			return null;
		}
		// Not a TitleComponent, which never wraps, so a long name would run out of the box.
		panelComponent.getChildren().add(LineComponent.builder()
			.left(progress.getTrip().getName())
			.leftColor(Color.GREEN)
			.build());
		for (String line : lines(progress))
		{
			panelComponent.getChildren().add(LineComponent.builder().left(line).build());
		}
		return super.render(graphics);
	}

	/** Everything below the title. */
	static List<String> lines(TripProgress progress)
	{
		Trip trip = progress.getTrip();
		TripStop stop = progress.current();
		List<String> lines = new ArrayList<>();
		if (progress.getIndex() == 0 && !trip.getSetup().isEmpty())
		{
			lines.add("Setup: " + trip.getSetup());
		}
		lines.add("Stop " + (progress.getIndex() + 1) + "/" + trip.getStops().size());
		lines.add(stop.getName());
		lines.add(stop.getTravel());
		lines.add(stop.getTodo());
		lines.removeIf(String::isEmpty);
		return lines;
	}
}
