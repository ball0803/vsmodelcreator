#!/usr/bin/env bash
# Launches the VSModelCreator desktop editor.
#
# Usage:
#   ./run.sh
#   ./run.sh -f path/to/model.json
#   ./run.sh -s path/to/shapes -t path/to/textures
set -euo pipefail

cd "$(dirname "$0")"

if [[ -z "${JAVA_HOME:-}" ]]; then
	for candidate in /usr/lib/jvm/java-21-openjdk /usr/lib/jvm/java-21-openjdk-amd64 /usr/lib/jvm/java-21-openjdk-x64; do
		if [[ -x "$candidate/bin/javac" ]]; then
			export JAVA_HOME="$candidate"
			break
		fi
	done
fi

if [[ -z "${JAVA_HOME:-}" || ! -x "$JAVA_HOME/bin/javac" ]]; then
	echo "A JDK 21 is required: set JAVA_HOME to a JDK 21 installation (with javac)." >&2
	exit 1
fi

# Run from an isolated snapshot of the runtime classpath so a concurrent Gradle build rewriting
# module/build/libs jars cannot break class loading in the running editor (e.g. on window close).
if [[ $# -gt 0 ]]; then
	exec ./gradlew :desktop:runIsolated --console=plain --args="$*"
else
	exec ./gradlew :desktop:runIsolated --console=plain
fi
