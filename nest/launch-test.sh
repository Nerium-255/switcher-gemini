set -eu
pkg=kr.switcher.nest.v13
adb wait-for-device
adb shell input keyevent 82
adb install -r nest/Switcher-Nest.apk
adb logcat -c
for pass in 1 2; do
  adb shell am force-stop "$pkg"
  adb shell am start -W -n "$pkg/kr.switcher.nest.Home"
  sleep 3
  adb logcat -b crash -d | tail -60
  adb shell dumpsys activity activities | grep -E 'ResumedActivity|topResumedActivity' | head -3
  adb shell pidof "$pkg"
  adb shell uiautomator dump /sdcard/screen.xml
  adb exec-out cat /sdcard/screen.xml > screen.xml
  python -c 'import xml.etree.ElementTree as E; labels=[n.get("text") for n in E.parse("screen.xml").iter("node")]; print(labels); assert any("v1.3" in label for label in labels) and "스위처 홈" in labels and "1번 켜기" in labels and "저장 후 연결" in labels'
done
