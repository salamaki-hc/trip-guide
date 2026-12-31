package com.salamaki.tripguide;

import static org.junit.Assert.assertEquals;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.ui.FontManager;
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

	@Test
	public void aLongTripNameStaysInsideTheBox()
	{
		TripProgress progress = new TripProgress(
			new Trip("a.json", "Test trip: Varrock banks and more", "", Arrays.asList(BARE)), 0);
		TripGuideOverlay overlay = new TripGuideOverlay(new TripGuideConfig()
		{
		}, () -> progress);
		int margin = 200;
		BufferedImage image = new BufferedImage(800, 600, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = image.createGraphics();
		graphics.setFont(FontManager.getRunescapeFont());
		graphics.translate(margin, margin);
		// The first frame only measures the box.
		overlay.render(graphics);
		graphics.setBackground(new Color(0, true));
		graphics.clearRect(-margin, -margin, 800, 600);

		Dimension box = overlay.render(graphics);

		int outside = 0;
		for (int x = 0; x < image.getWidth(); x++)
		{
			for (int y = 0; y < image.getHeight(); y++)
			{
				boolean inside = x >= margin && x < margin + box.width && y >= margin && y < margin + box.height;
				if (!inside && image.getRGB(x, y) != 0)
				{
					outside++;
				}
			}
		}
		assertEquals("pixels drawn outside the box", 0, outside);
	}
}
