# Release

Releases go to Maven Central. A version on Central is permanent: it can
not be deleted or replaced.

1. `git submodule status` shows a Numstore commit that is pushed to
   `NumstoreDB/Numstore`. CI cannot check out an unpushed commit.
2. `./gradlew format build` passes.
3. Set the version in the `README.md` dependency line to `X.Y.Z`.
4. Commit and push to `main`. Wait for CI to pass on every platform.
5. Create the release: `gh release create vX.Y.Z --generate-notes`
6. Check that the `Publish` workflow passes. The `Check every platform is
   there` step lists the native libraries that went into the jar. The
   version shows on https://central.sonatype.com/artifact/org.numstore/jnumstore
   after 10-30 minutes.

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

If `X.Y.Z` already shows on Maven Central, you can not publish it again.
Release `X.Y.Z+1` instead. If the upload failed or did not release, check
Deployments on central.sonatype.com and drop the failed deployment before
you try again.

## Manual release

Needs `mavenCentralUsername`, `mavenCentralPassword`, `signingInMemoryKey`
and `signingInMemoryKeyPassword` in `~/.gradle/gradle.properties`. A local
build only bundles the native library for this machine, so pass a directory
with every platform (see `build.gradle`):

```sh
./gradlew publishToMavenCentral -PnativeLibsDir=natives -Pversion=X.Y.Z
```

This uploads only. Check the upload under Deployments on
central.sonatype.com, then click Publish.

## CI secrets

The `Publish` workflow needs these repository secrets:
`MAVEN_CENTRAL_USERNAME`, `MAVEN_CENTRAL_PASSWORD`, `SIGNING_KEY` (the
armored private key, line breaks kept), `SIGNING_KEY_PASSWORD`.
