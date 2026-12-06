# Sternhalma - Rules

## Objective

Race all of your pieces across the hexagram-shaped board into **home** - the
corner triangle opposite your starting corner - before the opponent does.
The first player to get all their pieces into home wins.

## Setup

- Two sides: **Blue** starts on the top tip triangle, **Red** on the opposite
  (bottom) tip. Each side is played by a human (hot-seat) or by the computer
  (levels 1-3).
- Each side has **10 pieces**, placed on their own tip triangle.
- Each player's home is the **opponent's** starting corner (this project follows
  the "hop across" variation).
- The board is 121 holes: a 61-hole central hexagon plus six 10-hole tip triangles.
- **Blue moves first**; after that, turns alternate.

## How to move

A single move is either:

1. **A single step** to an adjacent empty hole, or
2. **A chain of hops** - jumping over an adjacent occupied hole (own or
   opponent's) to the empty hole directly beyond it in the same line. Hops may
   change direction at each landing, and the chain may be stopped at any
   landing (it is not mandatory to make as many hops as possible).

Constraints:

- A move is **either** a step **or** a hop chain - never a combination.
- Pieces hopped over are **not captured** and remain in play.
- Hopping is optional; choosing not to hop or to stop early can be useful to
  impede the opponent.

## Winning

The first player to get all 10 pieces into their home triangle wins.
Either side may also **resign**, which immediately awards the win to the
opponent. The game ends as soon as a winner is decided.
