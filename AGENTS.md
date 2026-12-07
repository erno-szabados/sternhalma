# AGENTS.md

Sternhalma (Chinese checkers) — a hot-seat two-player Java Swing/AWT board game.

## Build / test / run

Ant (no Maven/Gradle):

- `ant` — compile + package `build/sternhalma-<version>.jar` (default target, includes the jar)
- `ant test` — run the JUnit tests (requires network on first run); no display needed
- `ant run` — launch the game (needs a display)
- `ant jar` — package the game
- `java -jar build/sternhalma-<version>.jar` — run the packaged jar (needs a display)
- `ant deb` — build a Debian package (`build/jpackage/sternhalma-<version>_amd64.deb`) with jpackage; it bundles a trimmed JRE via jlink, so no Java is needed on the target machine. Install with `sudo dpkg -i`, then run `/opt/sternhalma/bin/sternhalma`
- `ivy` — dependency management: `ivy.xml` declares JUnit 4.13.2; `ant` resolves it via the `ivy-resolve` target (2.5.0 is installed in `/usr/share/java/ivy.jar`, call with `java -jar /usr/share/java/ivy.jar`)

Java 8 compatibility (`source`/`target` 1.8). Sources live in `src/sternhalma/`.

## Layout

- `src/sternhalma/Main.java` — entry point; Swing window with a menu bar (new game, per-side human/computer 1-3, resign, exit, animation speed fast/slow, language); picking a side's controller only configures it, New game starts play
- `src/sternhalma/BoardGraph.java` — hexagram-shaped board graph and move rules
- `src/sternhalma/GameState.java` — game state (piece placement, turn, win detection)
- `src/sternhalma/Layout.java` — board geometry for the classic two-player layout
- `src/sternhalma/Messages.java` — localized UI strings via ResourceBundle; language chosen in the menu, saved in java.util.prefs
- `src/sternhalma/messages*.properties` — translations: English (default), Hungarian, German (non-ASCII as \u escapes; Java 8 reads .properties as ISO-8859-1)
- `src/sternhalma/BoardPanel.java` — canvas UI (double-buffered via `BufferStrategy`); runs the computer opponent on a background thread
- `src/sternhalma/AiPlayer.java` — computer opponent: negamax + alpha-beta, iterative deepening with time budgets, levels 1-3 (depths 1/2/4)
- `src/sternhalma/BanterEngine.java` — the computer personas' one-line remarks (C.A.D.E.T. / Vanguard-4 / OVERMIND); move-based cooldown so banter stays in sync with gameplay, milestone lines (greetings, wins, resignations) always speak
- `src/sternhalma/Evaluator.java` — static position evaluation for the AI (greedy piece-to-home assignment)
- `test/sternhalma/` — JUnit 4 tests (same package as `src/`)
- `docs/rules.txt` — game rules (reference material; gitignored)

## Versioning

- The game version (`sternhalma.Main.VERSION`, currently 1.1) is shown in Help > About.
- `build.xml` defines a `version` property used for the jar filename (`sternhalma-<version>.jar`) and the `Implementation-Version` manifest entry; bump it together with `Main.VERSION`.

## Conventions

- Keep Java 8 compatibility.
- Tests must stay headless: no AWT usage (they run from `ant test`).
- `build/` is the only compiled output dir; it is gitignored. Don't check it in.
- `lib/` (retrieved dependency jars) and `ivy-cache/` are Ivy output; both are gitignored. Don't check them in.
- `docs/` - project documentation.
- `examples/` is gitignored material to place code snippets to help coding agents - don't add it to commits.
- Run `ant test` after changing game logic; run `ant` after changing `build.xml` or packaging.
