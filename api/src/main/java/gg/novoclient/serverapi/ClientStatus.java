package gg.novoclient.serverapi;

import java.util.Map;

/**
 * What the client applied.
 *
 * @param richPresence what happened to the Discord status the server set
 * @param modules      for every module the server forces: the state it now has, or {@link ModuleResult#UNKNOWN}
 */
public record ClientStatus(PresenceResult richPresence, Map<String, ModuleResult> modules) {

	public ClientStatus {
		modules = Map.copyOf(modules);
	}

	public enum PresenceResult {
		/** Shown on Discord (or nothing was set). */
		APPLIED,
		/** The player does not let servers change their Discord status. */
		DECLINED,
		/** Rich Presence is off in the client or Discord is not running. */
		OFF
	}

	public enum ModuleResult {
		ENABLED,
		DISABLED,
		/** The client has no module with that id, or does not let servers control it. */
		UNKNOWN
	}
}
