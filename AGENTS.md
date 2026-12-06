# AGENTS.md

Sternhalma (Chinese checkers) — a hot-seat two-player Java Swing/AWT board game.

## Build / test / run

Ant (no Maven/Gradle):

- `ant` — compile + package `build/sternhalma.jar` (default target, includes the jar)
- `ant test` — run the JUnit tests (requires network on first run); no display needed
- `ant run` — launch the game (needs a display)
- `ant jar` — package the game
- `java -jar build/sternhalma.jar` — run the packaged jar (needs a display)
- `ivy` — dependency management: `ivy.xml` declares JUnit 4.13.2; `ant` resolves it via the `ivy-resolve` target (2.5.0 is installed in `/usr/share/java/ivy.jar`, call with `java -jar /usr/share/java/ivy.jar`)

Java 8 compatibility (`source`/`target` 1.8). Sources live in `src/sternhalma/`.

## Layout

- `src/sternhalma/Main.java` — entry point; opens the hot-seat two-player window
- `src/sternhalma/BoardGraph.java` — hexagram-shaped board graph and move rules
- `src/sternhalma/GameState.java` — game state (piece placement, turn, win detection)
- `src/sternhalma/Layout.java` — board geometry for the classic two-player layout
- `src/sternhalma/BoardPanel.java` — canvas UI (double-buffered via `BufferStrategy`)
- `test/sternhalma/` — JUnit 4 tests (same package as `src/`)
- `docs/rules.txt` — game rules (reference material; gitignored)

## Conventions

- Keep Java 8 compatibility.
- Tests must stay headless: no AWT usage (they run from `ant test`).
- `build/` is the only compiled output dir; it is gitignored. Don't check it in.
- `lib/` (retrieved dependency jars) and `ivy-cache/` are Ivy output; both are gitignored. Don't check them in.
- `docs/` - project documentation.
- `examples/` is gitignored material to place code snippets to help coding agents - don't add it to commits.
- Run `ant test` after changing game logic; run `ant` after changing `build.xml` or packaging.
