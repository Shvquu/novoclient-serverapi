package gg.novoclient.serverapi;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Discord Rich Presence a server shows for a player. Every field is optional; null keeps what NovoClient shows.
 * Party and "Ask to Join" are never controlled by servers.
 *
 * <p>Images are either an asset key of the NovoClient Discord application or an https URL (Discord only shows
 * https images). Limits follow Discord: text up to 128 characters, at most two buttons.</p>
 *
 * @param details        first line, e.g. "Playing BedWars"
 * @param state          second line, e.g. "Solo · Map: Lighthouse"
 * @param startTimestamp epoch seconds; Discord shows "elapsed"
 * @param endTimestamp   epoch seconds; Discord shows "remaining"
 */
public record RichPresence(
		String details,
		String state,
		Long startTimestamp,
		Long endTimestamp,
		String largeImage,
		String largeText,
		String smallImage,
		String smallText,
		List<Button> buttons) {

	public static final int MAX_TEXT = 128;
	public static final int MAX_IMAGE_URL = 256;
	public static final int MAX_BUTTONS = 2;
	private static final Pattern ASSET_KEY = Pattern.compile("[a-z0-9_-]{1,32}");

	public RichPresence {
		checkText("details", details);
		checkText("state", state);
		checkText("largeText", largeText);
		checkText("smallText", smallText);
		checkImage("largeImage", largeImage);
		checkImage("smallImage", smallImage);
		if (startTimestamp != null && startTimestamp < 0 || endTimestamp != null && endTimestamp < 0) {
			throw new IllegalArgumentException("timestamps are epoch seconds and must not be negative");
		}
		buttons = buttons == null ? List.of() : List.copyOf(buttons);
		if (buttons.size() > MAX_BUTTONS) {
			throw new IllegalArgumentException("at most " + MAX_BUTTONS + " buttons");
		}
	}

	public static Builder builder() {
		return new Builder();
	}

	/** A link button under the status. Only https links; Discord shows it to everyone who views the profile. */
	public record Button(String label, String url) {
		public static final int MAX_LABEL = 32;
		public static final int MAX_URL = 512;

		public Button {
			if (label == null || label.isBlank() || label.length() > MAX_LABEL) {
				throw new IllegalArgumentException("button label must be 1.." + MAX_LABEL + " characters");
			}
			if (url == null || !url.startsWith("https://") || url.length() > MAX_URL) {
				throw new IllegalArgumentException("button url must be an https URL up to " + MAX_URL + " characters");
			}
		}
	}

	private static void checkText(String field, String value) {
		if (value != null && (value.isBlank() || value.length() > MAX_TEXT)) {
			throw new IllegalArgumentException(field + " must be 1.." + MAX_TEXT + " characters");
		}
	}

	private static void checkImage(String field, String value) {
		if (value == null) {
			return;
		}
		boolean url = value.startsWith("https://") && value.length() <= MAX_IMAGE_URL;
		if (!url && !ASSET_KEY.matcher(value).matches()) {
			throw new IllegalArgumentException(field + " must be an asset key [a-z0-9_-]{1,32} or an https URL up to "
					+ MAX_IMAGE_URL + " characters");
		}
	}

	public static final class Builder {
		private String details;
		private String state;
		private Long start;
		private Long end;
		private String largeImage;
		private String largeText;
		private String smallImage;
		private String smallText;
		private final List<Button> buttons = new ArrayList<>();

		private Builder() {
		}

		public Builder details(String details) {
			this.details = details;
			return this;
		}

		public Builder state(String state) {
			this.state = state;
			return this;
		}

		public Builder startTimestamp(long epochSeconds) {
			this.start = epochSeconds;
			return this;
		}

		public Builder endTimestamp(long epochSeconds) {
			this.end = epochSeconds;
			return this;
		}

		public Builder largeImage(String keyOrUrl, String text) {
			this.largeImage = keyOrUrl;
			this.largeText = text;
			return this;
		}

		public Builder smallImage(String keyOrUrl, String text) {
			this.smallImage = keyOrUrl;
			this.smallText = text;
			return this;
		}

		public Builder button(String label, String url) {
			buttons.add(new Button(label, url));
			return this;
		}

		public RichPresence build() {
			return new RichPresence(details, state, start, end, largeImage, largeText, smallImage, smallText, buttons);
		}
	}
}
