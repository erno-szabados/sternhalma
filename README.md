# Sternhalma

![Screenshot](docs/sternhalma.png)

An implementation of Sternhalma (Chinese checkers). 
Play hot-seat against a friend or against the computer (levels 1–3). 
The UI is localized in English, Hungarian, and German.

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

## Project layout

- `src/sternhalma/` — game source (board graph, game state, layout, UI, AI, evaluator)
- `test/sternhalma/` — JUnit tests
- `docs/` — project documentation, including the game rules (`RULES.md`)
