# Releasing

Releases are made with the `maven-release-plugin` and published to Maven Central
by the `central-publishing-maven-plugin`. Both are configured in the root `pom.xml`.

## Prerequisites

- Write access to the repository and a clean checkout of `master` that is up to date with `origin`.
- JDK 17 or later and Maven 3.6 or later (enforced by the `release` profile).
- A GPG key for signing; the `release` profile runs `maven-gpg-plugin` (`sign`) in the `verify` phase.
  Run `release:perform` without `-B`: in batch mode the plugin does not let gpg ask for the passphrase, and signing
  fails with "No pinentry" unless the agent already has it.
  The public key must be published on a key server, because Central validates the signatures against public key servers.
- A Central Portal user token in `~/.m2/settings.xml` under the server id `central`
  (`publishingServerId` in the pom), and a verified namespace `de.hilling.lang.metamodel` on the Central Portal.
- The pull request CI job "Release rehearsal" is green: it runs `mvn -B -Prelease -Dgpg.skip verify`
  (release profile, no signing, no deploy).

## Commands

Check the release build locally without signing or deploying:

```
mvn -B -Prelease -Dgpg.skip clean verify
```

Prepare and perform the release:

```
mvn -B release:prepare
mvn release:perform
```

- `release:prepare` sets the release version, commits, tags and moves to the next `-SNAPSHOT` version.
  It asks for (or accepts as parameters) the release version, the tag name and the next development version.
  The tag name defaults to `metamodel-generator-<version>`, as in the existing tags.
- `release:perform` checks out the tag and runs the goal `deploy` with the `release` profile
  (`goals`, `useReleaseProfile` and `releaseProfiles` in the pom).
  The Central plugin bundles the artifacts of `metamodel-generator`, `api` and `processor`,
  uploads the bundle and, because `autoPublish` is `true`, publishes it without a manual step in the Central Portal.
  The `integration-tests` module is not published.
- If `release:perform` fails before the upload, for example while signing, run it again. The tag and
  `release.properties` are still there, so `release:prepare` is not needed again.
- If `release:prepare` fails or the release is abandoned, `mvn release:rollback` and `mvn release:clean`
  restore the working copy. A tag that has already been pushed must be removed by hand.

### Release candidates

A major version starts with a release candidate, for example `3.0.0-RC1`. `release:prepare` would suggest the final
version, so pass the versions explicitly and stay on the same `-SNAPSHOT` version:

```
mvn -B release:prepare -DreleaseVersion=3.0.0-RC1 -DdevelopmentVersion=3.0.0-SNAPSHOT
mvn release:perform
```

The next candidate is `3.0.0-RC2`, the final release `3.0.0`. A published version, candidates included, cannot be
changed or removed on Maven Central.

## Check on Maven Central afterwards

- The deployment in the [Central Portal](https://central.sonatype.com/publishing/deployments) is in state `PUBLISHED`.
  If it is not, the portal shows the validation errors there.
- `https://repo.maven.apache.org/maven2/de/hilling/lang/metamodel/` lists the new version for
  `metamodel-generator`, `api` and `processor`, and does not list `integration-tests` for it.
  Search indexes (search.maven.org, badge in the README) may lag behind by some time.
- Each published version contains the jar, `-sources.jar`, `-javadoc.jar`, the `.pom` and the `.asc` signatures.
- The git tag exists on GitHub and `master` carries the next `-SNAPSHOT` version.
- A test project can resolve the new `api` and `processor` versions from Central.
