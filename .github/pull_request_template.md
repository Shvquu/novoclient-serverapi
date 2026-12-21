## What and why

<!-- What does this change, and what problem does it solve? Link the issue if there is one: "Closes #12". -->

## Kind of change

- [ ] Bug fix
- [ ] New feature or API addition
- [ ] Breaking change (public API in `gg.novoclient.serverapi` or the wire protocol)
- [ ] Docs or build only

## Platforms

<!-- Tick what you changed or tested on a real server. -->

- [ ] Paper
- [ ] Folia
- [ ] Velocity
- [ ] BungeeCord
- [ ] Shared core only (`api`)

## Checklist

- [ ] `./gradlew build` passes locally
- [ ] New logic in `api` has a unit test
- [ ] Public API changes have Javadoc and are shown in `README.md`
- [ ] Protocol changes are written down in `docs/PROTOCOL.md` (and the protocol version is raised if old clients would break)
- [ ] Servers still can only switch modules on or off and set Discord fields; nothing lets them run code on or read data from the client

## How I tested it

<!-- Server software and version, what you did, what you saw. -->
