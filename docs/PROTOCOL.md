# NovoClient server protocol, version 1

This is the contract between the NovoClient Fabric client and the server plugins in this repository
(Paper, Folia, Velocity, BungeeCord). Servers can do exactly two things with it:

1. set parts of the player's Discord Rich Presence while they play there, and
2. force client modules **on or off** while they play there.

Servers can never inject behaviour, change a module's settings, read anything from the client beyond the hello and
status messages below, or touch Discord party / "Ask to Join". Everything a server sets lives only for the current
connection and is never saved.

## Channel and framing

- Channel: `novoclient:main`, both directions, play phase only.
- One plugin message = one JSON object, encoded like a Minecraft string: **VarInt byte length, then UTF-8 bytes**.
  On Fabric this is `ByteBufCodecs.stringUtf8(32767)`.
- Maximum 32767 bytes of JSON in both directions. Anything larger, malformed, or without a string `type` is ignored.
- Unknown `type`s and unknown fields are ignored (forward compatibility).

## Handshake

```
client                                   server (or proxy)
  | -- minecraft:register novoclient:main -->|   (Fabric does this when the receiver is registered)
  | -- hello ------------------------------->|
  | <------------------------------ welcome -|
  | <------------------- rpc     (if set) ---|
  | <------------------- modules (if set) ---|
  | -- status ------------------------------>|   (after each rpc / modules message)
```

The client sends `hello` on every play-phase join, which includes every server switch behind a proxy (1.20.2+
sends the client through the configuration phase again). The server answers with `welcome` and then replays the
full state it holds for that player. A server never sends anything before it has received `hello`.

### hello (client to server)

```json
{"type":"hello","protocol":1,"version":"0.1.0","modules":["zoom","freelook","toggle_sprint"]}
```

- `protocol`: highest protocol version the client speaks (integer, at least 1).
- `version`: NovoClient version, up to 32 characters.
- `modules`: ids of the modules this client lets servers control (`[a-z0-9_]{1,64}`, at most 256).

### welcome (server to client)

```json
{"type":"welcome","protocol":1}
```

`protocol` is the version both sides use from now on (`min(client, server)`).

## rpc (server to client)

Full replacement of the server's Discord override. `presence: null` gives the status back to the client.

```json
{"type":"rpc","presence":{
  "details":"Playing BedWars",
  "state":"Solo · Map: Lighthouse",
  "start":1766322000,
  "end":1766322900,
  "large_image":"https://example.com/logo.png",
  "large_text":"example.com",
  "small_image":"bedwars",
  "small_text":"BedWars",
  "buttons":[{"label":"Play with me","url":"https://example.com"}]
}}
```

Every field is optional. A missing field keeps what NovoClient would show anyway.

| Field | Rule |
|---|---|
| `details`, `state`, `large_text`, `small_text` | 1 to 128 characters |
| `start`, `end` | epoch seconds, not negative |
| `large_image`, `small_image` | asset key `[a-z0-9_-]{1,32}` of the NovoClient Discord app, or an `https://` URL up to 256 characters |
| `buttons` | at most 2; `label` 1 to 32 characters, `url` an `https://` URL up to 512 characters |

## modules (server to client)

Full replacement of the server's module overrides. Every module not listed goes back to the player's own setting.
`{"modules":{}}` releases everything.

```json
{"type":"modules","modules":{
  "freelook":{"state":"disabled","reason":"Freelook is not allowed in ranked games"},
  "toggle_sprint":{"state":"enabled"}
}}
```

- `state`: `enabled` or `disabled`.
- `reason`: optional, 1 to 128 characters, shown to the player.

## status (client to server)

Sent after every `rpc` and `modules` message.

```json
{"type":"status","rpc":"applied","modules":{"freelook":"disabled","toggle_sprint":"enabled","minimap":"unknown"}}
```

- `rpc`: `applied` (shown, or nothing set), `declined` (player does not allow servers to change their status),
  `off` (Rich Presence is off or Discord is not running).
- `modules`: one entry per module in the last `modules` message: `enabled`, `disabled` or `unknown`
  (no such module, or not controllable).

## Proxies

The plugin can run on a proxy, on backends, or both. Velocity and BungeeCord read the client's messages and still
forward them to the backend, and forward backend messages to the client. `rpc` and `modules` are full replacements,
so if both the proxy and a backend set the same kind of state, whichever message reaches the client last wins.
Use one place per kind of state (for example the proxy for Discord, each backend for modules).

---

# What the NovoClient client must implement

Target: `novoclient - client` (Fabric, MC 1.21.11). Module ids below are taken from `Modules.java` on 2026-12-21.

## Networking

1. Register a payload type `novoclient:main` for **both** `PayloadTypeRegistry.playS2C()` and `playC2S()`, e.g.
   `record NovoServerPayload(String json) implements CustomPacketPayload` with
   `ByteBufCodecs.stringUtf8(32767).map(NovoServerPayload::new, NovoServerPayload::json)`.
2. `ClientPlayNetworking.registerGlobalReceiver(...)` for it, so Fabric announces the channel via `minecraft:register`.
   Handle messages on the client thread.
3. On `ClientPlayConnectionEvents.JOIN`: reset all server state (below), then send `hello` on the **next client
   tick** (so the channel registration reaches the server first; Bukkit drops messages to players who have not
   registered the channel). Send it also when `ClientPlayNetworking.canSend` is false: vanilla servers ignore it,
   and some proxies announce channels late.
4. On `ClientPlayConnectionEvents.DISCONNECT`: reset all server state.
5. `hello.modules` = ids of all modules in `ModuleRegistry.all()`. New modules are included automatically.
   HUD elements are not modules and are not controllable in protocol 1.
6. Ignore malformed or oversized messages and unknown types; never crash, never disconnect because of them.
7. Ignore `rpc` / `modules` that arrive before `welcome`.

Current controllable ids: `zoom`, `freelook`, `toggle_sprint`, `fullbright`, `crosshair`, `block_outline`,
`hit_color`, `item_durability`, `chat`, `inventory`, `sound_filters`, `entity_culling`, `particle_limiter`,
`low_fire`, `clear_weather`, `item_physics`, `time_changer`, `own_nametag`, `no_pumpkin_overlay`, `clear_water`,
`custom_sky`, `particle_customizer`, `fov`, `camera`, `classic_animations`, `combat_feedback`.

## Module overrides

1. A server override is a **runtime layer** on top of the player's setting: effective state = override if present,
   else `enabledSetting()`. It must never be written to the config file (today `ModuleRegistry.enable/disable`
   call `enabledSetting().set(...)`, which saves, so the override needs its own path, e.g.
   `ModuleRegistry.setServerOverride(String id, Boolean state)` that activates/deactivates without touching the
   setting).
2. While an override is present, the player's toggle for that module is locked (and setting changes to `enabled`
   are remembered but not applied until the override goes away).
3. Forcing a module on also activates its dependencies for the duration; forcing a dependency off also turns off
   its active dependants for the duration. A module that fails to activate reports `disabled` in `status`.
4. The server only switches modules on or off. The module runs with the player's own settings; servers cannot
   change any other setting.
5. On release, reset, disconnect or the next join, every module returns to the player's own setting.
6. Ids not in the controllable set are ignored and reported as `unknown`.

## Discord Rich Presence

1. New setting in `DiscordSettings`: `allow_server_status`, "Let servers change my status", default **on**,
   description: "Servers you play on may change the text, images and buttons of your Discord status. Party and
   Ask to Join are never changed."
2. In `DiscordPresenceService.buildActivity`, if a server presence is set and `allow_server_status` is on, its fields
   replace the matching fields of the activity the client would show. Party id/size and the join secret stay
   the client's own.
3. `DiscordActivity` needs `endEpochSeconds` (`timestamps.end`) and `buttons` (`[{label,url}]`). Discord does not
   accept buttons together with a join secret: if the client attaches a join secret, it drops the server's buttons.
4. Validate again on the client with the limits above; drop an invalid field, keep the rest. Strip `§` formatting
   codes and control characters from text.
5. `status.rpc`: `declined` if `allow_server_status` is off, `off` if Rich Presence is disabled or Discord is not
   connected, else `applied`.
6. Call `refresh()` right after an `rpc` message so the change shows without waiting for the 5 second tick.

## Telling the player

1. Notification (`NotificationManager`) when a `modules` message changes something, one per message, not one per
   module, e.g. "**mc.example.com** turned off Freelook" or "... turned off Freelook and Zoom, turned on Toggle
   Sprint". If exactly one module changed and it has a reason, show the reason as the second line.
   Server name: `ServerData.name`, else its address.
2. At most one such notification every 3 seconds; changes in between are merged into the next one.
3. Module list / settings: a lock icon on overridden modules, the toggle disabled, tooltip
   "Controlled by this server" plus the reason.
4. Discord settings page: while a server presence is applied, a line "This server is setting your Discord status".
5. No notification for `rpc` (it happens often, e.g. every round).
