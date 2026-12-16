set -eu
pkg=kr.switcher.nest
adb wait-for-device
adb shell input keyevent 82
adb install -r nest/Switcher-Nest.apk
adb logcat -c
for pass in 1 2; do
  adb shell am force-stop "$pkg"
  adb shell am start -W -n "$pkg/.Home"
  sleep 3
  adb logcat -b crash -d | tail -60
  adb shell dumpsys activity activities | grep -E 'ResumedActivity|topResumedActivity' | head -3
  adb shell pidof "$pkg"
  adb shell uiautomator dump /sdcard/screen.xml
  adb exec-out cat /sdcard/screen.xml > screen.xml
  python -c 'import xml.etree.ElementTree as E; labels=[n.get("text") for n in E.parse("screen.xml").iter("node")]; print(labels); assert "스위처 홈" in labels and "1번 켜기" in labels and "저장 후 연결" in labels'
done
echo "Compare with v1.0"
mkdir -p /tmp/previous
git archive 412cfb9cf024c4dc12d1ffdffefea8bb9b9bff30 nest | tar -x -C /tmp/previous
cd /tmp/previous/nest
gradle --no-daemon :app:assembleDebug >/tmp/previous-build.log
adb uninstall "$pkg"
adb install app/build/outputs/apk/debug/app-debug.apk
adb logcat -c
adb shell am start -W -n "$pkg/.Home" || true
sleep 3
adb logcat -b crash -d | tail -70
adb shell pidof "$pkg" || echo "Old app process exited"
