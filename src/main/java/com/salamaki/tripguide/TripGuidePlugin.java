package com.salamaki.tripguide;

import com.google.inject.Provides;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ScheduledExecutorService;
import java.util.function.Consumer;
import javax.inject.Inject;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Player;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.client.RuneLite;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.RuneScapeProfileChanged;
import net.runelite.client.input.KeyManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.HotkeyListener;
import net.runelite.client.util.ImageUtil;

@Slf4j
@PluginDescriptor(
	name = "Trip Guide",
	description = "Guides you through planned trips stop by stop, with notes and Shortest Path directions",
	tags = {"trip", "route", "path", "stash", "diary"}
)
public class TripGuidePlugin extends Plugin implements TripGuidePanel.Actions
{
	private static final Path TRIPS = RuneLite.RUNELITE_DIR.toPath().resolve("trip-guide").resolve("trips");

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private ScheduledExecutorService executor;

	@Inject
	private ConfigManager configManager;

	@Inject
	private KeyManager keyManager;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private TripGuideConfig config;

	@Inject
	private TripLoader loader;

	@Inject
	private ShortestPathClient path;

	/** Built fresh on every startUp, and null while the plugin is off. Only used on the client thread. */
	private volatile TripSession session;
	private TripLibrary library;
	private TripGuideOverlay overlay;
	private HotkeyListener nextListener;
	private NavigationButton navButton;
	/** Built fresh on every startUp. Only touched on the Swing thread. */
	private TripGuidePanel panel;

	/**
	 * Set when the saved trip may need to come back. It waits for a tick with the player in the game,
	 * because Shortest Path drops a path sent before that.
	 */
	private volatile boolean resumePending;

	@Provides
	TripGuideConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(TripGuideConfig.class);
	}

	@Override
	protected void startUp()
	{
		library = new TripLibrary(loader, TRIPS);
		session = new TripSession(path, new ProfileStore());
		overlay = new TripGuideOverlay(config, this::active);
		overlayManager.add(overlay);
		nextListener = new HotkeyListener(() -> config.nextHotkey())
		{
			@Override
			public void hotkeyPressed()
			{
				next();
			}
		};
		keyManager.registerKeyListener(nextListener);
		panel = new TripGuidePanel(this);
		navButton = NavigationButton.builder()
			.tooltip("Trip Guide")
			.icon(ImageUtil.loadImageResource(getClass(), "icon.png"))
			.priority(7)
			.panel(panel)
			.build();
		clientToolbar.addNavigation(navButton);
		reload();
	}

	@Override
	protected void shutDown()
	{
		TripSession ended = session;
		session = null;
		resumePending = false;
		clientThread.invoke(ended::suspend);
		overlayManager.remove(overlay);
		overlay = null;
		keyManager.unregisterKeyListener(nextListener);
		nextListener = null;
		clientToolbar.removeNavigation(navButton);
		navButton = null;
		panel = null;
	}

	/** Reads the trip files again. The active trip carries on with its new version. */
	@Override
	public void reload()
	{
		TripSession target = session;
		executor.execute(() ->
		{
			try
			{
				Files.createDirectories(TRIPS);
			}
			catch (IOException e)
			{
				log.warn("Could not create {}", TRIPS, e);
			}
			TripLoader.Result trips = library.load();
			clientThread.invokeLater(() ->
			{
				// The plugin may have been turned off while the files were read.
				if (target != null && target == session)
				{
					target.setTrips(trips);
					resumePending = true;
					refresh(target);
				}
			});
		});
	}

	@Override
	public void paste()
	{
		String text;
		try
		{
			text = (String) Toolkit.getDefaultToolkit().getSystemClipboard().getData(DataFlavor.stringFlavor);
		}
		catch (UnsupportedFlavorException e)
		{
			text = null;
		}
		catch (IOException | IllegalStateException e)
		{
			log.warn("Could not read the clipboard", e);
			panel.showMessage("Could not read the clipboard. Try again.", true);
			return;
		}
		String pastedText = text;
		executor.execute(() ->
		{
			try
			{
				TripLibrary.Pasted pasted = library.read(pastedText);
				if (pasted.isReplacing())
				{
					SwingUtilities.invokeLater(() -> confirmReplace(pasted));
				}
				else
				{
					save(pasted);
				}
			}
			catch (TripLoader.InvalidTripException e)
			{
				showMessage(e.getMessage(), true);
			}
		});
	}

	private void confirmReplace(TripLibrary.Pasted pasted)
	{
		if (panel == null)
		{
			return;
		}
		int answer = JOptionPane.showConfirmDialog(panel,
			"You already have a trip called \"" + pasted.getTrip().getName() + "\". Replace it?",
			"Paste trip", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
		if (answer == JOptionPane.YES_OPTION)
		{
			executor.execute(() -> save(pasted));
		}
	}

	/** Runs on the executor. */
	private void save(TripLibrary.Pasted pasted)
	{
		String name = pasted.getTrip().getName();
		try
		{
			library.save(pasted);
		}
		catch (IOException e)
		{
			log.warn("Could not save {}", pasted.getTrip().getFileName(), e);
			showMessage("Could not save " + name, true);
			return;
		}
		reload();
		showMessage((pasted.isReplacing() ? "Replaced " : "Added ") + name, false);
	}

	@Override
	public void copy(Trip trip)
	{
		executor.execute(() ->
		{
			try
			{
				Toolkit.getDefaultToolkit().getSystemClipboard()
					.setContents(new StringSelection(library.copy(trip)), null);
				showMessage("Copied " + trip.getName(), false);
			}
			catch (IOException | IllegalStateException e)
			{
				log.warn("Could not copy {}", trip.getFileName(), e);
				showMessage("Could not copy " + trip.getName() + ". Press Reload and try again.", true);
			}
		});
	}

	@Override
	public void delete(String fileName, String name)
	{
		TripSession target = session;
		int answer = JOptionPane.showConfirmDialog(panel,
			"Delete \"" + name + "\"? This cannot be undone.",
			"Delete trip", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
		if (answer != JOptionPane.YES_OPTION)
		{
			return;
		}
		executor.execute(() ->
		{
			try
			{
				library.delete(fileName);
			}
			catch (IOException e)
			{
				log.warn("Could not delete {}", fileName, e);
				showMessage("Could not delete " + name, true);
				return;
			}
			clientThread.invoke(() ->
			{
				if (target != null && target == session)
				{
					target.forget(fileName);
				}
			});
			reload();
			showMessage("Deleted " + name, false);
		});
	}

	private void showMessage(String message, boolean error)
	{
		SwingUtilities.invokeLater(() ->
		{
			if (panel != null)
			{
				panel.showMessage(message, error);
			}
		});
	}

	@Override
	public void start(Trip trip)
	{
		change(active -> active.start(trip));
	}

	@Override
	public void next()
	{
		change(TripSession::next);
	}

	@Override
	public void back()
	{
		change(TripSession::back);
	}

	@Override
	public void stop()
	{
		change(TripSession::stop);
	}

	/** Changes the session on the client thread, but only in the game, where Shortest Path listens and a stop can be saved. */
	private void change(Consumer<TripSession> action)
	{
		clientThread.invoke(() ->
		{
			TripSession current = session;
			if (current != null && client.getLocalPlayer() != null)
			{
				action.accept(current);
				refresh(current);
			}
		});
	}

	/** Shows the session in the panel. Called on the client thread after every change. */
	private void refresh(TripSession current)
	{
		TripLoader.Result trips = current.getTrips();
		TripProgress progress = current.getActive();
		Trip trip = progress == null ? null : progress.getTrip();
		int index = progress == null ? 0 : progress.getIndex();
		boolean inGame = client.getGameState() != GameState.LOGIN_SCREEN && client.getLocalPlayer() != null;
		SwingUtilities.invokeLater(() ->
		{
			if (panel != null && current == session)
			{
				panel.setInGame(inGame);
				panel.update(trips, trip, index);
			}
		});
	}

	private TripProgress active()
	{
		TripSession current = session;
		return current == null ? null : current.getActive();
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		TripSession current = session;
		Player player = client.getLocalPlayer();
		if (current == null || player == null)
		{
			return;
		}
		if (resumePending)
		{
			resumePending = false;
			current.resume();
			refresh(current);
		}
		TripProgress before = current.getActive();
		int indexBefore = before == null ? 0 : before.getIndex();
		current.onPosition(WorldPoint.fromLocalInstance(client, player.getLocalLocation()));
		if (before != null && indexBefore != before.getIndex())
		{
			refresh(current);
		}
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGGED_IN)
		{
			resumePending = true;
		}
		else if (event.getGameState() == GameState.LOGIN_SCREEN && session != null)
		{
			refresh(session);
		}
	}

	@Subscribe
	public void onRuneScapeProfileChanged(RuneScapeProfileChanged event)
	{
		// Later, because an account's first save creates its profile and posts this in the middle of a change.
		clientThread.invokeLater(() ->
		{
			TripSession current = session;
			if (current != null)
			{
				current.suspend();
				resumePending = true;
				refresh(current);
			}
		});
	}

	/** Keeps the active trip per account. */
	private class ProfileStore implements TripSession.Store
	{
		@Override
		public String load()
		{
			return configManager.getRSProfileConfiguration(TripGuideConfig.GROUP, TripGuideConfig.ACTIVE);
		}

		@Override
		public void save(String value)
		{
			if (value == null)
			{
				configManager.unsetRSProfileConfiguration(TripGuideConfig.GROUP, TripGuideConfig.ACTIVE);
			}
			else
			{
				configManager.setRSProfileConfiguration(TripGuideConfig.GROUP, TripGuideConfig.ACTIVE, value);
			}
		}
	}
}
