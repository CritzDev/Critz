# CritzWarps 1.0.0

Spawn and warp management for Paper 26.4, by Critz.

## Build (Windows PowerShell)

Needs JDK 25 and an internet connection (Gradle downloads itself and the Paper API).

```powershell
java -version                      # should report 25
.\gradlew.bat clean build
```

The plugin jar is written to `build\libs\CritzWarps-1.0.0.jar`.
If Gradle cannot find JDK 25, set it for this window first (adjust the path):

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-25"
```

## Install

Stop the server, copy the jar into `plugins`, start the server, then run `/setspawn`.

## Compatibility

Built for the Paper 26.4.1 API (`26.4.1.build.90-beta`), which was a **beta** channel build.
`plugin.yml` declares `api-version: '26.4'`. To build against another build:

```powershell
.\gradlew.bat clean build "-PpaperApiVersion=<version>"
```

## Commands

| Command | Who | Purpose |
|---|---|---|
| `/spawn` | everyone | Teleport to spawn |
| `/setspawn` | admin | Save spawn at your position |
| `/warp <name>` | everyone | Teleport to a warp |
| `/warp list` | everyone | List warps in chat |
| `/warps` | everyone | Open the menu |
| `/setwarp <name>` | admin | Create a warp, or move an existing one |
| `/delwarp <name>` | admin | Delete a warp |
| `/critzwarps reload` | admin | Reload both files (cancels pending teleports) |
| `/critzwarps info` / `list` | admin | Status and warp list |
| `/critzwarps seticon <warp> <material>` | admin | Menu icon |
| `/critzwarps setdisplayname <warp> <name>` | admin | Display name (MiniMessage) |
| `/critzwarps setdescription <warp> <text>` | admin | Lore; `\|` starts a new line, `none` clears |
| `/critzwarps setpermission <warp> <true/false>` | admin | Require the per-warp permission |

## Permissions

| Node | Default |
|---|---|
| `critzwarps.admin` (all management, bypasses warp restrictions) | op |
| `critzwarps.spawn`, `critzwarps.warp`, `critzwarps.warps` | everyone |
| `critzwarps.warp.<name>` (only for restricted warps) | op |

## Behaviour notes

- The first-join and death-respawn options do nothing until `/setspawn` has been run.
- First join means the server has no earlier player data for that player.
- Death respawn replaces bed and anchor destinations. It does not delete the player's saved bed or anchor,
  and an anchor may still lose a charge.
- Returning through the End portal is not treated as a death.
- Join and respawn teleports have no delay or safety search; `/spawn` and warps have both.
- Unloaded worlds are never loaded by this plugin; the player is told instead.
- A `warps.yml` with a YAML error is left untouched, and warp edits are refused until it is fixed.

## Tests

`.\gradlew.bat test` runs the unit tests (also part of `build`). They use fake server objects and
do not replace testing on a real server. Menu rendering and item creation need a live server.

Suggested in-game checks:

1. Join with a new account, then rejoin.
2. Die with a bed set, then with a respawn anchor set.
3. Move and take damage during a countdown.
4. In `/warps`, try shift-click, number keys, off-hand swap, double-click and drag.
5. Add more than 28 warps and page through them; delete one while another player has the menu open.
6. Restart the server and check that spawn and warps remain.
