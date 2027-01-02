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
if [ -n "${V9A_SUITE:-}" ]; then
    java -cp "$classes" com.cherryai.pilot.StreamChecks "$V9A_SUITE" "$classes/inputs.tsv" "$classes/controls.tsv"
    node --input-type=module - "$V9A_SUITE" "$classes/inputs.tsv" "$classes/controls.tsv" <<'JS'
import {readFileSync as read} from 'node:fs';
import assert from 'node:assert/strict';
import {cases} from '../v9b-evaluate.mjs';
const tasks=cases(read(process.argv[2]));
assert.equal(read(process.argv[3],'utf8'),tasks.map(t=>t.id+'\t'+t.prompt_sha256+'\n').join(''));
console.log('PASS JS and Java input parity',tasks.length);
import {createHash} from 'node:crypto';
import {referencePrompt} from '../finish-probe.mjs';
const prompt=referencePrompt(read(process.argv[2]));
const names=['reference','cap_one','cap_before','cap_at','cancel_first','context_pressure'];
assert.equal(read(process.argv[4],'utf8'),names.map((id,i)=>[id,[128,1,22,23,128,128][i],
    createHash('sha256').update(prompt.repeat(i===5?4:1)).digest('hex')].join('\t')+'\n').join(''));
console.log('PASS JS and Java six finish probe identities and caps');
JS
fi
