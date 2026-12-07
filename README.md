# Sternhalma

![Screenshot](docs/sternhalma.png)

An implementation of Sternhalma (Chinese checkers). 
Play hot-seat against a friend or against the computer (levels 1–3). 
The UI is localized in English, Hungarian, and German.

Features:
- Sci-fi themed board with UFO pieces and a scrolling starfield background
- Computer opponents with personalities that banter during play (toggleable)
- Self-naming for player sides; persona names shown in status messages

## Requirements to Run

- JRE 8 or newer

## Requirements to Build

- JDK 8 or newer
- Apache Ant
- Ivy (at `/usr/share/java/ivy.jar`) for test dependencies (JUnit 4.13.2, resolved automatically)

## Build

```sh
ant          # compile and package build/sternhalma-<version>.jar
```

## Run

```sh
java -jar build/sternhalma-<version>.jar
```

## Test

```sh
ant test    # headless JUnit tests; no display needed
```

## Debian package

```sh
ant deb     # build/sternhalma-<version>_amd64.deb (bundled JRE, no Java needed on target)
```

## Project layout

- `src/sternhalma/` — game source (board graph, game state, layout, UI, AI, evaluator, banter engine)
- `test/sternhalma/` — JUnit tests
- `docs/` — project documentation, including the game rules (`RULES.md`)
