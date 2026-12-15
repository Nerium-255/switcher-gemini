set -euo pipefail
export PATH="$ANDROID_HOME/build-tools/36.0.0:$PATH"
sdk="$ANDROID_HOME/platforms/android-36/android.jar"
mkdir -p classes dex out test
javac -encoding UTF-8 -d test Command.java Test.java
java -cp test kr.switcher.remote.Test
javac -encoding UTF-8 -source 8 -target 8 -cp "$sdk" -d classes Control.java Voice.java Command.java
d8 --lib "$sdk" --min-api 26 --output dex classes/kr/switcher/remote/*.class
keytool -genkeypair -keystore debug.jks -storepass android -keypass android -alias debug -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=Switcher Test"
for mode in on off listen; do
  cp "$mode.xml" AndroidManifest.xml
  aapt2 compile --dir "$mode" -o "$mode.zip"
  aapt2 link "$mode.zip" -I "$sdk" --manifest AndroidManifest.xml -o base.apk
  zip -j base.apk dex/classes.dex
  zipalign -f 4 base.apk aligned.apk
  apksigner sign --ks debug.jks --ks-pass pass:android --out "out/switcher-$mode.apk" aligned.apk
  apksigner verify "out/switcher-$mode.apk"
  aapt dump badging "out/switcher-$mode.apk" > report.txt
  grep -E "package:|uses-permission:" report.txt
  grep "launchable-activity:" report.txt
done
