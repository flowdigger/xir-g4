# xir-g4

[![Build](https://github.com/flowdigger/xir-g4/actions/workflows/ci.yml/badge.svg)](https://github.com/flowdigger/xir-g4/actions/workflows/ci.yml)
[![Release](https://github.com/flowdigger/xir-g4/actions/workflows/release.yml/badge.svg)](https://github.com/flowdigger/xir-g4/actions/workflows/release.yml)
[![Coverage CI](https://github.com/flowdigger/xir-g4/actions/workflows/coverage.yml/badge.svg)](https://github.com/flowdigger/xir-g4/actions/workflows/coverage.yml)
[![CodeQL](https://github.com/flowdigger/xir-g4/actions/workflows/codeql.yml/badge.svg)](https://github.com/flowdigger/xir-g4/actions/workflows/codeql.yml)
[![Dependency Check](https://github.com/flowdigger/xir-g4/actions/workflows/dependency-check.yml/badge.svg)](https://github.com/flowdigger/xir-g4/actions/workflows/dependency-check.yml)
[![SpotBugs Security](https://github.com/flowdigger/xir-g4/actions/workflows/spotbugs-security.yml/badge.svg)](https://github.com/flowdigger/xir-g4/actions/workflows/spotbugs-security.yml)
[![Coverage](https://codecov.io/gh/flowdigger/xir-g4/graph/badge.svg?branch=main)](https://codecov.io/gh/flowdigger/xir-g4?branch=main)
[![Maven Central](https://img.shields.io/maven-central/v/org.flowdigger/xir-g4.svg)](https://search.maven.org/artifact/org.flowdigger/xir-g4)
[![License](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)
[![Java](https://img.shields.io/badge/java-21+-green.svg)](https://www.oracle.com/java/)
[![Gradle](https://img.shields.io/badge/gradle-9.5+-blue.svg)](https://gradle.org/)

ANTLR Grammar -> Model -> AST Classes core library.
The AST writer emits XIR 1 XDM sequences.

Focus v0.1:
- Java 21
- TDD-first slices
- deterministic model output
- direct parse-tree pipeline entry via mapper interface

## Position in XIR spine

- **Problem solved**: derive structural models from ANTLR grammars with deterministic output.
- **Relation to XIR**: bridges observation artifacts into derivable XIR model/AST structures.
- **Why it matters**: connects extraction layer to lineage, governance, and knowledge applications.

```text
Structured Knowledge -> XIR -> Observation -> Derivation -> Knowledge -> Applications
```

Next repository in reading path: [example-lineage-plsql](https://github.com/flowdigger/example-lineage-plsql).

## Architecture

```text
ANTLR ParseTree --(ParseTreeToGrammarModelMapper)--> GrammarModel --(AstClassDeriver)--> AstModel --(AstXirWriter)--> XIR text
```

## Implemented derivation rules

From `flowdigger/papers/ANTLR_G4_to_AST_Classes_Spec.md`:
- Rule 1: parser rule -> class
- Rule 2: labels -> named `rel` relationships
- Rule 3: cardinalities (`1`, `?`, `*`, `+`)
- Rule 4: top-level alternatives -> `isa` inheritance
- Rule 5: literals ignored, literal-only rules dropped

## Run tests

```sh
./gradlew test
```

## Maven Central publishing

Local prereqs:

1. `mavenCentralUsername` + `mavenCentralPassword` in `~/.gradle/gradle.properties`
2. Signing key configured (`signingKey` + `signingPassword`, optional `signingKeyId`) or local `gpg` keyring
3. Release version (remove `-SNAPSHOT`)

Example `~/.gradle/gradle.properties`:

```properties
mavenCentralUsername=YOUR_MAVEN_CENTRAL_TOKEN_USERNAME
mavenCentralPassword=YOUR_MAVEN_CENTRAL_TOKEN_PASSWORD
signingKey=YOUR_ASCII_ARMORED_PRIVATE_KEY
signingPassword=YOUR_SIGNING_KEY_PASSPHRASE
signingKeyId=YOUR_GPG_KEY_ID
```

Build publishable central bundle:

```bash
./gradlew clean packageCentralBundle
```

## Run tiny demo

```sh
./gradlew run
```

Expected output shape:

```xir
(?xdm)
(class Assignment)
(rel Assignment target Identifier 1)
(rel Assignment value Expression 1)
```

`(?xdm)` declares that the top-level class and relationship elements form a
sequence, including when the model is empty. Values requiring quoting are
escaped according to XIR 1 rather than XML or Java escape rules. See the
[XIR 1 specification](https://flowdigger.github.io/xir-starter-kit/spec/XIR-1-Specification/).

## Next iterations

1. Add concrete `ANTLRv4Parser` parse-tree mapper implementation.
2. Add duplicate-relation dedup and conflict diagnostics.
3. Add `ref` derivation strategy hooks.
