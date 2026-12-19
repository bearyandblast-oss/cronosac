# CronosAC

CronosAC is an original, configurable anti-cheat starter for Minecraft Survival
networks. It has a Paper backend plugin and an optional Velocity alert bridge.
The checks are deliberately conservative and alert staff; this first release
does not automatically ban or kick players.

## Requirements

- Java 21
- Paper 1.21.4 or newer
- Velocity 3.4 or newer for network-wide alerts and cross-server teleport clicks
- Maven 3.9+

## Build

From the repository root:

```sh
mvn clean verify
```

Install `paper/target/CronosAC-Paper-1.0.0.jar` on each Paper backend. Install
`velocity/target/CronosAC-Velocity-1.0.0.jar` on the proxy. The `common` module
is a shared library and is shaded into both plugin jars.

## Checks

The Paper plugin ships with the Survival profile and the following enabled
checks: Speed, Flight, Reach, KillAura (attack-rate heuristic), BlockReach,
and Timer. Thresholds, alert violation levels, and enabled states are in
`plugins/CronosAC/config.yml`. Checks account for common movement exemptions,
but Minecraft mechanics and other plugins can still cause false positives.
Review thresholds on your server before relying on alerts. CronosAC is not a
replacement for server-side moderation or a complete packet-level anti-cheat.

## Commands and permissions

`/cronosac` and `/ac` are aliases.

| Command | Description |
| --- | --- |
| `/ac help` | Show available commands |
| `/ac checks` | List checks and their enabled states |
| `/ac toggle <check>` | Enable or disable a check |
| `/ac alerts` | Toggle your staff alerts |
| `/ac violations [player]` | Show recorded violations |
| `/ac reload` | Reload the Paper configuration |
| `/ac tp <player>` | Teleport to a player on the same backend |

`cronosac.staff` grants staff commands and alerts (default: operators).
`cronosac.bypass` exempts a player from checks (default: nobody). Grant bypass
sparingly.

On the Paper backend, `/ac tp <player>` teleports to a player on that backend.
When a Velocity alert is delivered to staff on a different backend, its
clickable `[TP]` runs `/join <player>` as the staff member; install and
configure a compatible `/join <player>` command on the network.

## Alerts

Alerts use the requested CronosAC prefix and include the failed check, details,
and TPS. On Paper, clicking `[TP]` runs `/tp <player>`. The Velocity bridge
forwards alerts to staff on other backends; there, clicking `[TP]` runs
`/join <player>`.

Install the Velocity plugin to receive cross-server alerts. Without it, checks
and local staff alerts still work on Paper.
