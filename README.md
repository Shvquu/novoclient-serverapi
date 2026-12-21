# NovoClient Server API

Server plugin and developer API that lets Minecraft servers

- set the **Discord Rich Presence** of players who use NovoClient, and
- force NovoClient **modules on or off** (for example turn off Freelook in ranked games).

One API, four platforms:

| Platform | Jar | Notes |
|---|---|---|
| Paper | `paper/build/libs/novoclient-api-paper-<version>.jar` | |
| Folia | same jar as Paper | `folia-supported: true`; no scheduler needed, plugin messages are sent from any thread |
| Velocity | `velocity/build/libs/novoclient-api-velocity-<version>.jar` | built against Velocity API 3.4.0 |
| BungeeCord | `bungee/build/libs/novoclient-api-bungee-<version>.jar` | also works on Waterfall-style forks |

Players without NovoClient are not affected. Server changes last only while the player is connected; the client
never saves them and shows the player what changed. The wire format and what the client implements are in
[docs/PROTOCOL.md](docs/PROTOCOL.md).

## Build

Java 21.

```
./gradlew build
```

Releases are published to Maven Central and the plugin jars are attached to each GitHub release
(see [CONTRIBUTING.md](CONTRIBUTING.md#releases-maintainers)).

## Install

Put the jar for your platform into `plugins/`. On a network you can install it on the proxy, on the backends, or
both (see "Proxies" in the protocol docs).

## Use it from your plugin

Depend on the API at compile time only. It is on Maven Central, so no extra repository is needed.

Gradle (Kotlin DSL):

```kotlin
dependencies {
    compileOnly("gg.novoclient:novoclient-api:1.0.0")
}
```

Gradle (Groovy):

```groovy
dependencies {
    compileOnly 'gg.novoclient:novoclient-api:1.0.0'
}
```

Maven:

```xml
<dependency>
    <groupId>gg.novoclient</groupId>
    <artifactId>novoclient-api</artifactId>
    <version>1.0.0</version>
    <scope>provided</scope>
</dependency>
```

Do not shade it: the NovoClientAPI plugin on the server provides the classes.

Declare the dependency so your plugin loads after it:

- Paper/Folia `plugin.yml`: `depend: [NovoClientAPI]`
- BungeeCord `bungee.yml`: `depends: [NovoClientAPI]`
- Velocity: `@Plugin(..., dependencies = @Dependency(id = "novoclient-api"))`

The API is the same on every platform and thread-safe.

### Discord status

```java
NovoClientApi.get().player(player.getUniqueId()).ifPresent(novo -> novo.setRichPresence(
		RichPresence.builder()
				.details("Playing BedWars")
				.state("Solo · Map: Lighthouse")
				.startTimestamp(Instant.now().getEpochSecond())
				.largeImage("https://example.com/logo.png", "example.com")
				.button("Play with me", "https://example.com")
				.build()));

// give the status back to NovoClient
novo.clearRichPresence();
```

### Modules

```java
NovoPlayer novo = NovoClientApi.get().player(uuid).orElseThrow();
novo.disableModule("freelook", "Freelook is not allowed in ranked games");
novo.enableModule("toggle_sprint", null);
novo.releaseModule("freelook");   // player decides again
novo.releaseAllModules();
```

Module ids: `zoom`, `freelook`, `toggle_sprint`, `fullbright`, `crosshair`, `block_outline`, `hit_color`,
`item_durability`, `chat`, `inventory`, `sound_filters`, `entity_culling`, `particle_limiter`, `low_fire`,
`clear_weather`, `item_physics`, `time_changer`, `own_nametag`, `no_pumpkin_overlay`, `clear_water`, `custom_sky`,
`particle_customizer`, `fov`, `camera`, `classic_animations`, `combat_feedback`.
`novo.controllableModules()` returns the exact list the player's client version supports.

### Join event example (Paper)

You can set state as soon as the player joins. It is kept and sent once their client has said hello, and sent
again after every server switch behind a proxy.

```java
@EventHandler
public void onJoin(PlayerJoinEvent event) {
	NovoClientApi.get().player(event.getPlayer().getUniqueId()).ifPresent(novo -> {
		novo.setRichPresence(RichPresence.builder().details("In the lobby").build());
		novo.disableModule("fullbright", "Fullbright is disabled on this server");
	});
}
```

### Knowing who uses NovoClient, and what was applied

```java
NovoClientApi.get().addListener(new NovoClientListener() {
	@Override
	public void onHandshake(NovoPlayer player) {
		getLogger().info(player.uuid() + " uses NovoClient " + player.clientVersion().orElse("?"));
	}

	@Override
	public void onStatus(NovoPlayer player, ClientStatus status) {
		if (status.richPresence() == ClientStatus.PresenceResult.DECLINED) {
			// the player does not let servers change their Discord status
		}
	}
});
```

Listeners run on the platform's network or main thread: keep them short. `NovoClientApi.get().isNovoClient(uuid)`
and `novoPlayers()` tell you who has completed the handshake.

## Layout

- `api`: public API (`gg.novoclient.serverapi`) and the platform-independent core (`...serverapi.internal`), with
  unit tests.
- `paper`, `velocity`, `bungee`: thin platform plugins; each jar contains the `api` classes.

## Contributing and license

See [CONTRIBUTING.md](CONTRIBUTING.md). MIT licensed, see [LICENSE](LICENSE).
