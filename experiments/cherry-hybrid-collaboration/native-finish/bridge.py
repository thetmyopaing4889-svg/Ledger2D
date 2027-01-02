"""Pinned, isolated extension to the stop experiment. Read only checkout."""
import argparse
import difflib
import hashlib
from pathlib import Path
from probe import modify, once, read_pin

KT = 'kotlin/java/com/google/ai/edge/litertlm/'
JNI = KT + 'jni/litertlm.cc'
SESSION = KT + 'Session.kt'
IO = 'runtime/engine/io_types.h'
TASKS = 'runtime/core/tasks.cc'
DETECTOR = 'runtime/components/stop_token_detector.h'
MGR = 'runtime/framework/resource_management/'
PINS = {
    JNI: '682602e301dbdd3aba100f768853bef07ef5cb936d251137b354abc4657a2329',
    IO: '8e0134a86094804dd2ecf842f3096a60fade51cfbbf5e1e05b4a563f44d49abb',
    SESSION: '6d2ccf00d274cd93ffb51c4a68380c97738d9a1ef316ba00d086209eab3de7f4',
    MGR+'serial_execution_manager.cc': 'dc2bd08d7781c289ac2c5166d0d76b084b8b92a485b25146a35ed84df58ee81a',
    MGR+'threaded_execution_manager.cc': '6a596e2bb2797e308beb0780462e9514f9493debbe3ff1208318b958fd47aea7',
    'runtime/engine/engine_settings.cc': 'e9d7f41eadfda08a3205a0a14c4784d7f6ac5c9d4aa83f473d150fcb97b6e90f',
}


def sources(root):
    inputs = {p: read_pin(root,p) for p in (TASKS,DETECTOR)}
    for path, pin in PINS.items():
        data = (root / path).read_bytes()
        if hashlib.sha256(data).hexdigest() != pin:
            raise ValueError('Unexpected source: ' + path)
        inputs[path] = data.decode()
    return inputs


def patch(inputs):
    # Preserve the strict boundary checks from probe.py. No text sentinel.
    tasks = modify(inputs[TASKS])
    detector = once(inputs[DETECTOR], ' private:\n  // Stores all added stop sequences.', '''  // Cherry lab V2. Only registered stops and match flags, never model text.
  // Report every match. A longer match may share the last ID with a singleton.
  std::vector<int> CherryStopEvidence() const {
    if (stop_token_found_.size() != 1 || !stop_token_found_[0] ||
        stop_sequences_storage_.empty() || stop_sequences_storage_.size() > 17 ||
        batch_item_match_progress_.size() != 1 ||
        batch_item_match_progress_[0].size() != stop_sequences_storage_.size()) {
      return {};
    }
    std::vector<int> data{2, static_cast<int>(stop_sequences_storage_.size())};
    bool matched = false;
    for (size_t i = 0; i < stop_sequences_storage_.size(); ++i) {
      const auto& seq = stop_sequences_storage_[i];
      if (seq.empty() || seq.size() > 32) return {};
      const int len = static_cast<int>(seq.size());
      const bool hit = batch_item_match_progress_[0][i] == len;
      matched |= hit;
      data.push_back(hit ? 1 : 0);
      data.push_back(len);
      for (int id : seq) {
        if (id < 0) return {};
        data.push_back(id);
      }
    }
    return matched ? data : std::vector<int>{};
  }

 private:
  // Stores all added stop sequences.''')
    tasks = once(tasks, '  // Flushes any remaining withheld text', '''  std::vector<int> CherryStopEvidence() const {
    return stop_token_detector_.CherryStopEvidence();
  }

  // Flushes any remaining withheld text''')
    tasks = once(tasks, '''    return Responses(TaskState::kDone);
  }

  // Finalize scores''', '''    const auto evidence = run_one_step->CherryStopEvidence();
    if (evidence.empty()) {
      return absl::FailedPreconditionError("Cherry: missing stop evidence.");
    }
    Responses terminal(TaskState::kDone);
    terminal.SetCherryStopEvidence(evidence);
    return terminal;
  }

  // Finalize scores''')
    io = once(inputs[IO], '  // Returns the task state.\n  const TaskState& GetTaskState()', '''  const std::vector<int>& CherryStopEvidence() const { return cherry_stop_; }
  void SetCherryStopEvidence(const std::vector<int>& data) { cherry_stop_ = data; }

  // Returns the task state.
  const TaskState& GetTaskState()''')
    io = once(io, '  TaskState task_state_;', '  TaskState task_state_;\n  std::vector<int> cherry_stop_;')
    jni = once(inputs[JNI], '  jmethodID on_done_mid = env->GetMethodID(callback_class, "onDone", "()V");',
               '''  jmethodID on_done_mid =
      env->GetMethodID(callback_class, "onCherryStopV2", "([I)V");
  if (on_done_mid == nullptr) {
    env->DeleteLocalRef(callback_class);
    return nullptr;
  }''')
    jni = once(jni, '        env->CallVoidMethod(callback_global, on_done_mid);', '''        const auto& evidence = responses->CherryStopEvidence();
        if (!evidence.empty() && evidence.size() <= 580) {
          const jsize n = static_cast<jsize>(evidence.size());
          jintArray packet = env->NewIntArray(n);
          if (packet != nullptr) {
            std::vector<jint> values(evidence.begin(), evidence.end());
            env->SetIntArrayRegion(packet, 0, n, values.data());
            if (!env->ExceptionCheck()) {
              env->CallVoidMethod(callback_global, on_done_mid, packet);
            }
            env->DeleteLocalRef(packet);
          }
        } else {
          jstring message = env->NewStringUTF("Cherry: missing native stop.");
          if (message != nullptr) {
            env->CallVoidMethod(callback_global, on_error_mid, static_cast<jint>(9), message);
            env->DeleteLocalRef(message);
          }
        }''')
    jni = once(jni, """  auto task_controller =
      session->RunDecodeAsync(CreateSessionStreamCallback(env, jvm, callback));""", """  auto stream = CreateSessionStreamCallback(env, jvm, callback);
  if (env->ExceptionCheck() || !stream) return;
  auto task_controller = session->RunDecodeAsync(std::move(stream));""")
    jni = once(jni, """  auto status = session->GenerateContentStream(
      contents, CreateSessionStreamCallback(env, jvm, callback));""", """  auto stream = CreateSessionStreamCallback(env, jvm, callback);
  if (env->ExceptionCheck() || !stream) return;
  auto status = session->GenerateContentStream(contents, std::move(stream));""")
    kt = once(inputs[SESSION], '    override fun onDone() {\n      finish { callback.onDone() }', '''    fun onCherryStopV2(evidence: IntArray) {
      finish {
        if (callback is CherryStopCallback && evidence.size in 5..580) {
          callback.onCherryStopV2(evidence)
        } else {
          callback.onError(IllegalStateException("Cherry stop callback unavailable"))
        }
      }
    }

    override fun onDone() {
      finish { callback.onDone() }''')
    kt += '''
/** Only for the unminified Cherry Session lab. */
interface CherryStopCallback : ResponseCallback {
  fun onCherryStopV2(evidence: IntArray)
}
'''
    return {DETECTOR: detector, TASKS: tasks, IO: io, JNI: jni, SESSION: kt}


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('checkout', type=Path)
    src = sources(parser.parse_args().checkout)
    for path, text in patch(src).items():
        print(''.join(difflib.unified_diff(src[path].splitlines(True), text.splitlines(True),
                                           'a/'+path, 'b/'+path)), end='')
