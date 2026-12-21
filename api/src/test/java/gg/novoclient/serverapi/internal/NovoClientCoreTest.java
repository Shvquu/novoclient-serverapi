package gg.novoclient.serverapi.internal;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gg.novoclient.serverapi.ClientStatus;
import gg.novoclient.serverapi.ModuleState;
import gg.novoclient.serverapi.NovoClientListener;
import gg.novoclient.serverapi.NovoPlayer;
import gg.novoclient.serverapi.RichPresence;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class NovoClientCoreTest {
	private final UUID id = UUID.randomUUID();
	private final List<JsonObject> sent = new ArrayList<>();
	private boolean online = true;
	private final NovoClientCore core = new NovoClientCore(new NovoClientCore.Transport() {
		@Override
		public boolean isOnline(UUID player) {
			return online;
		}

		@Override
		public void send(UUID player, byte[] data) {
			sent.add(Protocol.decode(data));
		}
	}, Logger.getLogger("test"));

	private void clientSends(String json) {
		core.receive(id, Protocol.encode(JsonParser.parseString(json).getAsJsonObject()));
	}

	@Test
	void encodeDecodeRoundTrip() {
		JsonObject message = JsonParser.parseString("{\"type\":\"x\",\"text\":\"" + "ä".repeat(200) + "\"}").getAsJsonObject();
		byte[] data = Protocol.encode(message);
		assertEquals((byte) 0xA6, data[0]); // 422 bytes: VarInt needs two bytes
		assertEquals(3, data[1]);
		assertEquals(message, Protocol.decode(data));
	}

	@Test
	void malformedMessagesAreIgnored() {
		core.receive(id, new byte[] {5, 'h', 'i'});
		core.receive(id, "{}".getBytes(StandardCharsets.UTF_8));
		clientSends("{\"type\":\"hello\"}"); // no protocol field
		clientSends("{\"type\":\"hello\",\"protocol\":\"abc\"}");
		assertFalse(core.isNovoClient(id));
		assertTrue(sent.isEmpty());
	}

	@Test
	void stateSetBeforeHelloIsSentAfterIt() {
		NovoPlayer player = core.player(id).orElseThrow();
		player.setRichPresence(RichPresence.builder().details("Playing BedWars").button("Website", "https://example.com").build());
		player.disableModule("freelook", "Not allowed in ranked");
		assertTrue(sent.isEmpty(), "nothing goes out before the client says hello");

		AtomicReference<NovoPlayer> handshake = new AtomicReference<>();
		core.addListener(new NovoClientListener() {
			@Override
			public void onHandshake(NovoPlayer p) {
				handshake.set(p);
			}
		});
		clientSends("{\"type\":\"hello\",\"protocol\":1,\"version\":\"0.1.0\",\"modules\":[\"freelook\",\"zoom\",\"BAD ID\"]}");

		assertSame(player, handshake.get());
		assertEquals(java.util.Set.of("freelook", "zoom"), player.controllableModules());
		assertEquals(List.of("welcome", "rpc", "modules"), sent.stream().map(m -> m.get("type").getAsString()).toList());
		assertEquals("Playing BedWars", sent.get(1).getAsJsonObject("presence").get("details").getAsString());
		JsonObject freelook = sent.get(2).getAsJsonObject("modules").getAsJsonObject("freelook");
		assertEquals("disabled", freelook.get("state").getAsString());
		assertEquals("Not allowed in ranked", freelook.get("reason").getAsString());
	}

	@Test
	void secondHelloReplaysState() {
		NovoPlayer player = core.player(id).orElseThrow();
		clientSends("{\"type\":\"hello\",\"protocol\":1}");
		player.enableModule("toggle_sprint", null);
		sent.clear();
		clientSends("{\"type\":\"hello\",\"protocol\":2}"); // e.g. after a proxy server switch; newer client
		assertEquals(List.of("welcome", "modules"), sent.stream().map(m -> m.get("type").getAsString()).toList());
		assertEquals(1, player.protocolVersion());
		assertEquals(ModuleState.ENABLED, player.forcedModules().get("toggle_sprint"));
	}

	@Test
	void changesAfterHelloAreSentAsFullState() {
		NovoPlayer player = core.player(id).orElseThrow();
		clientSends("{\"type\":\"hello\",\"protocol\":1}");
		player.disableModule("zoom", null);
		player.disableModule("fullbright", null);
		player.releaseModule("zoom");
		JsonObject last = sent.get(sent.size() - 1);
		assertEquals(java.util.Set.of("fullbright"), last.getAsJsonObject("modules").keySet());
		player.clearRichPresence();
		assertTrue(sent.get(sent.size() - 1).get("presence").isJsonNull());
	}

	@Test
	void statusIsReported() {
		NovoPlayer player = core.player(id).orElseThrow();
		clientSends("{\"type\":\"hello\",\"protocol\":1}");
		clientSends("{\"type\":\"status\",\"rpc\":\"declined\",\"modules\":{\"freelook\":\"disabled\",\"nope\":\"unknown\",\"x\":\"weird\"}}");
		ClientStatus status = player.lastStatus().orElseThrow();
		assertEquals(ClientStatus.PresenceResult.DECLINED, status.richPresence());
		assertEquals(ClientStatus.ModuleResult.DISABLED, status.modules().get("freelook"));
		assertEquals(ClientStatus.ModuleResult.UNKNOWN, status.modules().get("x"));
	}

	@Test
	void offlinePlayersHaveNoHandleAndQuitForgetsState() {
		NovoPlayer player = core.player(id).orElseThrow();
		player.disableModule("zoom", null);
		core.quit(id);
		assertTrue(core.player(id).orElseThrow().forcedModules().isEmpty());
		online = false;
		assertTrue(core.player(id).isEmpty());
	}

	@Test
	void invalidInputFromPluginsIsRejected() {
		NovoPlayer player = core.player(id).orElseThrow();
		assertThrows(IllegalArgumentException.class, () -> player.disableModule("Free Look", null));
		assertThrows(IllegalArgumentException.class, () -> RichPresence.builder().details("x".repeat(129)).build());
		assertThrows(IllegalArgumentException.class, () -> RichPresence.builder().smallImage("http://insecure", null).build());
		assertThrows(IllegalArgumentException.class, () -> RichPresence.builder().button("a", "https://a").button("b", "https://b")
				.button("c", "https://c").build());
	}
}
