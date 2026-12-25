#!/usr/bin/env bash
# Prints the exact ecosystem state available to the build (runs inside CI).
set -uo pipefail
M=https://repo1.maven.org/maven2
G=https://dl.google.com/dl/android/maven2

sec() { printf '\n===== %s =====\n' "$1"; }
tailv() { grep -oE '<version>[^<]+</version>' | sed 's/<[^>]*>//g' | tail -"${1:-8}"; }

sec "kotlin-gradle-plugin (latest)"
curl -s "$M/org/jetbrains/kotlin/kotlin-gradle-plugin/maven-metadata.xml" | tailv 10

sec "compose-gradle-plugin (latest)"
curl -s "$M/org/jetbrains/compose/compose-gradle-plugin/maven-metadata.xml" | tailv 10

sec "compose 1.13.0 gradle plugin pom (kotlin compatible)"
curl -s "$M/org/jetbrains/compose/compose-gradle-plugin/1.13.0/compose-gradle-plugin-1.13.0.pom" | grep -E 'artifactId|version' | head -30

sec "compose runtime / ui artifact latest"
for a in runtime/runtime ui/ui; do echo "-- $a"; curl -s "$M/org/jetbrains/compose/$a/maven-metadata.xml" | grep -oE '<release>[^<]+</release>'; done

sec "ui-desktop 1.13.0 pom dependencies"
curl -s "$M/org/jetbrains/compose/ui/ui-desktop/1.13.0/ui-desktop-1.13.0.pom" | grep -E 'groupId|artifactId|version|scope' | head -40

sec "ui-skiko artifacts"
for a in ui-skiko ui-skiko-desktop; do echo -n "$a: "; curl -s -o /dev/null -w '%{http_code}\n' "$M/org/jetbrains/compose/ui/$a/1.13.0/$a-1.13.0.pom"; done

sec "AGP versions"
curl -s "$G/com/android/tools/build/gradle/maven-metadata.xml" | tailv 12

sec "gradle current"
curl -s https://services.gradle.org/versions/current | grep -E '"version"|"downloadUrl"' | head -4

sec "kotlinx-coroutines latest"
curl -s "$M/org/jetbrains/kotlinx/kotlinx-coroutines-core/maven-metadata.xml" | tailv 4

sec "toolchain"
java -version 2>&1; ls "$ANDROID_HOME/platforms" 2>/dev/null; ls "$ANDROID_HOME/build-tools" 2>/dev/null

sec "AGP kmp-library plugin marker"
curl -s "$G/com/android/kotlin/multiplatform/library/com.android.kotlin.multiplatform.library.gradle.plugin/maven-metadata.xml" | tailv 6

sec "compose 1.13.0 runtime pom (kotlin requirement)"
curl -s "$M/org/jetbrains/compose/runtime/runtime/1.13.0/runtime-1.13.0.pom" | grep -E 'artifactId|version' | head -12

sec "kotlin 2.4.20 exists?"
curl -s -o /dev/null -w '%{http_code}\n' "$M/org/jetbrains/kotlin/kotlin-gradle-plugin/2.4.20/kotlin-gradle-plugin-2.4.20.pom"

sec "compose 1.13.0 plugin marker"
curl -s -o /dev/null -w '%{http_code}\n' "https://plugins.gradle.org/m2/org/jetbrains/compose/org.jetbrains.compose.gradle.plugin/1.13.0/org.jetbrains.compose.gradle.plugin-1.13.0.pom"
