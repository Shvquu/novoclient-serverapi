package gg.novoclient.serverapi.internal;

import com.google.gson.JsonObject;
import gg.novoclient.serverapi.NovoClientApi;
import gg.novoclient.serverapi.NovoClientListener;
import gg.novoclient.serverapi.NovoPlayer;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Platform-independent implementation. Platform plugins feed it messages and disconnects; not for API users. */
public final class NovoClientCore implements NovoClientApi {
	private static volatile NovoClientCore instance;

	/** What a platform plugin provides. */
	public interface Transport {
		boolean isOnline(UUID player);

		/** Sends one plugin message on {@link Protocol#CHANNEL}. */
		void send(UUID player, byte[] data);
	}

	private final Transport transport;
	private final Logger logger;
	private final Map<UUID, CorePlayer> players = new ConcurrentHashMap<>();
	private final List<NovoClientListener> listeners = new CopyOnWriteArrayList<>();

	public NovoClientCore(Transport transport, Logger logger) {
		this.transport = transport;
		this.logger = logger;
	}

	public static NovoClientCore instance() {
		return instance;
	}

	/** Called by the platform plugin on enable (with the core) and disable (with null). */
	public static void install(NovoClientCore core) {
		instance = core;
	}

	@Override
	public Optional<NovoPlayer> player(UUID uuid) {
		if (!transport.isOnline(uuid)) {
			return Optional.empty();
		}
		return Optional.of(players.computeIfAbsent(uuid, id -> new CorePlayer(id, this)));
	}

	@Override
	public boolean isNovoClient(UUID uuid) {
		CorePlayer player = players.get(uuid);
		return player != null && player.isNovoClient();
	}

	@Override
	public Collection<NovoPlayer> novoPlayers() {
		return players.values().stream().filter(CorePlayer::isNovoClient).<NovoPlayer>map(p -> p).toList();
	}

	@Override
	public void addListener(NovoClientListener listener) {
		listeners.add(listener);
	}

	@Override
	public void removeListener(NovoClientListener listener) {
		listeners.remove(listener);
	}

	/** A plugin message from the player's client arrived on {@link Protocol#CHANNEL}. */
	public void receive(UUID uuid, byte[] data) {
		JsonObject message;
		try {
			message = Protocol.decode(data);
		} catch (IllegalArgumentException e) {
			logger.fine("Ignoring malformed NovoClient message from " + uuid + ": " + e.getMessage());
			return;
		}
		Optional<NovoPlayer> player = player(uuid);
		if (player.isEmpty()) {
			return;
		}
		try {
			((CorePlayer) player.get()).receive(message);
		} catch (RuntimeException e) {
			// A client must never be able to break the server with a bad message.
			logger.fine("Ignoring invalid NovoClient message from " + uuid + ": " + e);
		}
	}

	/** The player left (the proxy or this server). */
	public void quit(UUID uuid) {
		players.remove(uuid);
	}

	void send(UUID uuid, JsonObject message) {
		transport.send(uuid, Protocol.encode(message));
	}

	void fire(Consumer<NovoClientListener> call) {
		for (NovoClientListener listener : listeners) {
			try {
				call.accept(listener);
			} catch (RuntimeException e) {
				logger.log(Level.WARNING, "A NovoClientListener failed", e);
			}
		}
	}
}
