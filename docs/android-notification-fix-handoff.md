# CalenDo Android 알림 수정 작업서

`feature/notification` 작업 트리의 코드 검토를 바탕으로 작성했다. 목표는 Android에서 할일과 일정 알림을 각각 한 건씩 예약하고, 최초 권한 요청·시간 변경·끄기·재부팅 이후에도 같은 설정을 적용하는 것이다. 이 문서는 구현과 검증을 위한 인수인계이며, 수정이나 테스트 완료를 기록한 문서는 아니다.

작업 전 `git status --short`로 기존 변경사항을 확인한다. 같은 파일에 있는 미커밋 변경을 보존한다. Android 알림 경로를 수정하면서 iOS의 Alarmee 초기화와 예약 흐름, 로그인, 데이터베이스, 앱 버전과 SDK 설정은 유지한다. 이전에 추가한 `AlarmReceiver.showNotification()`의 빈 목록 조기 반환을 보존한다. 오늘 항목이 없으면 알림을 표시하지 않고, 해당 알림이 켜져 있으면 다음 날 알림을 예약한다.

## 문제와 코드 위치

| 문제 | 현재 동작과 확인 위치 |
| --- | --- |
| 권한 거절 후 예약 시도 | `TodoList` 최초 권한 콜백은 `DENIED`가 와도 두 시간을 오전 9시로 저장하고 Alarmee를 호출한다. [TodoList.kt](../shared/src/commonMain/kotlin/com/garam/shared/ui/todolist/TodoList.kt#L215), [rememberPermissionHandler.kt](../shared/src/androidMain/kotlin/com/garam/shared/notification/rememberPermissionHandler.kt#L17) |
| 시간 변경 후 중복 알림 | 최초 예약은 Alarmee 수신기를, Android 설정 화면은 `AlarmReceiver`를 사용한다. `TodoNoti`와 `PlanNoti`라는 ID가 같아도 수신기와 액션이 달라 기존 Alarmee 알람은 남을 수 있다. [최초 예약](../shared/src/commonMain/kotlin/com/garam/shared/ui/todolist/TodoList.kt#L2383), [설정 저장](../shared/src/commonMain/kotlin/com/garam/shared/ui/setting/SettingNotificationSet.kt#L586), [Android 예약 및 취소](../shared/src/androidMain/kotlin/com/garam/shared/notification/AndroidNotificationScheduler.kt#L60) |
| 스위치를 꺼도 계속 수신 | 스위치는 불리언만 저장한다. `AlarmReceiver`는 해당 값 확인 없이 알림을 표시하고 다음 날 알람을 예약한다. [스위치 처리](../shared/src/commonMain/kotlin/com/garam/shared/ui/setting/SettingNotificationSet.kt#L337), [수신 처리](../shared/src/androidMain/kotlin/com/garam/shared/notification/AlarmReceiver.kt#L29) |
| 재부팅 후 예약 누락 | 설정 화면은 시간 문자열이 있으면 스위치를 켜지만, `BootReceiver`는 기본값이 `false`인 불리언을 읽는다. 최초 설정과 시간 변경은 해당 불리언을 쓰지 않는다. [스위치 초기 상태](../shared/src/commonMain/kotlin/com/garam/shared/ui/setting/SettingNotificationSet.kt#L257), [BootReceiver.kt](../shared/src/androidMain/kotlin/com/garam/shared/notification/BootReceiver.kt#L9) |
| 자정이 정오로 예약됨 | `오전 12:xx`를 24시간제 `12:xx`로 넘긴다. 최초 예약·설정·수신 후 재예약·부팅 복구에 시간 변환이 흩어져 있다. [SettingViewModel.kt](../shared/src/commonMain/kotlin/com/garam/shared/ui/setting/SettingViewModel.kt#L91), [수신 후 재예약](../shared/src/androidMain/kotlin/com/garam/shared/notification/AlarmReceiver.kt#L98) |
| 정확한 알람 권한이 없으면 예외 | Android 스케줄러가 `canScheduleExactAlarms()` 검사 없이 `setExactAndAllowWhileIdle()`을 호출한다. Android 12·12L에서 권한이 없을 때 설정 저장이나 부팅 복구가 실패할 수 있다. [AndroidNotificationScheduler.kt](../shared/src/androidMain/kotlin/com/garam/shared/notification/AndroidNotificationScheduler.kt#L19), [Android 알람 문서](https://developer.android.com/develop/background-work/services/alarms) |

## 구현 순서

### 1. Android에서 설정과 예약 경로 통합

- 할일과 일정을 독립적으로 관리한다. 각 유형의 활성 상태는 `todo_noti` 또는 `plan_noti`, 시간은 `todo_noti_time` 또는 `plan_noti_time`에서 읽는다. 설정 화면·예약·수신기·부팅 복구가 같은 상태 처리 로직을 사용하도록 기존 스케줄러와 설정 저장 코드를 재사용한다.
- Android 최초 권한 요청이 `GRANTED`로 끝나면 아직 설정이 없는 유형에만 기본값 오전 9시와 활성 상태를 저장하고 예약한다. 거절하거나 안내 창을 닫으면 기존 설정을 덮어쓰거나 기본 알람을 예약하지 않는다. `NotificationDialog`는 안내를 이미 표시했는지 추적하는 용도로 유지한다.
- 시간 변경은 시간을 저장하고 활성 상태인 경우에만 같은 유형의 예약을 교체한다. 스위치를 켜면 마지막 유효 시간으로 예약하고, 저장된 시간이 없으면 오전 9시를 사용한다. 끄면 시간을 보존하고 활성 상태를 먼저 저장한 뒤 해당 유형의 예약을 취소한다. 화면을 다시 열어도 저장된 활성 상태를 표시한다. 사용자가 끈 상태에서 시간을 저장해도 자동으로 켜지지 않게 한다.
- Android는 `AndroidNotificationScheduler`와 `AlarmReceiver`를 사용한다. `TodoNoti`와 `PlanNoti`의 기존 `PendingIntent` 식별자, 리시버 및 액션을 유지해 유형별로 예약이 교체되도록 한다. 취소 시 같은 식별자로 기존 `PendingIntent`를 찾는다. 빠른 토글이나 연속 시간 변경 뒤에도 마지막 사용자 선택이 반영되어야 한다.
- Android 13 이상에서는 앱의 알림 표시 권한과 정확한 알람 예약 권한을 각각 확인한다. 앱 알림이 차단되면 화면에서 해당 상태를 안내하고, 기존 앱 내 알림 설정은 보존한다. 시스템 설정에서 알림을 다시 허용한 뒤 앱이 돌아오면 활성 상태인 유형만 동기화한다. Android 12 이하에서도 시스템 알림 설정에서 앱 알림 자체를 차단할 수 있다.

### 2. 기존 사용자 설정과 Alarmee 예약 정리

동일한 `AppPrefs`에 저장된 기존 상태를 옮긴다. 현재 불리언 읽기 API의 기본값은 저장된 `false`와 키 없음의 차이를 없앤다. Android `SharedPreferences.contains()` 또는 동등한 존재 확인을 사용한다. 처음부터 기본값을 `true`로 바꾸면 이전에 끈 알림도 다시 켜질 수 있다. [Android AppPreferences](../shared/src/androidMain/kotlin/com/garam/shared/data/AppPreferences.kt)

| 이전 상태 | 이전 후 처리 |
| --- | --- |
| 명시적으로 `false` | 꺼짐을 유지하고 기존 시간은 보존한다. |
| 명시적으로 `true` | 켜짐을 유지한다. 시간 값이 없거나 유효하지 않으면 기존 기본값인 오전 9시로 복구한다. |
| 불리언 키 없음, 유효한 알림 시간 있음 | 이전 UI에서 켜짐으로 표시되던 설정으로 간주하고 활성 상태를 기록한다. OS 알림 권한이 차단되어 있으면 예약은 허용 이후로 미룬다. 이전 버전이 권한 거절 시에도 시간을 저장했으므로 시간만으로 과거 동의 여부를 판단할 수 없다. |
| 불리언 키 없음, 유효한 알림 시간 없음 | 꺼짐으로 처리한다. |

Android에서 이전 버전이 남긴 두 Alarmee 예약을 Alarmee의 `local.cancel()`로 정리한다. `TodoNoti`와 `PlanNoti`를 각각 취소한 뒤 활성 상태인 유형을 Android 스케줄러로 동기화한다. 현재 의존성인 Alarmee 2.4.0은 `createAlarmeeService()`와 `initialize()`를 제공하므로 정리를 Compose 화면 진입에 의존시키지 않고 앱 초기화 경로에서 처리할 수 있다. 부팅 경로도 같은 이전 상태를 읽을 수 있게 하고, 동일한 유형에 예약을 다시 적용해도 한 건만 남게 한다. 재시도할 때 사용자가 이미 저장한 상태를 이전 규칙으로 덮어쓰지 않는다. [Alarmee 버전](../gradle/libs.versions.toml#L43), [앱 초기화](../app/src/main/java/com/garam/todolist/MainApplication.kt#L19)

### 3. 수신과 부팅 복구 통일

- `AlarmReceiver`는 지원하는 유형인지 확인하고, 해당 유형이 꺼져 있으면 목록을 읽기 전에 반환한다. 이미 전달 중이던 브로드캐스트가 끄기 이후에 도착하는 경우를 고려해 표시·재예약 직전의 상태도 확인한다. 항목이 없는 날에도 활성 상태이면 다음 날 예약을 유지한다.
- `BootReceiver`는 `BOOT_COMPLETED`에서 저장된 활성 상태를 읽어 켜진 유형만 실제 시각으로 복구한다. Compose, Activity 또는 로그인 화면의 호출에 의존하지 않는다. 앱 알림이 차단된 상태에서는 예약하지 않고, 권한 허용 후 동기화 경로에서 복구한다. 한 유형의 빈 설정이나 잘못된 시간 문자열 때문에 다른 유형의 복구가 중단되지 않게 한다. [리시버 등록](../app/src/main/AndroidManifest.xml#L34), [Android 재부팅 후 알람 복구](https://developer.android.com/develop/background-work/services/alarms#boot)

### 4. 시간 변환과 정확한 알람 처리

- Android 최초 설정·사용자 지정 시간·다음 날 예약·부팅 복구가 같은 시간 변환을 사용하도록 한다. 기존 `오전/오후 h:mm` 저장 형식을 읽고, `오전 12:xx`는 `00:xx`, `오후 12:xx`는 `12:xx`, `오후 1:xx`는 `13:xx`로 변환한다. 시는 1~12, 분은 0~59로 검증한다. 이미 지난 시간은 다음 날의 같은 현지 시각으로 계산한다.
- Android API 31 이상에서 `canScheduleExactAlarms()`가 `true`일 때만 `setExactAndAllowWhileIdle()`을 호출한다. 권한이 없거나 정확 예약 호출이 권한 관련 `SecurityException`을 던지면 같은 `PendingIntent`로 `setAndAllowWhileIdle()`을 사용한다. 단건·일일 예약 메서드에 같은 처리를 적용한다. 부정확 알람은 절전 상태 등에 따라 지정 시각보다 늦어질 수 있다. [정확한 알람 권한 안내](https://developer.android.com/develop/background-work/services/alarms#exact-permission)

## 완료 기준

```sh
./gradlew :shared:compileAndroidMain :shared:testAndroidHostTest \
  :app:testDebugUnitTest :app:assembleDebug
```

개발용 기기 또는 에뮬레이터에서 예약뿐 아니라 실제 알림 표시 여부도 확인한다. 이전 버전에서 업데이트하는 경우 동일한 패키지와 서명으로 덮어쓰고 앱 데이터와 기존 예약을 보존한 상태에서 시작한다. `adb shell dumpsys alarm`으로 앱의 예약을 비교하고, `adb logcat`에서 관련 크래시를 확인한다.

| 확인 상황 | 기대 결과 |
| --- | --- |
| Android 13 이상 신규 설치 후 권한 허용·거절 | 허용하면 유형별 오전 9시 예약이 한 건씩 생긴다. 거절하면 기본 예약과 가짜 켜짐 상태가 생기지 않는다. |
| 이전 버전에서 오전 9시 Alarmee 예약을 만든 후 업데이트 및 시간 변경 | 이전 Alarmee 예약이 제거되고 선택한 시간의 `AlarmReceiver` 예약만 남는다. |
| 유형 하나를 끈 후 화면 재진입·앱 재실행 | 스위치가 꺼진 상태를 유지하고 해당 유형은 표시·재예약되지 않는다. 다른 유형은 계속 동작한다. 다시 켜면 마지막 시간이 복원된다. |
| 유효한 시간만 저장된 사용자와 명시적으로 끈 사용자로 업데이트 | 첫 번째는 앱 알림 권한이 허용된 경우 유지되고, 두 번째는 계속 꺼져 있다. 앱을 다시 열어도 이전 처리가 사용자 설정을 덮어쓰지 않는다. |
| 서로 다른 시간으로 켜고 끈 상태에서 실제 재부팅 | 켜진 유형만 복구된다. 앱 화면을 다시 열어야만 예약되는 상태가 없어야 한다. |
| 오전·오후 12시, 잘못된 저장값, 오늘 이미 지난 시간 | 자정과 정오가 정확히 구분된다. 잘못된 값이 있어도 크래시가 없고, 지난 시간은 다음 날로 넘어간다. |
| Android 12 또는 12L에서 정확한 알람 권한을 끈 상태로 변경·재부팅 | `SecurityException`으로 종료되지 않고 부정확 알람이 예약된다. Android 16·17에서도 권한이 있는 일반 경로를 확인한다. |
| 오늘 목록이 비어 있는 날과 항목이 있는 날 | 빈 날은 알림 없이 다음 날 예약을 유지한다. 항목이 있으면 기존 할일·일정 요약을 표시한다. |

공통 Kotlin 코드를 수정했으면 iOS 빌드도 확인한다. iOS 알림 허용·시간 변경을 검증할 수 있는 환경이면 기존 Alarmee 흐름을 실행한다. 작업 결과에는 실행한 명령, 확인한 OS 버전, 실제 수신까지 확인한 항목과 확인하지 못한 항목을 기록한다.
