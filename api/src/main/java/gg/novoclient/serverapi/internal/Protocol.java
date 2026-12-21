package gg.novoclient.serverapi.internal;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gg.novoclient.serverapi.ModuleState;
import gg.novoclient.serverapi.RichPresence;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Wire format, see docs/PROTOCOL.md. Each plugin message on {@link #CHANNEL} is one JSON object encoded like a
 * Minecraft string: VarInt byte length, then UTF-8.
 */
public final class Protocol {
	public static final String CHANNEL = "novoclient:main";
	public static final int VERSION = 1;
	/** Minecraft's limit for a client-to-server plugin message; we use it both ways. */
	public static final int MAX_BYTES = 32767;

	private Protocol() {
	}

	public static byte[] encode(JsonObject message) {
		byte[] json = message.toString().getBytes(StandardCharsets.UTF_8);
		if (json.length > MAX_BYTES) {
			throw new IllegalArgumentException("message too large: " + json.length + " bytes");
		}
		ByteArrayOutputStream out = new ByteArrayOutputStream(json.length + 3);
		int value = json.length;
		while ((value & ~0x7F) != 0) {
			out.write((value & 0x7F) | 0x80);
			value >>>= 7;
		}
		out.write(value);
		out.write(json, 0, json.length);
		return out.toByteArray();
	}

	/** Parses one message; throws IllegalArgumentException on anything malformed. */
	public static JsonObject decode(byte[] data) {
		int length = 0;
		int pos = 0;
		for (int shift = 0; ; shift += 7) {
			if (pos >= data.length || shift > 28) {
				throw new IllegalArgumentException("bad length prefix");
			}
			byte b = data[pos++];
			length |= (b & 0x7F) << shift;
			if ((b & 0x80) == 0) {
				break;
			}
		}
		if (length < 0 || length > MAX_BYTES || length != data.length - pos) {
			throw new IllegalArgumentException("bad length " + length);
		}
		try {
			JsonElement element = JsonParser.parseString(new String(data, pos, length, StandardCharsets.UTF_8));
			if (!element.isJsonObject() || !element.getAsJsonObject().has("type")) {
				throw new IllegalArgumentException("not a message object");
			}
			return element.getAsJsonObject();
		} catch (RuntimeException e) {
			throw new IllegalArgumentException("bad json", e);
		}
	}

	static JsonObject welcome() {
		JsonObject o = new JsonObject();
		o.addProperty("type", "welcome");
		o.addProperty("protocol", VERSION);
		return o;
	}

	static JsonObject richPresence(RichPresence p) {
		JsonObject o = new JsonObject();
		o.addProperty("type", "rpc");
		if (p == null) {
			o.add("presence", null);
			return o;
		}
		JsonObject presence = new JsonObject();
		put(presence, "details", p.details());
		put(presence, "state", p.state());
		if (p.startTimestamp() != null) {
			presence.addProperty("start", p.startTimestamp());
		}
		if (p.endTimestamp() != null) {
			presence.addProperty("end", p.endTimestamp());
		}
		put(presence, "large_image", p.largeImage());
		put(presence, "large_text", p.largeText());
		put(presence, "small_image", p.smallImage());
		put(presence, "small_text", p.smallText());
		if (!p.buttons().isEmpty()) {
			JsonArray buttons = new JsonArray();
			for (RichPresence.Button b : p.buttons()) {
				JsonObject button = new JsonObject();
				button.addProperty("label", b.label());
				button.addProperty("url", b.url());
				buttons.add(button);
			}
			presence.add("buttons", buttons);
		}
		o.add("presence", presence);
		return o;
	}

	static JsonObject modules(Map<String, Forced> forced) {
		JsonObject o = new JsonObject();
		o.addProperty("type", "modules");
		JsonObject modules = new JsonObject();
		forced.forEach((id, f) -> {
			JsonObject m = new JsonObject();
			m.addProperty("state", f.state() == ModuleState.ENABLED ? "enabled" : "disabled");
			put(m, "reason", f.reason());
			modules.add(id, m);
		});
		o.add("modules", modules);
		return o;
	}

	private static void put(JsonObject o, String key, String value) {
		if (value != null) {
			o.addProperty(key, value);
		}
	}

	record Forced(ModuleState state, String reason) {
	}
}
