set -eu
pkg=kr.switcher.home.personal.testbuild
adb wait-for-device
adb shell input keyevent 82
adb install -r nest/before.apk
adb install -r nest/test.apk
run_check() {
  adb shell am instrument -w -e class "kr.switcher.nest.UpgradeTest#$1" "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee "/tmp/$1.out"
  grep -q 'OK (1 test)' "/tmp/$1.out"
}
run_check prepare
adb shell am force-stop "$pkg"
adb install -r nest/Switcher-Nest.apk
sleep 2
run_check verify
adb logcat -c
for pass in 1 2; do
  if [ "$pass" = "2" ]; then
    adb shell wm size 1080x2340
    adb shell wm density 420
    sleep 2
  fi
  adb shell am force-stop "$pkg"
  adb shell pm grant "$pkg" android.permission.POST_NOTIFICATIONS
  run_check statusIcon
  adb shell am start -W -n "$pkg/kr.switcher.nest.Home"
  sleep 3
  adb logcat -b crash -d | tail -60
  adb shell dumpsys activity activities | grep -E 'ResumedActivity|topResumedActivity' | head -3
  adb shell pidof "$pkg"
  adb exec-out screencap -p > nest/preview.png
  adb shell uiautomator dump /sdcard/screen.xml
  adb exec-out cat /sdcard/screen.xml > screen.xml
  python -c 'import xml.etree.ElementTree as E; labels=[n.get("text") for n in E.parse("screen.xml").iter("node")]; print(labels); assert any("v1.7.1" in label for label in labels) and "스위처 홈" in labels and all(s in labels for s in ["2번 켜기","2번 끄기","1번 켜기","1번 끄기"]) and labels.index("2번 켜기") < labels.index("1번 켜기") and "저장 후 연결" in labels'
done

adb exec-out screencap -p > nest/preview.png
if ! grep -q '연결 기록 보기' screen.xml; then adb shell input swipe 160 470 160 180 400; fi
sleep 1
adb shell uiautomator dump /sdcard/logbutton.xml
adb exec-out cat /sdcard/logbutton.xml > button.xml
pos=$(python -c 'import re,xml.etree.ElementTree as E; node=next(n for n in E.parse("button.xml").iter("node") if "연결 기록 보기" in n.get("text","")); a,b,c,d=map(int,re.findall("[0-9]+",node.get("bounds"))); print((a+c)//2,(b+d)//2)')
adb shell input tap $pos
sleep 2
adb shell uiautomator dump /sdcard/log.xml
adb exec-out cat /sdcard/log.xml > log.xml
python -c 'import xml.etree.ElementTree as E; labels=[n.get("text","") for n in E.parse("log.xml").iter("node")]; print(labels); assert any("100건" in s for s in labels) and not any("App Secret" in s for s in labels)'
