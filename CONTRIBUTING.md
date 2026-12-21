# Contributing to the NovoClient Server API

Thanks for helping. This repository holds the server plugins (Paper, Folia, Velocity, BungeeCord) and the developer
API that servers use to talk to NovoClient. Read [README.md](README.md) for what it does and
[docs/PROTOCOL.md](docs/PROTOCOL.md) for the wire protocol.

## Ground rules

- **Fair by design.** Servers may switch NovoClient modules on or off and set fields of the Discord status. They
  must never be able to run code on the client, change module settings, read data from the client, or touch Discord
  party and "Ask to Join". Pull requests that widen this are not merged.
- **No breaking changes without a major version.** The public API is everything in `gg.novoclient.serverapi`
  (not `...internal`). The protocol is `docs/PROTOCOL.md`. Old clients must keep working with new servers and the
  other way round; if that is not possible, raise `Protocol.VERSION` and describe the change.
- Be kind in issues and reviews.

## Set up

- Java 21 (Temurin recommended).
- `./gradlew build` compiles all modules, runs the unit tests and builds the plugin jars in `*/build/libs`.
- `./gradlew :api:publishToMavenLocal` puts the API into your local Maven repository for testing in another plugin.

Layout:

| Folder | What |
|---|---|
| `api` | public API, the platform-independent core (`internal`) and its tests |
| `paper` | Paper and Folia plugin |
| `velocity` | Velocity plugin |
| `bungee` | BungeeCord plugin |

Platform modules stay thin: they only move plugin messages between the platform and `NovoClientCore`. Logic belongs
in `api`, where it can be tested without a server.

## Code style

- Tabs for indentation, like the existing code.
- Clear names over comments; comment the *why* when the code cannot show it.
- Validate everything that comes from a client or a plugin. A malformed message must never throw out of the
  platform listener.
- Everything in the public API is thread-safe and has Javadoc.
- No new runtime dependencies. The platforms already ship Gson; use it.

## Commits

- One logical change per commit, imperative subject line under 72 characters, e.g.
  `Add end timestamp to RichPresence`.
- Explain the why in the body when it is not obvious.

## Pull requests

1. Fork, then branch from `master` (`fix/...`, `feature/...`, `docs/...`).
2. Keep the pull request small and about one thing. Open an issue first for large or breaking changes.
3. Fill in the pull request template: what and why, platforms, how you tested it.
4. The **Build** workflow must pass (`./gradlew build`).
5. New logic in `api` comes with a unit test. Changes to the API are shown in `README.md`; changes to the protocol
   are written into `docs/PROTOCOL.md`.
6. Test platform changes on a real server of that platform and say which version you used.
7. A maintainer reviews. At least one approval is needed; the maintainer squash-merges.

## Releases (maintainers)

Releases go to Maven Central as `gg.novoclient:novoclient-api` and the plugin jars are attached to the GitHub
release, both by `.github/workflows/publish.yml`.

1. Make sure `master` is green.
2. Create a GitHub release with a tag like `v1.2.0` (semantic versioning). Publishing the release starts the
   workflow; the version comes from the tag.

One-time setup:

1. Account on [central.sonatype.com](https://central.sonatype.com) and verify the namespace `gg.novoclient`
   (DNS TXT record on novoclient.gg).
2. Generate a user token there.
3. Create a GPG key for signing and publish the public key to a keyserver
   (`gpg --keyserver keyserver.ubuntu.com --send-keys <KEY_ID>`).
4. Repository secrets (Settings → Secrets and variables → Actions):
   - `MAVEN_CENTRAL_USERNAME`, `MAVEN_CENTRAL_PASSWORD`: the user token from step 2
   - `SIGNING_KEY`: `gpg --armor --export-secret-keys <KEY_ID>`
   - `SIGNING_KEY_PASSWORD`: the key's passphrase

## Reporting security problems

Do not open a public issue for something that lets a server or player harm others. Contact the maintainers
privately through [novoclient.gg](https://novoclient.gg).

## License

By contributing you agree that your contribution is licensed under the [MIT License](LICENSE).
