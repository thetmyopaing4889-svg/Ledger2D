"""Stage the source of an offline Android variant separately from the shipped lab."""
import argparse
from pathlib import Path
import shutil
from probe import ROOT, once


def stage(destination):
    src = ROOT.parent/'v9b-lab'
    main = Path('app/src/main/java/com/cherryai/pilot')
    activity = main/'LabActivity.java'
    s = (src/activity).read_text()
    verify = 'suite.verify(in,null,()->cancelled);'
    if s.count(verify) != 2 or s.count('infer(engine,') != 2:
        raise ValueError('Check both model pin verification sites')
    s = once(s, 'DecodeStream result;', 'StopReceiver result;')
    s = once(s, 'result=new DecodeStream(', 'result=new StopReceiver(')
    s = once(s,'        return result.outcome(cancelled,expired);','''        // Both callers verified suite and model bytes before opening the engine.
        DecodeStream.Outcome observed=result.outcome(cancelled,expired);
        DecodeStream.Outcome checked=result.finishLab(
            V9Decision.MODEL_SHA256.equals(suite.modelHash),measure.budget,cancelled,expired);
        row.put("observed_frame",observed.frame);
        if(!cancelled && !expired && "done".equals(checked.transport)) {
            int[] packet=result.diagnosticPacket();
            row.put("stop_packet_v2",Arrays.toString(packet));
            row.put("candidate_id",StopReceiver.candidateId(packet));
        }
        return checked;''')
    s = s.replace('V9b.3','V9c.1').replace('V9b','V9c').replace('cherry-v9b-', 'cherry-v9c-')
    s = s.replace('LiteRT-LM 0.21.0','LiteRT-LM 0.21.0 Cherry V2')
    # Existing finish:"unknown" stays intact. No observer can mint a live receipt.
    gradle = (src/'app/build.gradle.kts').read_text()
    gradle = once(gradle,'com.cherryai.pilot.offline.v9b','com.cherryai.pilot.offline.v9c')
    gradle = once(gradle,'9-lab.3','9-lab.4')
    gradle = once(gradle,'versionCode = 2','versionCode = 3')
    gradle = once(gradle,'implementation("com.google.ai.edge.litertlm:litertlm-android:0.21.0")',
                  '''// Requires the dedicated matching local Maven publication and dependencies.
    implementation("com.cherryai.lab:litertlm-android:0.21.0-cherry-v2")''')
    settings = (src/'settings.gradle.kts').read_text()
    settings = once(settings,'dependencyResolutionManagement {','''dependencyResolutionManagement {
    repositories {
        exclusiveContent {
            forRepository { maven { url = uri("native-repo") } }
            filter { includeGroup("com.cherryai.lab") }
        }
    }''')
    destination.mkdir()
    for f in ['gradle.properties','app/src/main/AndroidManifest.xml',*[
            srcfile.relative_to(src) for srcfile in (src/main).glob('*.java')]]:
        target=destination/f
        target.parent.mkdir(parents=True,exist_ok=True)
        shutil.copyfile(src/f,target)
    manifest = destination/'app/src/main/AndroidManifest.xml'
    manifest.write_text(once(manifest.read_text(),'Cherry Lab V9b','Cherry Lab V9c'))
    shutil.copyfile(ROOT/'StopReceiver.java',destination/main/'StopReceiver.java')
    (destination/activity).write_text(s)
    (destination/'app/build.gradle.kts').write_text(gradle)
    (destination/'settings.gradle.kts').write_text(settings)


if __name__ == '__main__':
    parser=argparse.ArgumentParser()
    parser.add_argument('new_directory', type=Path)
    stage(parser.parse_args().new_directory)
