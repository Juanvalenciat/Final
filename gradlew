#!/usr/bin/env sh
set -eu
VERSION=8.9
BOOTSTRAP_DIR="${GRADLE_USER_HOME:-$HOME/.gradle}/ximba-bootstrap"
GRADLE_HOME="$BOOTSTRAP_DIR/gradle-$VERSION"
if [ ! -x "$GRADLE_HOME/bin/gradle" ]; then
  mkdir -p "$BOOTSTRAP_DIR"
  ZIP="$BOOTSTRAP_DIR/gradle-$VERSION-bin.zip"
  echo "Descargando Gradle $VERSION..."
  curl -fL "https://services.gradle.org/distributions/gradle-$VERSION-bin.zip" -o "$ZIP"
  unzip -oq "$ZIP" -d "$BOOTSTRAP_DIR"
  rm -f "$ZIP"
fi
exec "$GRADLE_HOME/bin/gradle" "$@"
