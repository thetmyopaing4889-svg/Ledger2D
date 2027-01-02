"""Test a lab-only LiteRT-LM source change. Never overwrite a source checkout."""
import argparse
import difflib
import hashlib
from pathlib import Path
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parent
PINS = {
    'runtime/core/tasks.cc': '316e674b589d8937b3b96e4606070b9cd2b8ed3223506b704126947e2af58078',
    'runtime/components/stop_token_detector.h': '95aceed77db41c8383a08c942af56066a8d962cf27838b31c0fbf557b50872a9',
    'runtime/components/stop_token_detector.cc': '687196090f9df6322983550b2c14aa0d1e72fc5eac8cc6ccf3e1db1736cfad5a',
}


def read_pin(checkout, path):
    data = (checkout / path).read_bytes()
    if hashlib.sha256(data).hexdigest() != PINS[path]:
        raise ValueError(f'Unexpected LiteRT-LM source: {path}')
    return data.decode()


def once(text, old, new):
    if text.count(old) != 1:
        raise ValueError(f'Expected one occurrence of {old}')
    return text.replace(old, new)


def modify(source):
    # The lab uses only the streaming Session path, with one candidate.
    state = '  bool first_decode_step_timed = false;'
    source = once(source, state, '''  // Cherry isolated stop experiment. Do not ship as a general runtime.
  bool cherry_detector_stop = false;
''' + state)
    edge = '                   current_step, max_num_tokens, max_output_tokens)) {'
    source = once(source, edge, edge + '''
      cherry_detector_stop = *all_done && benchmark_decode_token_count == 0 &&
                             num_output_candidates == 1 && num_decode_steps > 0 &&
                             num_decode_steps < max_output_tokens &&
                             current_step < max_num_tokens;''')
    terminal = '''    if (executor.GetCurrentStep().value() >= max_num_tokens) {
      return Responses(TaskState::kMaxNumTokensReached);
    }
    return Responses(TaskState::kDone);'''
    return once(source, terminal, '''    if (cancelled != nullptr && cancelled->load(std::memory_order_acquire)) {
      return absl::CancelledError("Process cancelled.");
    }
    ABSL_ASSIGN_OR_RETURN(int final_step, executor.GetCurrentStep());
    if (final_step >= max_num_tokens) {
      return Responses(TaskState::kMaxNumTokensReached);
    }
    // Flush or custom sampling can change the position after the decision.
    if (!cherry_detector_stop || final_step <= executor_step_before_decode ||
        final_step - executor_step_before_decode >= max_output_tokens) {
      return absl::FailedPreconditionError("Cherry: stop not established.");
    }
    return Responses(TaskState::kDone);''')


def between(text, start, end):
    a = text.index(start)
    return text[a:text.index(end, a)]


def cpp_only(text):
    return '\n'.join(line for line in text.splitlines()
                     if not line.startswith('#include "'))


def trial(source):
    # Compile the actual decision and return branches, with a stub executor.
    state = between(source, '  bool cherry_detector_stop', '  bool first_decode_step_timed') \
        if 'bool cherry_detector_stop' in source else ''
    decision = between(source, '    if (ShouldStop(*all_done', '\n  }\n\n  {')
    finish = between(source, '  if (is_streaming) {\n    if (',
                     '  // Finalize scores for non-streaming custom sampling.')
    return state + '\n  do {\n' + decision + '''
    return Result::running;
  } while (false);
''' + finish + '\n  std::abort();\n'


def main():
    p = argparse.ArgumentParser()
    p.add_argument('checkout', type=Path)
    p.add_argument('--diff', action='store_true', help='print the lab patch only')
    args = p.parse_args()
    path = 'runtime/core/tasks.cc'
    original = read_pin(args.checkout, path)
    changed = modify(original)
    if args.diff:
        print(''.join(difflib.unified_diff(original.splitlines(True), changed.splitlines(True),
                                           'a/' + path, 'b/' + path)), end='')
        return
    detector = '\n'.join(cpp_only(read_pin(args.checkout, name))
                         for name in PINS if name != path)
    stop = between(original, 'bool ShouldStop(', '\n}') + '\n}'
    test = (ROOT / 'trial.cc.in').read_text()
    for key, code in [('detector', detector), ('should_stop', stop),
                      ('stock', trial(original)), ('probe', trial(changed))]:
        test = once(test, '@' + key + '@', code)
    with tempfile.TemporaryDirectory() as tmp:
        exe = Path(tmp) / 'trial'
        subprocess.run(['g++', '-std=c++20', '-O1', '-Wall', '-Wno-sign-compare',
                        '-x', 'c++', '-', '-o', exe], input=test, text=True, check=True)
        subprocess.run([exe], check=True)


if __name__ == '__main__':
    main()
