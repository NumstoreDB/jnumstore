# Release

1. `git submodule status` shows a Numstore commit that is pushed to
   `NumstoreDB/Numstore`. CI cannot check out an unpushed commit.
2. `./gradlew format build` passes.
3. Set the version in the `README.md` dependency line to `X.Y.Z`.
4. Commit and push to `main`. Wait for CI to pass on every platform.
5. Create the release: `gh release create vX.Y.Z --generate-notes`
6. Check that the `Publish` workflow passes and that `X.Y.Z` shows under
   Packages on GitHub. The `Check every platform is there` step lists the
   native libraries that went into the jar.
