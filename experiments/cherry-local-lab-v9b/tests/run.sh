#!/usr/bin/env bash
# JVM-only unit checks. The real Android build must use the actual library.
set -euo pipefail
cd "$(dirname "$0")/.."
classes=$(mktemp -d)
trap 'rm -rf "$classes"' EXIT
cat > "$classes/ResponseCallback.java" <<'JAVA'
package com.google.ai.edge.litertlm;
public interface ResponseCallback {
    void onNext(String part);
    void onDone();
    void onError(Throwable throwable);
}
JAVA
j=app/src/main/java/com/cherryai/pilot
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d "$classes" \
    "$classes/ResponseCallback.java" "$j"/{V9Decision,Suite,LabProtocol,TaskFlow,DecodeStream,DecodeBudget,FinishProbe}.java tests/*.java
java -cp "$classes" com.cherryai.pilot.LabChecks
java -cp "$classes" com.cherryai.pilot.StreamChecks
