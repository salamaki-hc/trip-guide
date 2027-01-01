package com.salamaki.tripguide;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import net.runelite.api.coords.WorldPoint;
import org.junit.Test;

public class TripGuidePanelTest
{
	private static class Recorder implements TripGuidePanel.Actions
	{
		private final List<String> calls = new ArrayList<>();

		@Override
		public void reload()
		{
			calls.add("reload");
		}

		@Override
		public void paste()
		{
			calls.add("paste");
		}

		@Override
		public void copy(Trip trip)
		{
			calls.add("copy " + trip.getName());
		}

		@Override
		public void delete(String fileName, String name)
		{
			calls.add("delete " + fileName + " " + name);
		}

		@Override
		public void start(Trip trip)
		{
			calls.add("start " + trip.getName());
		}

		@Override
		public void next()
		{
			calls.add("next");
		}

		@Override
		public void back()
		{
			calls.add("back");
		}

		@Override
		public void stop()
		{
			calls.add("stop");
		}
	}

	private static final Trip FIRST = trip("a.json", "First <trip>", "Tent & fire", "Glider");
	private static final Trip SECOND = trip("b.json", "Second trip", "Bank");
	private static final TripLoader.Result TRIPS = new TripLoader.Result(Arrays.asList(FIRST, SECOND),
		Collections.singletonMap("bad.json", "Stop 2: point needs [x, y, plane]"));

	private final Recorder recorder = new Recorder();

	private static Trip trip(String fileName, String name, String... stopNames)
	{
		List<TripStop> stops = new ArrayList<>();
		for (String stopName : stopNames)
		{
			stops.add(new TripStop(stopName, new WorldPoint(1, 2, 0), "", "", false, 5));
		}
		return new Trip(fileName, name, "", stops);
	}

	private interface Check
	{
		void run(TripGuidePanel panel);
	}

	private void onPanel(Check check) throws Exception
	{
		SwingUtilities.invokeAndWait(() -> check.run(new TripGuidePanel(recorder)));
	}

	private static <T extends Component> List<T> all(Container container, Class<T> type)
	{
		List<T> found = new ArrayList<>();
		for (Component child : container.getComponents())
		{
			if (type.isInstance(child))
			{
				found.add(type.cast(child));
			}
			if (child instanceof Container)
			{
				found.addAll(all((Container) child, type));
			}
		}
		return found;
	}

	/** What the player reads, so without markup. */
	private static List<String> texts(TripGuidePanel panel)
	{
		List<String> texts = new ArrayList<>();
		for (JLabel label : all(panel, JLabel.class))
		{
			texts.add(label.getText().replaceAll("<[^>]*>", "")
				.replace("&lt;", "<").replace("&gt;", ">").replace("&#39;", "'").replace("&amp;", "&"));
		}
		return texts;
	}

	private static List<JButton> buttons(TripGuidePanel panel, String text)
	{
		List<JButton> found = all(panel, JButton.class);
		found.removeIf(button -> !button.getText().equals(text));
		return found;
	}

	@Test
	public void listsTripsAndErrors() throws Exception
	{
		onPanel(panel ->
		{
			panel.update(TRIPS, null, 0);

			List<String> texts = texts(panel);
			assertTrue(texts.toString(), texts.contains("First <trip>"));
			assertTrue(texts.toString(), texts.contains("Second trip"));
			assertTrue(texts.toString(), texts.contains("bad.json"));
			assertTrue(texts.toString(), texts.contains("Stop 2: point needs [x, y, plane]"));
			assertEquals(2, buttons(panel, "Start").size());
			assertTrue(buttons(panel, "Next").isEmpty());
		});
	}

	@Test
	public void activeTripShowsStops() throws Exception
	{
		onPanel(panel ->
		{
			panel.update(TRIPS, FIRST, 1);

			List<String> texts = texts(panel);
			assertTrue(texts.toString(), texts.contains("1. Tent & fire"));
			assertTrue(texts.toString(), texts.contains("> 2. Glider"));
			assertEquals(1, buttons(panel, "Next").size());
			assertEquals(1, buttons(panel, "Back").size());
			assertEquals(1, buttons(panel, "Stop").size());
		});
	}

	@Test
	public void noTripsExplainsTheFolder() throws Exception
	{
		onPanel(panel ->
		{
			panel.update(new TripLoader.Result(Collections.emptyList(), Collections.emptyMap()), null, 0);

			assertTrue(texts(panel).contains(
				"No trips yet. Copy a trip and press Paste trip, or add files to .runelite/trip-guide/trips and press Reload."));
		});
	}

	@Test
	public void buttonsCallActions() throws Exception
	{
		onPanel(panel ->
		{
			panel.setInGame(true);
			panel.update(TRIPS, FIRST, 1);

			buttons(panel, "Start").get(1).doClick();
			buttons(panel, "Next").get(0).doClick();
			buttons(panel, "Back").get(0).doClick();
			buttons(panel, "Stop").get(0).doClick();
			buttons(panel, "Reload").get(0).doClick();

			assertEquals(Arrays.asList("start Second trip", "next", "back", "stop", "reload"), recorder.calls);
		});
	}

	@Test
	public void followingATripNeedsTheGameButFilesDoNot() throws Exception
	{
		onPanel(panel ->
		{
			panel.update(TRIPS, FIRST, 1);
			assertFalse(buttons(panel, "Start").get(0).isEnabled());
			assertFalse(buttons(panel, "Next").get(0).isEnabled());
			assertTrue(buttons(panel, "Reload").get(0).isEnabled());

			buttons(panel, "Paste trip").get(0).doClick();
			buttons(panel, "Copy").get(1).doClick();
			assertEquals(Arrays.asList("paste", "copy Second trip"), recorder.calls);

			panel.setInGame(true);
			assertTrue(buttons(panel, "Start").get(0).isEnabled());
			assertTrue(buttons(panel, "Next").get(0).isEnabled());
		});
	}

	@Test
	public void tripsAndBrokenFilesCanBeDeletedOutsideTheGame() throws Exception
	{
		onPanel(panel ->
		{
			panel.update(TRIPS, null, 0);

			buttons(panel, "Delete").get(1).doClick();
			buttons(panel, "Delete").get(2).doClick();

			assertEquals(Arrays.asList("delete b.json Second trip", "delete bad.json bad.json"), recorder.calls);
		});
	}

	@Test
	public void anUnreadableFolderCannotBeDeleted() throws Exception
	{
		onPanel(panel ->
		{
			panel.update(new TripLoader.Result(Collections.emptyList(),
				Collections.singletonMap("trips", "Could not list the folder")), null, 0);

			assertTrue(buttons(panel, "Delete").isEmpty());
		});
	}

	@Test
	public void aMessageStaysUntilTheNextButton() throws Exception
	{
		onPanel(panel ->
		{
			panel.showMessage("The clipboard has no text", true);
			panel.update(TRIPS, null, 0);
			assertTrue(texts(panel).contains("The clipboard has no text"));

			buttons(panel, "Reload").get(0).doClick();
			assertFalse(texts(panel).contains("The clipboard has no text"));
		});
	}
}
