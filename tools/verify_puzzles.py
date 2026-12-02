#!/usr/bin/env python3
"""Independent check of the bundled puzzles, sharing no code with the Kotlin engine.

For every puzzle in app/src/main/assets/puzzles.json it checks that the stored solution is a complete,
valid board within the puzzle's limit, agrees with the clues, and is the ONLY completion (plain
backtracking written from the rule itself).  Usage: python3 tools/verify_puzzles.py
"""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))


def valid(n, cells):
    for i, v in enumerate(cells):
        if v == 0:
            continue
        for j in range(i + 1, len(cells)):
            if cells[j] == v and abs(i // n - j // n) + abs(i % n - j % n) <= v:
                return False
    return True


def count_solutions(n, k, cells, limit=2):
    cells = list(cells)

    def ok(i, v):
        r, c = divmod(i, n)
        for j, w in enumerate(cells):
            if w == v and j != i and abs(r - j // n) + abs(c - j % n) <= v:
                return False
        return True

    def go():
        best, opts = -1, None
        for i, v in enumerate(cells):
            if v:
                continue
            o = [x for x in range(1, k + 1) if ok(i, x)]
            if opts is None or len(o) < len(opts):
                best, opts = i, o
                if not o:
                    return 0
        if best < 0:
            return 1
        total = 0
        for x in opts:
            cells[best] = x
            total += go()
            cells[best] = 0
            if total >= limit:
                break
        return total

    return go()


def main():
    path = os.path.join(HERE, "..", "app", "src", "main", "assets", "puzzles.json")
    puzzles = json.load(open(path))
    bad = 0
    for p in puzzles:
        n, k = p["size"], p["max"]
        g = [int(x) for x in p["givens"].split(",")]
        s = [int(x) for x in p["solution"].split(",")]
        problems = []
        if len(g) != n * n or len(s) != n * n:
            problems.append("wrong length")
        if 0 in s or max(s) > k or not valid(n, s):
            problems.append("solution invalid")
        if any(a and a != b for a, b in zip(g, s)):
            problems.append("solution disagrees with clues")
        if count_solutions(n, k, g) != 1:
            problems.append("not unique")
        if problems:
            bad += 1
            print(p["id"], "FAILED:", ", ".join(problems))
    print(f"{len(puzzles) - bad}/{len(puzzles)} puzzles verified (valid solution, unique completion)")
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
