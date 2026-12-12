#!/usr/bin/env python3
"""Static security-boundary audit for Cherry Smart Setup (no product edits)."""
import json, re, sys, xml.etree.ElementTree as ET
from pathlib import Path
root=Path(sys.argv[1] if len(sys.argv)>1 else ".")
out=Path(sys.argv[2] if len(sys.argv)>2 else "u3-security-audit.json")
A="{http://schemas.android.com/apk/res/android}"
def read(p): return (root/p).read_text()
def need(ok,msg):
    if not ok: raise SystemExit("SECURITY AUDIT FAILED: "+msg)
def manifest(path):
    r=ET.parse(root/path).getroot(); app=r.find("application")
    need(app is not None,f"{path}: application missing")
    return r,app
main,main_app=manifest("app/src/main/AndroidManifest.xml")
debug,debug_app=manifest("app/src/debug/AndroidManifest.xml")
release,release_app=manifest("app/src/release/AndroidManifest.xml")
def perms(r): return {x.get(A+"name") for x in r.findall("uses-permission")}
need("android.permission.WRITE_SECURE_SETTINGS" not in perms(main),"protected permission must not be in main manifest")
for name,r in [("debug",debug),("release",release)]:
    need("android.permission.WRITE_SECURE_SETTINGS" in perms(r),f"{name}: protected permission missing")
    need("android.permission.POST_NOTIFICATIONS" in perms(r),f"{name}: notification permission missing")
    need("android.permission.FOREGROUND_SERVICE" in perms(r),f"{name}: foreground service permission missing")
def component(app,tag,name,path):
    for node in app.findall(tag):
        if node.get(A+"name")==name: return node
    need(False,f"{path}: {tag} {name} missing")
manifest_report={}
for name,manifest_root,app in [("debug",debug,debug_app),("release",release,release_app)]:
    service=component(app,"service","com.myanmar.cherrydirectcapture.SmartSetupService",name)
    receiver=component(app,"receiver","com.myanmar.cherrydirectcapture.SmartSetupReply",name)
    capture=component(app,"service","com.myanmar.cherrydirectcapture.CaptureService",name)
    batch=component(app,"activity","com.myanmar.cherrydirectcapture.BatchActivity",name)
    need(service.get(A+"exported")=="false",f"{name}: SmartSetupService must be non-exported")
    need(service.get(A+"process")==":setup",f"{name}: SmartSetupService must be isolated")
    need(service.get(A+"stopWithTask")=="true",f"{name}: setup must stop with task")
    need(service.get(A+"foregroundServiceType")=="shortService",f"{name}: expected short foreground service")
    need(receiver.get(A+"exported")=="false",f"{name}: SmartSetupReply must be non-exported")
    need(receiver.get(A+"process")==":setup",f"{name}: receiver must share setup process")
    need(capture.get(A+"exported")=="true",f"{name}: accessibility service must be system-bindable")
    need(capture.get(A+"permission")=="android.permission.BIND_ACCESSIBILITY_SERVICE",f"{name}: missing BIND_ACCESSIBILITY_SERVICE")
    need(batch.get(A+"exported")=="false",f"{name}: BatchActivity must be non-exported")
    q=manifest_root.find("queries"); qn=set() if q is None else {x.get(A+"name") for x in q.findall("package")}
    need({"com.viber.voip","com.facebook.orca"}.issubset(qn),f"{name}: Viber/Messenger queries missing")
    manifest_report[name]={"setup_service_exported":False,"setup_receiver_exported":False,"setup_process":":setup","accessibility_service_protected":True,"protected_permission_declared":True,"viber_messenger_queries":True}
smart=read("app/src/debug/java/com/myanmar/cherrydirectcapture/SmartSetupService.java")
request=read("app/src/debug/java/com/myanmar/cherrydirectcapture/SetupRequest.java")
reply=read("app/src/debug/java/com/myanmar/cherrydirectcapture/SmartSetupReply.java")
permission=read("app/src/debug/java/com/myanmar/cherrydirectcapture/CapturePermission.java")
progress=read("app/src/debug/java/com/myanmar/cherrydirectcapture/SetupProgress.java")
batch=read("app/src/debug/java/com/myanmar/cherrydirectcapture/BatchActivity.java")
platform=read("app/src/debug/java/com/myanmar/cherrydirectcapture/DirectImportPlatform.kt")
gradle=read("app/build.gradle.kts")
calls=re.findall(r'adb\.(pair|connect)\(([^)]*)\)',smart)
expected_calls=[("pair", '"127.0.0.1",pairing,request.code'), ("connect", '"127.0.0.1",connect')]
need(calls==expected_calls,f"ADB must use loopback only; got {calls}")
need("setHostAddress(" not in smart and "http://" not in smart and "https://" not in smart,"external host/URL added to Smart Setup")
need("raw.length()>40" in request and 'matches("[0-9]{6}")' in request,"six-digit code validation missing")
need('matches("[0-9]{1,5}")' in request and "p>0&&p<=65535&&n>0&&n<=65535&&p!=n" in request,"port validation missing")
need("RemoteInput.getResultsFromIntent(intent)" in reply and 'getCharSequence("pair_code")' in reply,"notification RemoteInput missing")
need('"cancel".equals(intent.getAction())' in reply and '"pair".equals(intent.getAction())' in reply,"receiver action allow-list missing")
need('if(!"com.myanmar.ledger2d".equals(packageName)&&' in smart and '"com.myanmar.ledger2d.messengerevidence".equals(packageName)' in smart,"package allow-list missing")
need(smart.index('if(!"com.myanmar.ledger2d".equals(packageName)&&')<smart.index("result=grant(adb);"),"package allow-list must precede grant")
grant=smart.split("private String grant(LocalConnection adb)",1)[1].split("private synchronized void finish",1)[0]
need('shell:pm grant "+getPackageName()+" android.permission.WRITE_SECURE_SETTINGS' in grant,"fixed permission grant command missing")
need("request." not in grant and "Runtime.getRuntime()" not in grant and "ProcessBuilder" not in grant,"user input must not reach general shell")
need('checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS")' in permission and "PackageManager.PERMISSION_GRANTED" in permission,"actual Android permission check missing")
need("boolean verified=success&&CapturePermission.special(this);" in smart,"success must be verified against Android state")
need("startForegroundService(new Intent(this,SmartSetupService.class)" in batch and '.setPositiveButton("စတင်မည်"' in batch,"explicit foreground user confirmation missing")
need("95000" in smart and "75000" in smart and "get(10,TimeUnit.SECONDS)" in smart,"bounded setup/command timeouts missing")
need('KeyPairGenerator.getInstance("RSA")' in smart and "g.initialize(2048,new SecureRandom())" in smart,"ephemeral RSA-2048 key missing")
need("new Date(now-60000),new Date(now+86400000)" in smart,"short-lived setup certificate missing")
need("killProcess(android.os.Process.myPid())" in smart,"setup process cleanup missing")
need('value.matches("[A-Z0-9_]{1,64}")' in progress and "pair_code" not in progress,"status store must not persist raw code")
need("Log." not in smart and "SharedPreferences" not in smart and "FileOutputStream" not in smart,"setup service must not log/persist credentials")
need("!CaptureService.armed()&&CapturePermission.special(c)" in platform,"recovery must require disarmed capture and existing grant")
need('debugImplementation("com.github.MuntashirAkon:libadb-android:3.1.1")' in gradle and 'releaseImplementation("com.github.MuntashirAkon:libadb-android:3.1.1")' in gradle,"ADB dependency changed")
need('getByName("release").java.srcDir("src/debug/java/com/myanmar/cherrydirectcapture")' in gradle,"release capture source wiring changed")
report={
 "status":"static_guardrails_passed",
 "basis":"U1 source tree; no product source changes",
 "manifests":manifest_report,
 "smart_setup":{
  "explicit_user_confirmation":True,"service_and_receiver_non_exported":True,"isolated_process":":setup",
  "adb_host":"127.0.0.1 only","pairing_code":"six ASCII digits; raw input max 40 chars",
  "manual_ports":"numeric 1..65535; distinct","shell_command":"fixed pm grant for allow-listed current Cherry package only",
  "success_authority":"actual Android WRITE_SECURE_SETTINGS permission check",
  "credential_storage":"no raw pairing code, ports, shell output or private key persisted",
  "key":"ephemeral RSA-2048 with short-lived certificate",
  "timeouts_seconds":{"initial":95,"pair_and_connect":75,"shell_stream":10},
  "cleanup":"isolated setup process terminated on service destruction"
 },
 "third_party_adb_tls":{
  "dependency":"libadb-android 3.1.1 (unchanged)",
  "trust_manager":"upstream SslUtils accepts arbitrary X509 certificates; lint warning is real",
  "pairing_binding":"pairing PAKE uses TLS exporter material and encrypts peer info",
  "connect_pinning":"subsequent ADB TLS connection does not pin peer certificate",
  "risk":"loopback-only and fixed-command design reduce exposure but do not eliminate local-process spoofing/DoS",
  "decision":"do not suppress warning or patch third-party TLS behavior without a separately tested pinned design"
 },
 "not_proven_by_static_audit":["physical Redmi/HyperOS Wireless Debugging behavior","actual Viber/Messenger capture and review","screen-off/process-restart lifecycle on device","signed release certificate continuity and in-place update","real-device memory, thermal, battery and performance"]
}
out.parent.mkdir(parents=True,exist_ok=True)
out.write_text(json.dumps(report,ensure_ascii=False,indent=2)+"\n")
print(json.dumps(report,ensure_ascii=False,indent=2))
