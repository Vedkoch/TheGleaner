# The Gleaner

The Gleaner is a Paper plugin that turns entity lag into a world mechanic: dropped items sink into cairns, crowded mobs doze, and areas remember.

**Status:** Milestone 1 (Foundation) is implemented. Watching/load scoring, Gleaning, cairns, Slumber, lore, tending, signs, and placeholders arrive in later milestones.

**Supported Paper versions:** 1.21.11 and 26.3, from one jar. Java 21 is required for 1.21.11; Java 25 is required for 26.3. Folia is not supported.

## Build

The main compile targets Paper 1.21.11 with Java 21. `verifyPaper263` compiles the same sources against Paper 26.3 with Java 25, with `-Xlint:deprecation -Werror` on both.

```bash
./gradlew clean build
```

The jar is written to `build/libs/TheGleaner-0.1.0.jar`.

## Install

1. Drop the jar into the server's `plugins/` folder.
2. Start the server. The data folder is created at `plugins/TheGleaner/`.
3. Fresh installs start in dry-run mode, so nothing in the world changes until you turn it off with `/gleaner admin dryrun off`.

## Commands

All commands are under `/gleaner`; there are no aliases. Every admin subcommand has its own permission, defaulting to op, and tab completion.

| Command | Permission | What it does |
| --- | --- | --- |
| `/gleaner` | `gleaner.admin.*` (any) | List the admin commands you can use |
| `/gleaner admin doctor` | `gleaner.admin.doctor` | Show version, conflicts, disabled features, tick budget, and database health |
| `/gleaner admin advise` | `gleaner.admin.advise` | Read `spigot.yml` and `config/paper-world-defaults.yml` and suggest conservative settings. Never writes files. |
| `/gleaner admin dryrun [on\|off]` | `gleaner.admin.dryrun` | Show or change dry-run mode. The choice is saved to `config.yml`. |
| `/gleaner admin reload` | `gleaner.admin.reload` | Reload `config.yml` and `messages.yml`. On error the previous configuration stays active. |
| `/gleaner admin debug [on\|off]` | `gleaner.admin.debug` | Show or change debug logging for this session, until reload or restart |

## Configuration

`plugins/TheGleaner/config.yml` holds settings for all planned features so the layout does not change between milestones. Keys are validated at startup; a bad key is named in the log and the plugin stops. Missing keys are filled from defaults without overwriting your edits. Comments are preserved when the plugin saves the file, and version migrations write a unique `.vN.bak` backup before saving so older backups are never overwritten.

`plugins/TheGleaner/messages.yml` holds every player-facing string. MiniMessage formatting uses the quiet palette: moss `#7F8F5A`, parchment `#E6DCC3`, slate `#7C7F85`, ember `#B5643C`.

Set `general.tick-budget-ms` (default `2.0`) to limit the total plugin work per tick. `doctor` reports used and configured budget.

## Compatibility

Conflict detection matches plugin names ignoring case, spaces, hyphens, and underscores.

- **Item clearers** (for example ClearLag, FixLag, LagFixer): Gleaning turns off.
- **Villager optimisers** (for example VillagerOptimizer, BubbleVillagers): villager Slumber turns off.
- **Mob stackers** (for example WildStacker, RoseStacker): stacked mobs are left untouched; Slumber stays on.

## Database

SQLite is provided by the Paper server. All database work runs off the main thread on a dedicated `gleaner-database` thread. The database uses WAL, `synchronous=FULL`, foreign keys, and a 5-second busy timeout. Schema version 1 creates `gleaner_meta`. Each later schema version is an ordered migration run in one transaction, a failed migration rolls back, and newer schema versions are refused without modifying them. Later milestones add the remaining tables through these migrations.

## Project layout

- `dev.gleaner` — plugin lifecycle and command wiring
- `dev.gleaner.command` — `/gleaner` dispatcher and admin subcommands
- `dev.gleaner.config` — validation, migration, messages, and the read-only server config advisor
- `dev.gleaner.storage` — asynchronous SQLite database and health checks
- `dev.gleaner.compat` — conflict detection
- `dev.gleaner.util` — debug logging and tick budget tracking

## License

The Gleaner is source-available, not open source. See [LICENSE](LICENSE) for the full plain-English terms. Copyright (c) 2026 Vedkoch (ifyouneedme_).
