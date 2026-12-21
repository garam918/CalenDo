# Android API 37 이전

## 빌드 환경

| 항목 | 이전 | 변경 후 |
| --- | --- | --- |
| app targetSdk | 35 | 37 |
| app / shared compileSdk | 35 / 36 | 37 / 37 |
| minSdk | 30 | 30 |
| Android Gradle Plugin | 8.12.1 | 9.1.1 |
| Gradle Wrapper | 8.14.3 | 9.3.1 |
| Hilt | 2.55 | 2.59.2 |
| KSP | 2.2.21-2.0.4 | 2.3.10 |

JDK 17 이상과 Android SDK Platform 37.0이 필요합니다. Android Studio는
Panda 3 (2025.3.3 Patch 1) 이상이 API 37을 공식 지원합니다.

Android Studio의 KMP 프로젝트 Sync는 Android 빌드뿐 아니라 iOS의
Firebase·GoogleSignIn Pods도 빌드합니다. Xcode 27에서 일부 간접 의존성의
iOS 11·12 빌드 대상이 거부되어 Sync가 실패하므로, `PodBuildTask`의
`xcodeBuildSettings`에도 기존 앱의 iOS 최소 버전 15.0을 지정합니다.
`iosApp/Podfile`의 `post_install`은 Kotlin 플러그인이 별도로 생성하는
`shared/build/cocoapods/synthetic/ios` 프로젝트에 적용되지 않습니다.
생성 파일을 직접 수정하지 않고 Gradle 설정에서 지정해 재생성 후에도 유지합니다.

- app은 AGP의 내장 Kotlin을 사용합니다. 기존 XML 화면의 Data Binding을
  유지하기 위해 `com.android.legacy-kapt`를 적용했습니다.
- shared는 기존 KMP Android 라이브러리 플러그인을 유지합니다.
  AGP 9의 고유 namespace 요구에 따라 `com.garam.shared`를 사용합니다.
  앱 ID와 Compose의 `Res` 패키지는 그대로입니다.
- Kotlin 2.2.21, Compose, Room, Firebase, DB 스키마 버전과 최소 OS 버전은
  유지합니다. 지원하는 최소 Android 버전은 Android 11입니다.
- API 37의 nullability 정의에 맞춰 기존 XML 체크박스의
  `onCheckedChanged` 버튼 인자를 null 불가 타입으로 변경했습니다.
  체크 상태를 처리하는 기존 로직은 유지합니다.

## 검증 명령

```sh
./gradlew help
./gradlew :app:assembleDebug :app:assembleRelease \
  :app:assembleDebugAndroidTest :app:testDebugUnitTest \
  :shared:testAndroidHostTest :app:lintDebug
```

Android 17 에뮬레이터를 시작한 뒤, 그 기기만 지정해 실행합니다.

```sh
adb -s emulator-5556 install -r app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5556 install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s emulator-5556 shell am instrument -w -r \
  com.garam.todolist.test/androidx.test.runner.AndroidJUnitRunner
```

`AndroidSdkCompatibilityTest`는 앱 시작과 Activity 재생성, 앱에서 사용하는
Bundled SQLite 드라이버로 할일을 저장한 후 DB를 다시 열었을 때의 내용과
상태 보존을 확인합니다. 별도의 테스트 DB만 사용하고 종료 시 삭제합니다.

## 실행 결과 (2026-10-03)

- 변경 전 디버그 빌드와 app / shared의 기존 단위 테스트 통과.
- 변경 후 디버그·릴리스·Android 테스트 APK 빌드와 app / shared 단위 테스트 통과.
- Xcode 27의 Pods 빌드 대상 보정 후 FirebaseAuth·FirebaseCore·FirebaseFirestore·
  GoogleSignIn의 iOS 기기·시뮬레이터 빌드 8개와 Android 디버그 빌드 재검증 통과.
- Android Lint: 오류 0개. 이전 저장된 보고서와 비교하면 새 버전 안내 경고가
  4개 늘고 기존 Target SDK 경고가 1개 줄었습니다. 다른 종류의 경고 수는 동일합니다.
- 디버그·릴리스 APK에서 `targetSdkVersion=37`, `minSdkVersion=30` 확인.
- 디버그 APK의 16KB ZIP 정렬 검사 통과. 모든 네이티브 라이브러리의 ELF
  LOAD 세그먼트도 16KB 정렬이며, 변경 전 디버그 APK와 모두 동일합니다.
- Android 16·17 에뮬레이터에서 각각 회귀 테스트 2개와 기존 기기 테스트 1개 통과.
- Android 16에서 기존 target 35 APK 위에 target 37 APK를 업데이트 설치한 뒤
  기존 할일 내용, 로그인 없이 사용 중인 세션, 알림 시간 설정 유지 확인.
- Android 16·17에서 온보딩, 로그인 없이 사용하기, 메인·설정·알림 화면 진입,
  알림 권한 허용, 알림 시간 변경과 시스템 알람 예약 확인.
- Android 17에서 할일 추가·상태 변경과 앱 종료·재실행 후 내용과 상태 유지 확인.
  메인 화면과 키보드의 표시, 설정 화면의 뒤로가기 제스처,
  알림 시간 바텀시트 열기와 뒤로가기 제스처로 닫기 확인.
- Android 17 홈 화면에 실제 위젯을 배치해 저장한 할일 표시, 새로고침,
  위젯 탭으로 앱 열기와 데이터 유지 확인.
- Android 16의 수동 검증 도중 Google Play 서비스 업데이트가 앱 프로세스를
  종료한 기록이 있었습니다(`PACKAGE UPDATED`). 앱 재실행 후 같은 화면과
  알림 설정 동작을 확인했습니다. Android 17 검증의 앱 충돌 로그는 비어 있습니다.

실제 Google 계정 로그인과 계정 간 동기화, 절전·재부팅 후 알림 수신,
항목이 많은 위젯, 태블릿·폴더블, Android 11·15 실기기 검증은
이번 에뮬레이터 검증에 포함하지 않았습니다.

## 기능 확인 항목

Android 16·17에서 다음 항목을 확인합니다. 기존 OS 지원도 확인하려면
Android 11·15에서도 주요 화면과 데이터 저장을 점검합니다.

- 온보딩, Google 로그인과 취소, 로그인 후 화면 전환.
- 할일·일정 추가, 수정, 삭제, 날짜 이동, 반복 일정, 완료 상태와 앱 재시작 후 데이터 유지.
- 설정 화면 이동과 시스템 뒤로가기 제스처, 다이얼로그·바텀시트 닫기.
- 상태바·화면 잘림 영역·내비게이션 바·키보드와 입력창의 겹침 여부.
- 태블릿·폴더블의 회전과 분할 화면, 선택 날짜와 입력 중 내용 유지.
- 홈 위젯 추가, 목록 표시, 새로고침, 탭으로 앱 열기, 항목이 많은 경우.
- 알림 권한 허용·거부, 알림 예약·취소, 절전 상태의 알림과 재부팅 후 예약 복구.
- Firebase 인증·동기화와 네트워크 복구 후 동작.

## 플랫폼 변경 대응 근거

Android 16의 edge-to-edge와 뒤로가기 변경은 기존 `enableEdgeToEdge`,
Compose의 insets 처리, Navigation 및 AndroidX 뒤로가기 API를 기준으로
검증합니다. 기존 `Activity.onBackPressed()` override나 edge-to-edge 해제
설정은 사용하지 않습니다.

Android 17에서 위젯 Bitmap·Icon 메모리 제한이 강화됩니다. 현재 위젯은
텍스트와 리소스 아이콘을 사용합니다. 직접적인 백그라운드 오디오 재생,
LAN 통신, MessageQueue 내부 reflection, static final 필드 수정은 현재
앱 코드에 없으므로 해당 기능을 위한 새 권한이나 호환성 해제 설정은
추가하지 않습니다.

참고:

- [API별 빌드 도구 지원](https://developer.android.com/build/releases/about-agp)
- [AGP 9.1.1](https://developer.android.com/build/releases/agp-9-1-0-release-notes)
- [내장 Kotlin 이전](https://developer.android.com/build/migrate-to-built-in-kotlin)
- [Android 16 대상 동작 변경](https://developer.android.com/about/versions/16/behavior-changes-16)
- [Android 17 대상 동작 변경](https://developer.android.com/about/versions/17/behavior-changes-17)
