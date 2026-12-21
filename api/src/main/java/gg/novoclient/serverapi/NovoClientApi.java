package gg.novoclient.serverapi;

import gg.novoclient.serverapi.internal.NovoClientCore;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

/**
 * Entry point of the NovoClient server API. The same interface works on Paper, Folia, Velocity and BungeeCord.
 *
 * <p>All methods are thread-safe and may be called from any thread.</p>
 */
public interface NovoClientApi {

	/** The running API. Throws if the NovoClientAPI plugin is not enabled (add it to {@code depend} in your plugin.yml). */
	static NovoClientApi get() {
		NovoClientApi api = NovoClientCore.instance();
		if (api == null) {
			throw new IllegalStateException("NovoClientAPI is not enabled");
		}
		return api;
	}

	/**
	 * The handle of an online player, whether or not they use NovoClient yet. Changes made before the client has said
	 * hello are kept and sent as soon as it does, so it is fine to set them in a join event. Empty if the player is offline.
	 */
	Optional<NovoPlayer> player(UUID uuid);

	/** Whether the player is online with NovoClient and the handshake has completed. */
	boolean isNovoClient(UUID uuid);

	/** All online players whose NovoClient has completed the handshake. */
	Collection<NovoPlayer> novoPlayers();

	void addListener(NovoClientListener listener);

	void removeListener(NovoClientListener listener);
}
