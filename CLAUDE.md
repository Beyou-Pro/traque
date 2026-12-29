# Wyverncraft

Hunting mod for Minecraft 1.21.1 (NeoForge, Java 21). Commands are in `README.md`, how the code works is in `docs/guide/README.md` (in French).

## Before a pull request

- `./gradlew build` and `./gradlew runGameTestServer`.
- If `tools/`, the assets or the hub changed: `python tools/check_assets.py` (needs `tools/requirements.txt`). Pictures and models that a script
  makes are changed in the script, not by hand.

## Making a release

Merging a new `mod_version` into `main` **publishes a public release**: `.github/workflows/tests.yml` runs the tests, then creates the tag
`vX.Y.Z` and the release with the jars.

- To release: increase `mod_version` in `gradle.properties`, in the pull request, and nothing else. The version in the jar comes from there.
- Never create a tag or a release by hand: a version that already has its tag is not published.
- The `version` check of the pull request fails when the number is already taken, and says which one to take. It is not run again when another
  pull request changes: run it again before merging.
- Not meant to be released: leave `mod_version` as it is.
- Tests failed on `main`: nothing was published. Merge a fix with the same `mod_version`.
- One version at a time: wait for its release before merging the next one, or it may be skipped.
- The notes are the titles of the pull requests merged since the last release: write them for players.
- To check: `gh run list -b main -L 1`, then `gh release view vX.Y.Z`.
