package gg.novoclient.serverapi;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * One online player as seen by the API. Everything you set lasts until the player disconnects (or, behind a proxy,
 * until you change it); the client never saves it and restores the player's own settings when they leave.
 */
public interface NovoPlayer {

	UUID uuid();

	/** True once the player's NovoClient has said hello on this connection. */
	boolean isNovoClient();

	/** NovoClient version, e.g. "0.1.0". Empty before the handshake. */
	Optional<String> clientVersion();

	/** Protocol version the client speaks, 0 before the handshake. */
	int protocolVersion();

	/** Ids of the modules this client lets servers turn on or off, e.g. "freelook". Empty before the handshake. */
	Set<String> controllableModules();

	/**
	 * Shows this presence on the player's Discord profile while they play here. Fields you leave out keep what
	 * NovoClient would show anyway. The player can switch server changes off in their Discord settings.
	 */
	void setRichPresence(RichPresence presence);

	/** Gives the Discord status back to NovoClient. */
	void clearRichPresence();

	Optional<RichPresence> richPresence();

	/**
	 * Turns a module off and keeps it off while the player is on this server.
	 *
	 * @param moduleId module id such as "freelook" (see the protocol docs for the list)
	 * @param reason   short text the player sees, or null
	 */
	void disableModule(String moduleId, String reason);

	/** Turns a module on (with the player's own settings for it) and keeps it on while the player is on this server. */
	void enableModule(String moduleId, String reason);

	/** Gives control of a module back to the player. */
	void releaseModule(String moduleId);

	/** Gives control of every module back to the player. */
	void releaseAllModules();

	/** The modules this server currently forces, by id. */
	Map<String, ModuleState> forcedModules();

	/** What the client last reported back. Empty until it has answered at least once. */
	Optional<ClientStatus> lastStatus();
}
