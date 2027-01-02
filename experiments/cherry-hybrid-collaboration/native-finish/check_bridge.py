"""Compile the modified JNI terminal block against a real JVM and the Java lab decoder."""
import argparse
from pathlib import Path
import subprocess
import tempfile
from bridge import sources, patch, JNI, IO, MGR, DETECTOR
from probe import between, ROOT, cpp_only, read_pin


def main():
    p = argparse.ArgumentParser()
    p.add_argument('checkout', type=Path)
    p.add_argument('include', type=Path, help='JDK include folder')
    args = p.parse_args()
    original = sources(args.checkout)
    updated = patch(original)
    for kind in ['serial', 'threaded']:
        manager = original[MGR+kind+'_execution_manager.cc']
        for part in ['session_config.GetStopTokenIds()', 'callback(std::move(responses));',
                     'FinishTaskAndLogErrors(task_id, std::move(responses), std::move(callback))',
                     'responses = Responses(TaskState::kCancelled)']:
            if part not in manager:
                raise ValueError('Review '+kind+' response path')
    jni = updated[JNI]
    methods = between(jni, '  jmethodID on_done_mid =', '  env->DeleteLocalRef(callback_class);\n\n  ScopedGlobalRef')
    terminal = between(jni, '        const auto& evidence = responses->CherryStopEvidence();', '        // Deletes the global reference')
    members = between(updated[IO], '  const std::vector<int>& CherryStopEvidence()', '  // Returns the task state.')
    # Use the pinned runtime's real token matcher, including all active suffix matches.
    detector = cpp_only(updated[DETECTOR])+'\n'+cpp_only(read_pin(args.checkout,'runtime/components/stop_token_detector.cc'))
    stubs = (ROOT/'trial.cc.in').read_text().split('@detector@')[0]
    # Real JNI callback branch, with stand-ins for the response move and status.
    cpp = stubs+detector+'''
#include <jni.h>
#include <utility>
struct Response {
  std::vector<int> cherry_stop_;
''' + members + '''
};
extern "C" JNIEXPORT void JNICALL Java_com_cherryai_pilot_JniTrial_send(
    JNIEnv* env, jclass, jobject callback_global, jint id, jboolean cancel) {
  jclass callback_class = env->GetObjectClass(callback_global);
''' + methods.replace("return nullptr;", "return;") + '''
  env->DeleteLocalRef(callback_class);
  if (env->ExceptionCheck()) return;
  if (cancel) {
    env->CallVoidMethod(callback_global, on_error_mid, static_cast<jint>(1), nullptr);
    return;
  }
  // 1, 106 and 50 are reported file IDs. Additional test sequences are
  // deliberately synthetic. They do not resolve the 14 file strings.
  litert::lm::StopTokenDetector detector(1);
  auto add=[&](std::vector<int> ids) {
    assert(detector.AddStopTokenSequence(ids)==absl::OkStatus());
  };
  auto feed=[&](int token) {
    assert(detector.ProcessTokens(std::vector<int>{token})==absl::OkStatus());
  };
  if (id == 205) add({700,106});
  add({1}); add({106});
  if (id != 203) add({50});
  if (id == 92) add({92});
  if (id == 201 || id == 204) add({700,701});
  if (id == 202) add({700,106});
  if (id==1 || id==50 || id==106) {
    // Fourteen invented two-token sequences including one shared suffix.
    for(int i=0; i<14; ++i) add({900+i,106});
    add({106});  // The upstream detector deduplicates exact copies.
  }
  feed(106);
  assert(!detector.CherryStopEvidence().empty());
  detector.ResetBatch(1);
  assert(detector.CherryStopEvidence().empty());
  if (id == 201 || id == 202 || id == 204 || id == 205) {
    feed(700);
    if(id != 204)feed(id==201?701:106);
  } else if(id>0) {
    feed(id==203?106:id);
  }
  const auto detected=detector.CherryStopEvidence();
  if(id==1 || id==50 || id==106)assert(detected.size()==67 && detected[1]==17);
  if(id==201)assert(detected.size()==15 && detected[11]==1 && detected[12]==2);
  if(id==202)assert(detected.size()==15 && detected[5]==1 && detected[11]==1);
  if(id==205)assert(detected.size()==15 && detected[2]==1 && detected[9]==1);
  if(id==204)assert(detected.empty());
  Response first;
  first.SetCherryStopEvidence(detected);
  Response moved = std::move(first);
  auto* responses = &moved;
''' + terminal + '''
}
'''
    with tempfile.TemporaryDirectory() as tmp:
        build = Path(tmp)
        lib = build/'bridge.so'
        subprocess.run(['g++', '-std=c++20', '-fPIC', '-shared', '-Wall', '-Werror', '-Wno-sign-compare',
                        '-I'+str(args.include), '-I'+str(args.include/'linux'),
                        '-x', 'c++', '-', '-o', lib], input=cpp, text=True, check=True)
        api = 'package com.google.ai.edge.litertlm; public interface '
        (build/'ResponseCallback.java').write_text(api+'ResponseCallback {void onNext(String s);void onDone();void onError(Throwable e);}')
        (build/'CherryStopCallback.java').write_text(api+'CherryStopCallback extends ResponseCallback {void onCherryStopV2(int[] packet);}')
        lab = ROOT.parent/'v9b-lab/app/src/main/java/com/cherryai/pilot'
        subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',build,
                        *build.glob('*.java'),ROOT/'StopReceiver.java',ROOT/'JniTrial.java',
                        lab/'DecodeBudget.java',lab/'DecodeStream.java',lab/'V9Decision.java'],check=True)
        jvm = ['java','-Xcheck:jni','-cp',build,'com.cherryai.pilot.JniTrial',lib]
        subprocess.run(jvm,check=True)
        subprocess.run(['node', ROOT/'route-check.mjs', *jvm, 'fixture'],check=True,timeout=30)


if __name__ == '__main__':
    main()
