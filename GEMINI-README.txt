제미나이 음성 제어 테스트용 수정 소스 (미빌드)

1. Flutter 3.35.7 / JDK 17 / Android SDK 36 환경에서 android/flutter_app 디렉터리로 이동합니다.
2. flutter pub get, flutter build apk --release 실행. 또는 GitHub에 소스를 올리고 Actions > Build Flutter APK > Run workflow 실행 후 artifact 다운로드.
3. 원본과 패키지명이 같으므로 서명이 다르면 기존 앱 삭제 후 설치해야 합니다. 삭제 시 등록 정보/위젯이 사라지므로 기기 MAC, 1구/2구, 반전 설정을 먼저 기록하세요.
4. 수정 앱 기본 아이콘으로 실행하여 스위처를 등록하고 블루투스 권한을 허용한 뒤 기존 켜기/끄기를 확인합니다.
5. 앱 목록에서 '스위처 조명 켜기', '스위처 조명 끄기' 아이콘을 눌러 확인합니다. 1번 스위치를 대상으로 하며 기존 반전 설정을 따릅니다. 실행 중 앱 화면이 잠깐 표시될 수 있습니다.
6. 제미나이를 기본 디지털 어시스턴트로 설정하고 기기 지원 연결 앱을 활성화합니다. '헤이 구글, 스위처 조명 끄기 앱 열어 줘' 또는 '헤이 구글, 스위처 조명 켜기 앱 열어 줘'를 시도합니다.
7. 같은 패키지의 여러 실행 아이콘을 제미나이가 구분하여 실행하는지는 확인되지 않았습니다. 일반적인 '방 불 꺼 줘' 명령 및 잠금 화면 작동은 보장되지 않습니다. Google Home 기기 등록 기능은 포함하지 않았습니다.

ADB 테스트 (설치 후, USB 디버깅 사용 시):
adb shell am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n com.example.switcher_local/.LightOffActivity
adb shell am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n com.example.switcher_local/.LightOnActivity

이 소스는 컴파일 및 실제 기기 검증을 하지 못했습니다. 원본 위젯의 Dart 준비 전 명령 전달 문제도 큐/ready 핸드셰이크로 수정했습니다.
