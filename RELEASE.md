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

## If the release fails

The `Publish` workflow builds the tagged commit. A fix on `main` does not
change what the tag points to, so you usually move the tag too.

1. Find the failure: `gh run list --workflow=publish.yml`, then
   `gh run view <run-id> --log-failed`.
2. If the failure is transient (runner, network, GitHub outage) and needs no
   code change, re-run it on the same commit:
   `gh run rerun <run-id> --failed`
3. Otherwise delete the release and its tag:

   ```sh
   gh release delete vX.Y.Z --cleanup-tag --yes
   git tag -d vX.Y.Z 2>/dev/null; git fetch --prune --prune-tags
   ```

4. Fix the problem, commit, push to `main` and wait for CI to pass.
5. Create the release again: `gh release create vX.Y.Z --generate-notes`

If the publish step got as far as uploading `X.Y.Z`, GitHub Packages rejects
a second upload of the same version (409 Conflict). Delete that version
first, or release `X.Y.Z+1` instead:

```sh
gh api /orgs/NumstoreDB/packages/maven/com.numstore.jnumstore/versions \
  --jq '.[] | "\(.id) \(.name)"'
gh api -X DELETE /orgs/NumstoreDB/packages/maven/com.numstore.jnumstore/versions/<version-id>
```

Deleting a package version needs a token with `delete:packages`
(`gh auth refresh -s read:packages,delete:packages`).
