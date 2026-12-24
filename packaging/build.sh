#!/usr/bin/env bash
# Run from repo root on Linux with JDK 25, Maven, curl, unzip and NSIS 3.11.
# Optional offline inputs: NARRA_JARS (Maven repository), NARRA_RUNTIME_ZIP.
set -eu
root=$PWD
if [ -z "${NARRA_JARS:-}" ];then
  bash mvnw -B clean verify
  NARRA_JARS="$HOME/.m2/repository"
fi
mkdir -p target
work=$(mktemp -d "$root/target/windows.XXXXXX")
mkdir "$work/app" "$work/classes"
for dep in mariadb-java-client-3.5.7 pdfbox-3.0.8 fontbox-3.0.8 pdfbox-io-3.0.8 commons-logging-1.4.0; do
  cp "$(find "$NARRA_JARS" -name "$dep.jar" -print -quit)" "$work/app/"
done
fx=$(find "$NARRA_JARS" -name 'javafx-*-25.0.2-linux.jar' | paste -sd:)
javac --release 25 -encoding UTF-8 --module-path "$fx:$work/app" -d "$work/classes" $(find src/main/java -name '*.java')
cp -r src/main/resources/. "$work/classes/"
jar --create --file "$work/app/Narra.jar" --main-class io.github.ycerdari.narra.DesktopLauncher -C "$work/classes" .
java -Djava.awt.headless=true -cp "$work/classes" packaging/Icon.java src/main/resources/io/github/ycerdari/narra/assets/identity.png "$work/Narra.ico"
cp packaging/*.nsi LICENSE.md SECURITY.md THIRD-PARTY-NOTICES.md CHANGELOG.md README.md "$work/"
cd "$work"
zulu=zulu25.38.201-ca-fx-jre25.0.5.1-win_x64
if [ -z "${NARRA_RUNTIME_ZIP:-}" ];then
  curl -fsSL --retry 2 "https://cdn.azul.com/zulu/bin/$zulu.zip" -o fx.zip
  NARRA_RUNTIME_ZIP=fx.zip
fi
echo "9d166109c293bc26a8cfd2f9a0d7014c4f70d75ff0da8896c48448a4bbf7e0c9  $NARRA_RUNTIME_ZIP" | sha256sum -c -
unzip -q "$NARRA_RUNTIME_ZIP"
mv "$zulu" runtime
test -f runtime/bin/javaw.exe
grep -q javafx.controls runtime/release
makensis -V2 Launcher.nsi
makensis -V2 Installer.nsi
sha256sum Narra-Setup-x64.exe
echo "Windows package: $work/Narra-Setup-x64.exe"
