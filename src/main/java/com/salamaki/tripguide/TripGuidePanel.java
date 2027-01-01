package com.salamaki.tripguide;

import com.google.common.html.HtmlEscapers;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;

/** The sidebar panel, with the active trip and the list of trips. Swing thread only. */
class TripGuidePanel extends PluginPanel
{
	/** What the buttons do. */
	interface Actions
	{
		void reload();

		/** Adds the trip on the clipboard. */
		void paste();

		/** Puts a trip on the clipboard. */
		void copy(Trip trip);

		/** Deletes a trip file, after asking. The name is what the player knows it by. */
		void delete(String fileName, String name);

		void start(Trip trip);

		void next();

		void back();

		void stop();
	}

	private static final Color MUTED = new Color(150, 150, 150);
	/** Swing draws a CSS pixel about 1.3 pixels wide, so this wraps at roughly 200, inside the cards. */
	private static final int TEXT_WIDTH = 152;

	private final Actions actions;
	private final JPanel body = column();

	private TripLoader.Result trips = new TripLoader.Result(Collections.emptyList(), Collections.emptyMap());
	@Nullable
	private Trip active;
	private int index;
	private boolean inGame;
	/** How the last paste or copy went, or null. */
	@Nullable
	private String message;
	private boolean messageIsError;

	TripGuidePanel(Actions actions)
	{
		this.actions = actions;
		setLayout(new BorderLayout());
		setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

		JPanel files = row();
		files.add(button("Paste trip", "Add the trip on the clipboard", actions::paste));
		files.add(button("Reload", "Read the trip files again", actions::reload));

		JPanel content = new JPanel(new BorderLayout(0, 10));
		content.setOpaque(false);
		content.add(files, BorderLayout.NORTH);
		content.add(body, BorderLayout.CENTER);
		add(content, BorderLayout.NORTH);
		redraw();
	}

	/** Shows the loaded trips, and the stop of the active one. The index means nothing without an active trip. */
	void update(TripLoader.Result trips, @Nullable Trip active, int index)
	{
		this.trips = trips;
		this.active = active;
		this.index = index;
		redraw();
	}

	/** Trips can only be followed in the game, so the buttons for that are off outside it. */
	void setInGame(boolean inGame)
	{
		this.inGame = inGame;
		redraw();
	}

	/** Shows how something went, until the next button is pressed. */
	void showMessage(String message, boolean error)
	{
		this.message = message;
		messageIsError = error;
		redraw();
	}

	private void redraw()
	{
		body.removeAll();
		if (message != null)
		{
			add(body, text(message, messageIsError ? ColorScheme.PROGRESS_ERROR_COLOR : ColorScheme.PROGRESS_COMPLETE_COLOR));
			body.add(Box.createVerticalStrut(8));
		}
		if (active != null)
		{
			drawActive(active);
		}
		if (trips.getTrips().isEmpty() && trips.getErrors().isEmpty())
		{
			add(body, text("No trips yet. Copy a trip and press Paste trip, or add files to .runelite/trip-guide/trips and press Reload.", MUTED));
		}
		if (!trips.getTrips().isEmpty())
		{
			heading("Trips");
		}
		for (Trip trip : trips.getTrips())
		{
			JPanel card = card();
			add(card, text(trip.getName(), Color.WHITE));
			card.add(Box.createVerticalStrut(4));
			JPanel buttons = row();
			buttons.add(gameButton("Start", () -> actions.start(trip)));
			buttons.add(button("Copy", "Copy this trip to share it", () -> actions.copy(trip)));
			buttons.add(deleteButton(trip.getFileName(), trip.getName()));
			add(card, buttons);
			addCard(card);
		}
		if (!trips.getErrors().isEmpty())
		{
			heading("Files with errors");
		}
		for (Map.Entry<String, String> error : trips.getErrors().entrySet())
		{
			JPanel card = card();
			add(card, text(error.getKey(), Color.WHITE));
			add(card, text(error.getValue(), ColorScheme.PROGRESS_ERROR_COLOR));
			// The folder itself is listed here too when it cannot be read.
			if (error.getKey().endsWith(".json"))
			{
				card.add(Box.createVerticalStrut(4));
				JPanel buttons = row();
				buttons.add(deleteButton(error.getKey(), error.getKey()));
				add(card, buttons);
			}
			addCard(card);
		}
		body.revalidate();
		body.repaint();
	}

	private void drawActive(Trip trip)
	{
		JPanel card = card();
		add(card, text(trip.getName(), ColorScheme.BRAND_ORANGE));
		if (!trip.getSetup().isEmpty())
		{
			add(card, text("Setup: " + trip.getSetup(), MUTED));
		}
		card.add(Box.createVerticalStrut(4));
		List<TripStop> stops = trip.getStops();
		for (int i = 0; i < stops.size(); i++)
		{
			String line = (i + 1) + ". " + stops.get(i).getName();
			add(card, i == index ? text("> " + line, Color.WHITE) : text(line, MUTED));
		}
		card.add(Box.createVerticalStrut(6));

		JPanel controls = row();
		controls.add(gameButton("Back", actions::back));
		controls.add(gameButton("Next", actions::next));
		controls.add(gameButton("Stop", actions::stop));
		add(card, controls);
		addCard(card);
	}

	private JButton deleteButton(String fileName, String name)
	{
		return button("Delete", "Delete this trip's file", () -> actions.delete(fileName, name));
	}

	/** A button that only works while logged in. */
	private JButton gameButton(String title, Runnable action)
	{
		JButton button = button(title, inGame ? null : "Log in first", action);
		button.setEnabled(inGame);
		return button;
	}

	private JButton button(String title, @Nullable String tooltip, Runnable action)
	{
		JButton button = new JButton(title);
		button.setFocusPainted(false);
		// The default side margins cut off "Delete" when three buttons share a row.
		button.setMargin(new Insets(2, 4, 2, 4));
		button.setToolTipText(tooltip);
		button.addActionListener(e ->
		{
			message = null;
			redraw();
			action.run();
		});
		return button;
	}

	private static JPanel row()
	{
		JPanel row = new JPanel(new GridLayout(1, 0, 4, 0));
		row.setOpaque(false);
		return row;
	}

	private void heading(String title)
	{
		JLabel label = new JLabel(title);
		label.setFont(FontManager.getRunescapeBoldFont());
		label.setForeground(Color.WHITE);
		body.add(Box.createVerticalStrut(6));
		add(body, label);
		body.add(Box.createVerticalStrut(4));
	}

	private void addCard(JPanel card)
	{
		add(body, card);
		body.add(Box.createVerticalStrut(4));
	}

	/** Wrapped text. It is escaped, because names and notes come from files. */
	private static JLabel text(String text, Color color)
	{
		JLabel label = new JLabel("<html><body style='width:" + TEXT_WIDTH + "px'>"
			+ HtmlEscapers.htmlEscaper().escape(text) + "</body></html>");
		label.setFont(FontManager.getRunescapeSmallFont());
		label.setForeground(color);
		return label;
	}

	private static JPanel card()
	{
		JPanel card = column();
		card.setOpaque(true);
		card.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		card.setBorder(BorderFactory.createEmptyBorder(5, 7, 5, 7));
		return card;
	}

	private static JPanel column()
	{
		JPanel panel = new JPanel();
		panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
		panel.setOpaque(false);
		return panel;
	}

	private static void add(JPanel column, JComponent child)
	{
		child.setAlignmentX(Component.LEFT_ALIGNMENT);
		column.add(child);
	}
}
