# Per Player Hardcore
A lightweight **server-side only** Fabric mod for Minecraft that lets you put specific players into a hardcore-like mode.

[![Modrinth](https://img.shields.io/modrinth/dt/jahus-per-player-hardcore?logo=modrinth&label=Modrinth)](https://modrinth.com/mod/jahus-per-player-hardcore)
[![CurseForge](https://img.shields.io/curseforge/dt/1750804?logo=curseforge&label=CurseForge)](https://www.curseforge.com/projects/1750804)

## Features
- Track individual players with a limited number of lives
- On final death:
  - `spectator` mode: force the player into Spectator (near their last location / hardcore spawn)
  - `worldspawn` mode: clear personal spawnpoint and send to world spawn
- Optional custom hardcore spawn point (used when the player still has lives)
- Fully configurable messages (including translations) via `config/perplayerhardcore.json`
- Persistent data in the overworld saved-data (`perplayerhardcore/players`), keyed by UUID
- Non-invasive mixins (does not cancel or replace vanilla death)

## Commands
All commands require permission level 2 (gamemaster / op).

| Command | Description |
|---------|-------------|
| `/hardcore start <player> <worldspawn\|spectator> [lives]` | Start tracking a player (default lives = 1) |
| `/hardcore stop <player>` | Stop tracking a player |
| `/hardcore setspawn <player> <x> <y> <z>` | Set the custom hardcore spawn |
| `/hardcore lives add <player> <amount>` | Add lives |
| `/hardcore lives remove <player> <amount>` | Remove lives |
| `/hardcore get <player>` | Show detailed info about a tracked player |
| `/hardcore list` | List every tracked player, online or not |

## Behavior
1. When a tracked player dies:
   - Lives are decremented
   - If lives remain: message + respawn at player's vanilla spawn point or at hardcore spawn (if set)
   - If lives reach 0: `GAME OVER!` + final consequence

2. After respawn on final death:
   - Player is removed from tracking
   - Applied consequence (`spectator` or worldspawn)

## Offline players
Commands take a player name, not only someone currently online. The name is resolved from online players first, then from `usercache.json`. There is no Mojang lookup: a player who has never joined this server cannot be targeted.

## Configuration
File: `config/perplayerhardcore.json`

All messages can be customized / translated. Defaults are in English. Example for French:

```json
{
  "prefix": "[HARDCORE] ",
  "startPlayer": "Mode hardcore activé ! %d %s. %s.",
  "life": "vie",
  "lives": "vies",
  "modeSpectator": "Spectateur à la fin",
  "modeWorldspawn": "Spawn du monde à la fin",
  "gameOver": "GAME OVER !",
  "...": "..."
}
```

The config file is created automatically on first launch with all default English strings.

## Building
```bash
./gradlew build
```

The resulting jar will be in `build/libs/`.

## Notes
- Server-side only (clients do not need the mod)
- Compatible with other death/respawn mods thanks to non-cancelling mixins
- Data is stored in the overworld saved-data and survives restarts, including for offline players
