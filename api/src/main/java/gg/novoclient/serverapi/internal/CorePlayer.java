package gg.novoclient.serverapi.internal;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gg.novoclient.serverapi.ClientStatus;
import gg.novoclient.serverapi.ModuleState;
import gg.novoclient.serverapi.NovoPlayer;
import gg.novoclient.serverapi.RichPresence;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/** State of one online player. Changes are kept and sent on every hello, so they survive server switches. */
final class CorePlayer implements NovoPlayer {
	private static final Pattern MODULE_ID = Pattern.compile("[a-z0-9_]{1,64}");
	private static final int MAX_REASON = 128;
	private static final int MAX_MODULES = 256;

	private final UUID uuid;
	private final NovoClientCore core;
	private final Map<String, Protocol.Forced> forced = new LinkedHashMap<>();
	private RichPresence presence;
	private boolean handshaken;
	private int protocol;
	private String version;
	private Set<String> modules = Set.of();
	private ClientStatus status;

	CorePlayer(UUID uuid, NovoClientCore core) {
		this.uuid = uuid;
		this.core = core;
	}

	@Override
	public UUID uuid() {
		return uuid;
	}

	@Override
	public synchronized boolean isNovoClient() {
		return handshaken;
	}

	@Override
	public synchronized Optional<String> clientVersion() {
		return Optional.ofNullable(version);
	}

	@Override
	public synchronized int protocolVersion() {
		return protocol;
	}

	@Override
	public synchronized Set<String> controllableModules() {
		return modules;
	}

	@Override
	public synchronized void setRichPresence(RichPresence presence) {
		if (presence == null) {
			throw new NullPointerException("presence; use clearRichPresence()");
		}
		this.presence = presence;
		sendIfReady(Protocol.richPresence(presence));
	}

	@Override
	public synchronized void clearRichPresence() {
		this.presence = null;
		sendIfReady(Protocol.richPresence(null));
	}

	@Override
	public synchronized Optional<RichPresence> richPresence() {
		return Optional.ofNullable(presence);
	}

	@Override
	public void disableModule(String moduleId, String reason) {
		force(moduleId, ModuleState.DISABLED, reason);
	}

	@Override
	public void enableModule(String moduleId, String reason) {
		force(moduleId, ModuleState.ENABLED, reason);
	}

	private synchronized void force(String moduleId, ModuleState state, String reason) {
		if (moduleId == null || !MODULE_ID.matcher(moduleId).matches()) {
			throw new IllegalArgumentException("module id must match [a-z0-9_]{1,64}: " + moduleId);
		}
		if (reason != null && (reason.isBlank() || reason.length() > MAX_REASON)) {
			throw new IllegalArgumentException("reason must be 1.." + MAX_REASON + " characters");
		}
		if (!forced.containsKey(moduleId) && forced.size() >= MAX_MODULES) {
			throw new IllegalStateException("too many forced modules");
		}
		forced.put(moduleId, new Protocol.Forced(state, reason));
		sendIfReady(Protocol.modules(forced));
	}

	@Override
	public synchronized void releaseModule(String moduleId) {
		if (forced.remove(moduleId) != null) {
			sendIfReady(Protocol.modules(forced));
		}
	}

	@Override
	public synchronized void releaseAllModules() {
		if (!forced.isEmpty()) {
			forced.clear();
			sendIfReady(Protocol.modules(forced));
		}
	}

	@Override
	public synchronized Map<String, ModuleState> forcedModules() {
		Map<String, ModuleState> copy = new LinkedHashMap<>();
		forced.forEach((id, f) -> copy.put(id, f.state()));
		return Map.copyOf(copy);
	}

	@Override
	public synchronized Optional<ClientStatus> lastStatus() {
		return Optional.ofNullable(status);
	}

	void receive(JsonObject message) {
		switch (message.get("type").getAsString()) {
			case "hello" -> onHello(message);
			case "status" -> onStatus(message);
			default -> {
				// Newer clients may send types this version does not know.
			}
		}
	}

	private void onHello(JsonObject message) {
		synchronized (this) {
			int clientProtocol = message.get("protocol").getAsInt();
			if (clientProtocol < 1) {
				return;
			}
			protocol = Math.min(clientProtocol, Protocol.VERSION);
			version = message.has("version") ? truncate(message.get("version").getAsString(), 32) : null;
			Set<String> ids = new java.util.HashSet<>();
			if (message.has("modules")) {
				for (JsonElement e : message.getAsJsonArray("modules")) {
					String id = e.getAsString();
					if (MODULE_ID.matcher(id).matches() && ids.size() < MAX_MODULES) {
						ids.add(id);
					}
				}
			}
			modules = Set.copyOf(ids);
			handshaken = true;
			// The client resets all server state on every join, so send everything again (also after a server switch).
			core.send(uuid, Protocol.welcome());
			if (presence != null) {
				core.send(uuid, Protocol.richPresence(presence));
			}
			if (!forced.isEmpty()) {
				core.send(uuid, Protocol.modules(forced));
			}
		}
		core.fire(l -> l.onHandshake(this));
	}

	private void onStatus(JsonObject message) {
		ClientStatus.PresenceResult rpc = ClientStatus.PresenceResult.APPLIED;
		if (message.has("rpc")) {
			rpc = parse(ClientStatus.PresenceResult.class, message.get("rpc").getAsString(), ClientStatus.PresenceResult.APPLIED);
		}
		Map<String, ClientStatus.ModuleResult> results = new LinkedHashMap<>();
		if (message.has("modules")) {
			for (Map.Entry<String, JsonElement> e : message.getAsJsonObject("modules").entrySet()) {
				if (MODULE_ID.matcher(e.getKey()).matches() && results.size() < MAX_MODULES) {
					results.put(e.getKey(), parse(ClientStatus.ModuleResult.class, e.getValue().getAsString(),
							ClientStatus.ModuleResult.UNKNOWN));
				}
			}
		}
		ClientStatus parsed = new ClientStatus(rpc, results);
		synchronized (this) {
			status = parsed;
		}
		core.fire(l -> l.onStatus(this, parsed));
	}

	private void sendIfReady(JsonObject message) {
		if (handshaken) {
			core.send(uuid, message);
		}
	}

	private static <E extends Enum<E>> E parse(Class<E> type, String value, E fallback) {
		try {
			return Enum.valueOf(type, value.toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException e) {
			return fallback;
		}
	}

	private static String truncate(String value, int max) {
		return value.length() <= max ? value : value.substring(0, max);
	}
}
