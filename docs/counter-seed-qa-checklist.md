# DZlog Android 통합 검수표

**2026-12-29 · 대상 소스 [0a4c01d](https://github.com/Dudozi-workshop/DZlog/commit/0a4c01da6c0db43f5df81fcaaff2f012b39dd559) · 새 검수용 APK 빌드 대기**

12월 28~29일 실기기 항목 22개를 같은 촬영과 사진을 활용하는 순서로 묶었다. 01~06을 먼저 확인하고 07~10까지 같은 검수본으로 진행한다. 11~12는 개발 환경에서 따로 확인한다. 이전 날짜별 검수 기록은 아래에 보존했다.

## 이번 수정본의 검증 상태

| 대상 | 확인한 내용 | 남은 일 |
| --- | --- | --- |
| 이전 표 합성 검수본 [7f02e9d](https://github.com/Dudozi-workshop/DZlog/commit/7f02e9d1b8338813f3c29988831eb06d14480bee) | 자동 테스트 970건 통과, 별도 설치 ID와 서명 확인 | 이후 수정 6건이 빠져 있어 이번 판정에서 제외 |
| 수정본 소스 | 호출 관계 25건과 조건식 1,088가지 대조 | 실제 앱에서 음량키 입력과 삭제 확인창 등 화면 전환 검증 |
| 수정본 단위 테스트 | 전체 977개 선언, 변경한 3개 클래스의 24개 중 7개 신규 | 24개 우선 실행 후 전체 테스트 실행 |
| 수정본 APK | 빌드 미완료 | 서명·설치 ID 확인 후 실기기 검수 |

Windows에서 로컬 프로세스 시작 오류 32가 발생해 수정본의 Gradle 실행 결과가 없다. 조건식 대조는 편집 잠금 1,024가지와 순환문구 상태 64가지다. 이전 빌드 통과 수, 조건식 조합 수, 신규 테스트 수는 서로 합산하지 않는다.

## 개발 확인

| 변경한 테스트 클래스 | 전체 | 신규 | 검사 범위 | 연계 항목 |
| --- | ---: | ---: | --- | --- |
| [CapturePhraseUndoHistoryTest](../app/src/test/java/com/dudoziworkshop/dzlog/feature/capture/policy/CapturePhraseUndoHistoryTest.kt) | 14 | 5 | 양식·프로젝트·문구 일치, 일부 삭제 재시도, 이동한 사진·폴더 제외 | 03, 04, 11 |
| [CameraSelectionChangePolicyTest](../app/src/test/java/com/dudoziworkshop/dzlog/feature/capture/policy/CameraSelectionChangePolicyTest.kt) | 5 | 1 | 촬영·저장·복구·미리보기·취소 중 편집 잠금 | 05, 11 |
| [QuickCellTypeTest](../app/src/test/java/com/dudoziworkshop/dzlog/feature/table/policy/QuickCellTypeTest.kt) | 5 | 1 | 셀 종류 6개와 파일명·경로 연결 4가지 조합 | 05, 08 |

- [ ] 변경한 3개 클래스의 결과와 실패한 테스트명을 확인한다. 기존 취소 테스트 중 일부는 양식과 사진만 검사한다. 카메라가 사용하는 프로젝트·문구 상태까지 포함한 검사도 함께 통과해야 한다.
- [ ] 같은 소스에서 전체 `testDebugUnitTest`를 실행하고 전체·실패·오류·건너뜀 수를 기록한다. 선별 실행한 24건은 전체 수에 포함한다.
- [ ] 독립 APK 빌드 후 서명, 설치 ID, 파일 해시를 기록한다. 이전 검수본과 운영 앱의 설치 ID를 재사용하지 않는다.

<details>
<summary>Windows에서 선별 테스트와 전체 테스트 실행</summary>

프로젝트 루트에서 아래 순서로 실행한다. `guard29`는 이번 검수용 태그 예시다. 선별 실행 결과를 기록한 뒤 전체 검사를 실행한다.

```powershell
.\gradlew.bat :app:testDebugUnitTest -PdzlogStandaloneQa=true -PdzlogQaInstanceTag=guard29 `
    --tests '*CapturePhraseUndoHistoryTest' `
    --tests '*CameraSelectionChangePolicyTest' `
    --tests '*QuickCellTypeTest'

.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug -PdzlogStandaloneQa=true -PdzlogQaInstanceTag=guard29
```

</details>

<details>
<summary>2026-12-29 자동 테스트 점검 결과 · 중복과 누락, 재현이 필요한 항목</summary>

검토 기준은 `c52fdfd`의 `app/src/test` 전체다. Kotlin 파일 183개에서 서로 다른 테스트 메서드 977개를 확인했다. 그중 49개 파일의 269개 메서드가 Robolectric을 사용한다. 이 숫자는 소스에서 센 선언 수다. 이 버전에서 Gradle을 실행한 결과는 아직 없다. `app/src/androidTest`에는 별도 기기 테스트가 없다.

#### 우선 보강할 동작

| 검수 항목 | 현재 검사 범위 | 추가로 확인할 결과 |
| --- | --- | --- |
| 02 음량키 | [셔터 테스트](https://github.com/Dudozi-workshop/DZlog/blob/c52fdfd686fb16d5201a7cd45ec414c04d6233fc/app/src/test/java/com/dudoziworkshop/dzlog/ui/camera/controls/FloatingAssistShutterTest.kt#L36)는 일반·보조 터치에 정해진 문구를 넣는다. [앨범 전환](https://github.com/Dudozi-workshop/DZlog/blob/c52fdfd686fb16d5201a7cd45ec414c04d6233fc/app/src/main/java/com/dudoziworkshop/dzlog/ui/navigation/AppNavigation.kt#L987)과 [음량키 해제](https://github.com/Dudozi-workshop/DZlog/blob/c52fdfd686fb16d5201a7cd45ec414c04d6233fc/app/src/main/java/com/dudoziworkshop/dzlog/ui/camera/effects/CameraVolumeKeyEffect.kt#L23)를 함께 실행하는 검사가 없다. | 카메라에서만 음량키를 소비한다. 앨범에선 촬영·줌이 0회이고 복귀 직후 한 번 누르면 정확히 1회 반응한다. |
| 03 촬영 취소 | [경고창 취소 테스트](https://github.com/Dudozi-workshop/DZlog/blob/c52fdfd686fb16d5201a7cd45ec414c04d6233fc/app/src/test/java/com/dudoziworkshop/dzlog/feature/capture/policy/CapturePhraseUndoHistoryTest.kt#L222)는 취소 동작 없이 같은 상태를 두 번 조회한다. 신규 5건은 촬영 기록의 양식·프로젝트·현재 표 검사까지 사용하지만 [경고창 확인](https://github.com/Dudozi-workshop/DZlog/blob/c52fdfd686fb16d5201a7cd45ec414c04d6233fc/app/src/main/java/com/dudoziworkshop/dzlog/ui/camera/CameraScreen.kt#L1191) 이후 삭제 요청 횟수까지 확인하지 않는다. | 취소하거나 확인 전에 대상 사진·문구가 바뀌면 삭제 요청 0회, 유효한 확인은 1회다. 취소 뒤 원래 사진은 다시 취소할 수 있다. |
| 04 갤러리 | 촬영 기록에서 이미 확인된 사진을 제외하는 검사는 있다. [화면에서 사진 ID를 넘기는 경로](https://github.com/Dudozi-workshop/DZlog/blob/c52fdfd686fb16d5201a7cd45ec414c04d6233fc/app/src/main/java/com/dudoziworkshop/dzlog/ui/navigation/AppNavigation.kt#L184)는 별도 확인이 필요하다. | 복수 이동·삭제 중 일부만 성공해도 성공한 사진의 촬영 묶음만 제외한다. 실패·취소한 사진과 새 촬영은 유지한다. |
| 05 빠른 편집 | 편집 잠금과 종류 전환 규칙을 검사한다. 안내 모드의 화면 표시 검사만으로 실제 편집 중 저장이 막힌 상태를 확인할 수 없다. | 완료 직전 저장이 시작되면 초안을 유지한다. 잠금 해제 후 한 번만 적용하고 양식 교체 시 이전 초안이 새 양식을 덮어쓰지 않아야 한다. |

#### 실행 순서에 영향을 받을 수 있는 부분

- [저장 대기열](https://github.com/Dudozi-workshop/DZlog/blob/c52fdfd686fb16d5201a7cd45ec414c04d6233fc/app/src/test/java/com/dudoziworkshop/dzlog/data/repository/CaptureQueueCoordinatorTest.kt#L166)에서 같은 ID를 두 번 제출한다. 첫 작업이 두 번째 제출 전에 [처리 목록에서 빠지면](https://github.com/Dudozi-workshop/DZlog/blob/c52fdfd686fb16d5201a7cd45ec414c04d6233fc/app/src/main/java/com/dudoziworkshop/dzlog/data/repository/CaptureQueueCoordinator.kt#L70) 중복 제출 조건이 사라진다. 첫 작업을 대기시킨 채 두 번째 제출이 거절되는지 확인하고, 대기를 해제한 후 완료를 기다리는 방식으로 재현한다.
- 같은 테스트의 [콜백 안 검사](https://github.com/Dudozi-workshop/DZlog/blob/c52fdfd686fb16d5201a7cd45ec414c04d6233fc/app/src/test/java/com/dudoziworkshop/dzlog/data/repository/CaptureQueueCoordinatorTest.kt#L159)을 [이벤트 전달부](https://github.com/Dudozi-workshop/DZlog/blob/c52fdfd686fb16d5201a7cd45ec414c04d6233fc/app/src/main/java/com/dudoziworkshop/dzlog/data/repository/CaptureQueueCoordinator.kt#L94)가 오류를 잡으면 완료 신호가 전달되지 않아 5초 후 시간 초과만 남을 수 있다. 콜백에서는 관측값을 전달하고 테스트 본문에서 비교하면 실패값을 확인할 수 있다.
- [튜토리얼 창](https://github.com/Dudozi-workshop/DZlog/blob/c52fdfd686fb16d5201a7cd45ec414c04d6233fc/app/src/test/java/com/dudoziworkshop/dzlog/feature/help/ui/TutorialQuickWindowTest.kt#L48)은 표시 확인에 실패하면 화면 정리까지 도달하지 못한다. 정리 코드를 `finally`로 보호하고 단독 실행과 셔터 테스트를 연이어 실행할 때의 결과를 비교한다. 현재 튜토리얼은 API 34, 셔터는 API 35로 분리돼 있다.

위 항목은 소스에서 확인한 위험이다. 반복 실행에서 실패가 재현됐다는 뜻은 아니다.

#### 중복과 예제

주석과 서식 공백을 제외하고 문자열·입력값·검사값을 유지해 비교했다. 아래 두 쌍은 본문이 같다. 값이 다른 경계 조건과 오류를 기대하는 테스트는 중복으로 처리하지 않았다.

- 순환문구와 파일명 카운터 범위의 [첫 검사](https://github.com/Dudozi-workshop/DZlog/blob/c52fdfd686fb16d5201a7cd45ec414c04d6233fc/app/src/test/java/com/dudoziworkshop/dzlog/domain/capturepolicy/CaptureNamingPolicyFilenameScopePrefixTest.kt#L18)와 [두 번째 검사](https://github.com/Dudozi-workshop/DZlog/blob/c52fdfd686fb16d5201a7cd45ec414c04d6233fc/app/src/test/java/com/dudoziworkshop/dzlog/domain/capturepolicy/CaptureNamingPolicyFilenameScopePrefixTest.kt#L43)는 모두 ALPHA와 BETA로 같은 두 키를 비교한다.
- 경로 경고의 [같은 폴더](https://github.com/Dudozi-workshop/DZlog/blob/c52fdfd686fb16d5201a7cd45ec414c04d6233fc/app/src/test/java/com/dudoziworkshop/dzlog/feature/capture/policy/CaptureUndoPathWarningPolicyTest.kt#L8)와 [파일명만 변경](https://github.com/Dudozi-workshop/DZlog/blob/c52fdfd686fb16d5201a7cd45ec414c04d6233fc/app/src/test/java/com/dudoziworkshop/dzlog/feature/capture/policy/CaptureUndoPathWarningPolicyTest.kt#L30)은 같은 경로 두 개만 전달한다. 파일명 변경 검사는 실제 이름이 바뀌어도 저장 폴더가 유지되는지까지 확인해야 구분된다.
- [기본 덧셈 예제](https://github.com/Dudozi-workshop/DZlog/blob/c52fdfd686fb16d5201a7cd45ec414c04d6233fc/app/src/test/java/com/dudoziworkshop/dzlog/ExampleUnitTest.kt#L13)는 앱 기능을 호출하지 않는다. 위의 누락 항목으로 대체할 후보로 남긴다.

</details>

## 실기기 일괄 검수

이전 셔터 자동 테스트는 미리 정한 여섯 값을 일반·보조 버튼이 동일하게 전달하는지 확인했다. 촬영 후 다음 번호 계산부터 실제 파일 저장까지는 01에서 확인한다.

앱을 별도로 설치해도 기기의 사진 폴더는 공유될 수 있다. 새 검수 폴더와 복제한 양식 A·B를 준비한다. 촬영은 원본과 결과 동시 저장, 세 자리 번호, 아·오·이 각 두 장으로 시작한다. 삭제·이동은 검수용 사진에만 수행한다. 취소 검사는 각 조건마다 새 사진으로 시작한다.

### 먼저 확인할 6가지

- [ ] **01 촬영키와 순환**　새 폴더에서 일반만, 보조만, 일반·보조·음량키 교대로 각 6장씩 촬영한다. 상단 미리보기·실제 파일명·저장 사진의 표가 모두 아001 → 아002 → 오001 → 오002 → 이001 → 이002 순이어야 한다. 문구를 아·오 두 개로 줄여 일반·보조를 번갈아 누르면 아001 → 아002 → 오001 → 오002가 된다. 연속 번호로 바꾸면 오003부터 이어져야 한다.
- [ ] **02 앨범 음량키**　촬영 화면에서 폴더, 사진 목록, 사진 보기, 빠른 결과로 이동한다. 촬영과 줌 설정에서 각각 음량키를 누른 뒤 새 사진·번호 변화·줌 변화가 없어야 한다. 돌아오면 한 번 누를 때 한 번만 반응해야 한다.
- [ ] **03 촬영 취소**　A에서 찍고 빠른 편집으로 B를 선택하면 A의 사진이 남아야 한다. 다시 A로 돌아오면 취소할 수 있어야 한다. 프로젝트를 바꾸거나 순환문구 종류·목록 순서·반복 횟수·진행값을 바꾸면 삭제가 차단돼야 한다. 경로 경고창을 거치는 경우도 확인한다. 무관한 텍스트만 바꾸면 수정값을 보존하고 원본과 결과를 지운 뒤 순번을 한 번만 복원해야 한다.
- [ ] **04 갤러리 변경**　사진 보기와 빠른 결과의 이동·삭제, 사진 목록 삭제, 폴더의 다중 이동·삭제를 확인한다. 원본 또는 결과 하나만 바꿔도 남은 짝이 촬영 취소로 삭제되지 않고 순번이 유지돼야 한다. 폴더 이동·이름 변경은 하위 폴더까지 적용돼야 하며, 이름이 비슷한 옆 폴더와 새 촬영은 정상 취소돼야 한다.
- [ ] **05 편집 잠금과 연결**　촬영 직후, 저장 중, 미리보기, 취소 중에는 빠른 편집·상세편집·저장설정·양식 변경이 잠기고 종료 후 풀려야 한다. 파일명만, 폴더만, 양쪽 모두, 연결 없음의 네 경우를 비교한다. 두 편집창에서 연결된 셀은 같은 안내가 보이고 자동번호로 바꿀 수 없어야 한다. 모두 해제하면 전환할 수 있어야 한다.
- [ ] **06 표 합성 사본**　검수 사진에 표를 합성해 같은 이름으로 두 번 저장한다. 원본 외에 `_표.jpg`와 `_표 (1).jpg`가 생겨야 한다. 원본 내용·해상도, 촬영 양식, 다음 번호·문구와 촬영 취소 대상은 유지돼야 한다. 사본을 만든 뒤 실제로 한 장 찍어 다음 번호를 확인한다.

### 이어서 확인할 4가지

- [ ] **07 보조키·중복 이름**　드래그만으로 촬영되지 않아야 한다. 이동·회전 후 첫 촬영, 이전·다음, 되돌리기, 연속 입력, 미리보기 모드별 동작을 확인한다. 결과만 지운 뒤 같은 이름으로 다시 촬영한다. 원본 보기와 이동·삭제 대상 수를 확인해 예전 원본이 섞이지 않아야 한다.
- [ ] **08 빠른 편집**　텍스트·숫자·날짜·시간·순환문구·자동번호를 바꾼다. 키보드가 열린 상태에서 이동하고 완료·재진입·양식 교체 후 값과 날짜 형식이 보존되는지 확인한다. 빠른 편집과 상세편집의 종류별 색과 아이콘을 대조하고 파일명·폴더 미리보기와 실제 결과를 비교한다.
- [ ] **09 B2-2 저장설정**　파일명과 폴더 양쪽에서 2개·5개 블록, 긴 한글, 빈 셀, 가로·세로 병합, 큰 글꼴을 확인한다. 끌기·앞뒤 이동, 직접 입력·종류 변경·부분 추가·전체 교체 취소, 실행 취소·다시 실행을 확인한다.
  - 자동번호 설정에서 돌아오면 원래 탭을 유지하고, 여러 번 탭을 바꿔도 뒤로 한 번에 이전 메뉴로 돌아온다. 일반·Pro 한도도 확인한다.
  - 셀 날짜와 자체 날짜를 비교한다. 셀 변경·자정·순환문구 이동 시 지정된 출처만 바뀌고 자동번호는 끝에 한 번만 붙어야 한다.
  - 전체 보기와 저장 결과가 일치하고 도움말의 순서 변경·삭제·전체 보기 시연 중 실제 규칙은 바뀌지 않아야 한다.
- [ ] **10 표 합성 상세편집**　갤러리 사진과 원본 보기에서 모두 시작한다. 셀 탭·이전·다음 순환, 이동·두 손가락 확대, 네 모서리 배치, 양식 교체·실행 취소, 구조·병합·서식을 세로와 가로 사진에서 확인한다.
  - 상세편집에서 09의 2개·5개 구성을 적용하거나 취소하고 돌아온 뒤 내용·배치·탭을 비교한다.
  - 표와 저장설정의 번호 동기화·초기화, 합성 직전 이름·경로, 빈 셀·중복명·촬영일 누락 안내를 확인한다. 편집용 색·아이콘은 저장 사진에 남지 않아야 한다.

### 개발 환경에서 따로 확인할 2가지

- [ ] **11 촬영 저장 실패와 부분 삭제**　검수 환경에서 대기 3건 중 첫 저장을 실패시킨다. 상태 표시와 대기 자료가 남고 재시작해도 중복 저장이나 후속 번호·문구 진행이 없어야 한다. 실패·복구 중에는 05의 편집 잠금을 확인한다. 원본과 결과 일부만 삭제된 경우 남은 파일만 재시도하고 모두 삭제된 뒤 한 번만 복원한다. 대기 자료가 있으면 앱 데이터 삭제와 제거를 피한다.
- [ ] **12 합성 저장 실패**　저장공간 부족, 원본 접근 불가, 큰 사진 저장 실패를 재현한다. 원본과 기존 사본은 보존되고 실패한 새 사본만 정리돼야 한다. 원인을 해소하고 재시도하면 사본 한 장만 생겨야 한다.

**결과 기록**　빌드 커밋 · 기기와 Android 버전 · 항목 번호 · 통과/실패/미확인 · 재현 순서 · 기대값과 실제 파일명 · 증빙. 한 항목 안에 미확인 조건이 남으면 체크하지 않는다. 예기치 않은 촬영, 원본 손상, 다른 사진 삭제, 번호 불일치가 나오면 해당 사진과 설정을 보존하고 원인을 확인한다.

---

<details>
<summary>12월 28~29일 빌드별 검증 근거와 통합 전 항목</summary>

[통합 전 검수표 22개 항목](https://github.com/Dudozi-workshop/DZlog/blob/0a4c01da6c0db43f5df81fcaaff2f012b39dd559/docs/counter-seed-qa-checklist.md)에서 중복되는 동작을 묶었다. 아래 결과는 해당 시점의 소스에만 적용된다.

## 2026-12-28 · 촬영키 순환, 원본 연결, 저장 실패

Android 1.0.3 (`711c9da`)에서 분기한 검수본이다. 운영 앱과 동시 설치 가능하지만 공용 사진 경로가 겹칠 수 있다. 새 테스트 폴더에 검수용 사진만 준비한다.

### 자동 검증

- [x] Robolectric API 35 Compose 터치 테스트에서 화면 크기를 고정하고 일반·보조 셔터 각각에 아1 → 아2 → 오1 → 오2 → 이1 → 이2 순서의 미리보기를 제공했다. 두 버튼의 전달값이 일치하고 미리보기가 없는 동안 입력이 무시되며 재개 후 새 값을 사용한다.
- [x] 원본 폴더에만 동명 사진이 있을 때 두 폴더가 같은 중복 번호를 택한다. 저장 대기 이름은 겹치는 경로에만 예약되며 저장 후 해제된다.
- [x] 두 장 저장 중 실제 이름이 달라지면 이번 촬영으로 생성한 URI만 정리한다. 같은 이름의 다른 촬영 원본은 이동·삭제 계획에서 제외한다. 연결 기록이 없거나 모호한 경우도 확인했다.
- [x] 3건 중 첫 저장 실패 시 2·3번은 처리하지 않고 대기 JPEG를 보존한다. 실패 건은 확인 대상으로 남고 후속 순번은 확정되지 않는다. 자동 복구는 검증 범위에서 제외한다.
- [x] `testDebugUnitTest` 948건 통과, 실패·오류·건너뜀 0건. `assembleDebug` 성공. `apksigner verify` 및 16KB 페이지 정렬 검사 통과.
- 검수 패키지 `com.dudoziworkshop.dzlog.qa.capture1228` · APK SHA-256 `6afb3431cb686234fbcd7db33400e8489fcac8aa25d8f714862d42c9b03a3f43`

Windows에서 SQLite 재열기 검사는 테스트 JVM의 임시 폴더 경로를 단축해 확인했다. API 34 튜토리얼 직후 버튼 입력이 전달되지 않는 테스트 간 간섭은 API 35에서 실제 레이아웃 좌표로 터치하도록 분리했다. 전체 검사에 두 화면 검사를 모두 포함했다.

## 2026-12-28 · B2-2 파일명과 폴더 구성

Android 1.0.3의 촬영 순환 수정본 `9349bcb`을 기준으로 검수한다. 전용 빌드의 앱 ID는 `com.dudoziworkshop.dzlog.qa.b22`다. 운영 앱의 템플릿과 데이터를 공유하지 않는다.

### 자동 검증

관련 테스트 34개 클래스 189건 통과. 이 중 B2-2 전용 테스트는 8건이다. 검수 APK 빌드와 v2 서명, 별도 설치 ID를 확인했다.

- [x] 셀 연결과 직접 입력에 같은 문구를 넣고 같은 셀을 복제한 뒤 마지막 참조만 제거한다.
- [x] 병합에 가려진 셀, 자동번호 셀, 연결 ID 누락, 빈칸 부족과 부분 복사 순서를 점검한다.
- [x] 파일명과 폴더를 연달아 바꾼 뒤 실행 취소와 다시 실행으로 셀 ID와 날짜 형식을 복원한다.
- [x] 자동번호 동기화 전 마지막 구성요소가 숫자여도 번호로 오인하지 않는다. 동기화 후 번호 앞의 0을 보존한다.

## 2026-12-29 · 갤러리 표 합성 C안과 촬영 빠른 편집

이전 검수용 앱의 ID는 `com.dudoziworkshop.dzlog.qa.table29`다. 자동 테스트 970건 통과와 APK 서명을 확인했다. 이 빌드에는 일반·보조 촬영키 순환 수정과 B2-2 저장설정도 포함한다. 기존 앱과 설정은 분리되지만 기기의 사진 폴더는 공유할 수 있으므로 검수용 폴더와 템플릿을 사용한다.

### 자동 검증

- [x] 사본 이름 끝에 `_표.jpg`를 붙이고 중복 시 `_표 (1).jpg`부터 구분한다. 파일명 접두사 및 전체 검색으로 다음 촬영 번호를 계산할 때 두 형태를 모두 제외한다.
- [x] 원본 날짜, 표와 파일명 번호 일치, 상세편집의 번호 유지, 작업 단위 실행 취소·다시 실행, 병합 셀 탭과 세로·가로·정사각형 사진의 배치 범위를 검증한다.
- [x] 회전 사진의 방향을 바로잡는다. 축소 미리보기를 사용해도 사본은 원본 해상도로 별도 저장하고 원본 바이트는 보존한다. 폴더 조회 실패 시 저장을 중단하고 공개 실패 시 새 항목만 회수한다.
- [x] 빠른 편집의 여섯 종류 전환, 텍스트·숫자·날짜 형식 복원, 파일명·경로에 연결된 셀의 자동번호 전환 제한, 병합으로 가려진 셀 보호를 검증한다.

## 2026-12-29 · 촬영 취소와 갤러리 연동 수정 6건

이전 표 합성 검수본 `7f02e9d` 이후 변경이다. 이전 APK와 테스트 결과는 아래 검수를 포함하지 않는다.

### 코드 점검 및 빌드

- [x] 저장 완료 처리를 유지하면서 앨범에서 카메라 입력이 연결되지 않는지, 삭제 요청 전 일반 취소와 경고창 확인이 같은 검사를 거치는지 소스에서 확인했다.
- [x] 편집 허용 조건 1,024가지와 순환문구 일치 조건 64가지를 소스의 논리식으로 대조했다. Android 실행 결과는 맨 위의 검증 상태에서 구분한다.

</details>

<details>
<summary>기존 카운터 범위 A~D와 12월 17~18일 검수 이력</summary>

이전 검수에서 미확인으로 남은 항목은 당시 상태를 유지했다. 이번 변경과 겹치는 항목은 위 통합 검수표에서 먼저 확인한다.

## 목적
`includePathInCounterScope` / `includeFilenameInCounterScope` 2개 토글 조합에 따라
카운터 범위(scope)가 의도대로 분리되는지 검증한다.

## 공통 준비
1. 설정에서 카운터 자릿수(예: 3)를 고정.
2. TableEditor에서 COUNTER seed를 눈에 띄는 값(예: 50)으로 수동 변경해둔다.
3. Logcat에서 `DZlogCounter` 필터를 켠다.

## 시나리오 A: 저장경로 ON + 파일명 ON
1. 설정에서 두 토글 모두 ON.
2. 저장경로 변경 → scopeKey가 바뀌고 seed가 해당 범위의 stream next로 이동하는지 확인.
3. 파일명(카운터 prefix) 변경 → 동일하게 scopeKey 변경/seed 재동기화 확인.

## 시나리오 B: 저장경로 ON + 파일명 OFF
1. 저장경로 ON, 파일명 OFF.
2. 파일명만 변경 → scopeKey가 바뀌지 않고 기존 흐름이 유지되는지 확인.
3. 저장경로 변경 → scopeKey 변경, seed 재동기화 확인.

## 시나리오 C: 저장경로 OFF + 파일명 ON
1. 저장경로 OFF, 파일명 ON.
2. 저장경로만 변경 → scopeKey가 바뀌지 않는지 확인.
3. 파일명(카운터 prefix) 변경 → scopeKey 변경, seed 재동기화 확인.

## 시나리오 D: 저장경로 OFF + 파일명 OFF
1. 두 토글 모두 OFF.
2. 저장경로/파일명 변경 반복해도 scopeKey가 `global` 유지되는지 확인.
3. 카운터가 하나의 공용 흐름으로 이어지는지 확인.

## 로그 확인 키
- `scopeKey`
- `includePathInCounterScope`
- `includeFilenameInCounterScope`
- `isNewStream`
- `shouldResyncForScopeChange`
- `desiredSeed`

## 촬영 전 이전·다음과 순환문구 (Android, 2026-12-17)

[기준 수정](https://github.com/Dudozi-workshop/DZlog/commit/78613df33127502497fb60a91784a4e221978a80) · 문구별로 따로 · 아/오/이 각 2장 · 시작 위치 아1.
아래 항목은 실기기 검수용이다. 파일명에 문구가 있는 경우, 폴더에만 있는 경우, 표에만 있는 경우를 각각 확인한다.

- [ ] 촬영 전 다음 두 번 → 오1, 이전 → 아2. 넘긴 위치에 사진이 생기지 않는다.
- [ ] 오1 촬영 → 오2 → 촬영 → 이1. 상단 파일명, 표의 번호, 저장 사진의 워터마크를 비교한다.
- [ ] 두 번째 사진만 촬영 취소 → 오2. 첫 사진까지 취소 → 수동 이동 전 아1. 원본과 워터마크가 모두 삭제된 뒤 한 번만 복원한다.
- [ ] 이2에서 다음 → 아1, 아1에서 이전 → 이2. 아 2장·오 3장·이 1장으로 바꾸면 이1에서 이전 → 오3.
- [ ] 문구 두 개를 4장·2장으로 지정하고 두 번째만 바뀌는 지점의 번호가 1인지 확인한다. 모두 연속 번호로 지정하면 아1 → 아2 → 오3이다.
- [ ] 같은 폴더에 관찰_001.jpg가 있을 때 기존 사진이 보존되고 새 사진은 관찰_001 (2).jpg 등으로 구분되는지 확인한다. 중복 표시는 촬영 번호에 포함하지 않는다.
- [ ] 같은 파일명으로 번호가 돌아오는 지점에서 셔터와 음량키로 연속 촬영한다. 직전 번호가 저장 중이면 예약 해제 후 다시 촬영할 수 있어야 한다.
- [ ] 오1 촬영 뒤 같은 앱 세션에서 카메라 재진입 → 오2. 동기화 버튼을 누르면 저장 이력 기준으로 돌아간다.
- [ ] 같은 템플릿을 쓰는 다른 프로젝트로 전환하거나 템플릿을 편집·저장하면 이전 수동 이동값이 남지 않는다.

## 2026-12-17 · 날짜별 프로젝트와 작업 현황 B안

기준 커밋 `343f922`. QA 빌드 완료. 아래 항목은 실기기 검수 대기 중이다. 별도 설치본은 기존 앱의 내부 DB를 공유하지 않는다.

- [ ] v1에서 업데이트해 기존 사진·프로젝트·저장 경로를 확인한다. 번호 근거 없는 파일은 숫자를 보존한다.
- [ ] 일반 촬영 실패 시 프로젝트가 생기지 않고, 성공 후 같은 날 재실행하면 같은 프로젝트에 누적된다.
- [ ] 자정 직전 촬영 후 다음 날 저장해도 촬영일에 귀속된다. 다음 촬영은 새 날짜로 분리한다.
- [ ] 직접 선택한 프로젝트는 날짜가 바뀌어도 유지된다. 종료 후 일반 촬영으로 복귀한다.
- [ ] 두 장씩 순환할 때 아1 → 아2 → 오1 촬영 후 재실행하면 오2가 나온다. 수동 이전·다음, 동기화, 실행 취소 및 템플릿 전환도 확인한다.
- [ ] 원본과 결과 동시 저장은 한 장이다. 결과만 삭제하면 원본을 보여 주고 둘 다 삭제하면 집계에서 빠진다.
- [ ] 700과 900 구분, 중복 접미사, 번호 공백, 검색과 세 가지 정렬, 이름 변경 후 재집계를 확인한다.
- [ ] 대표 사진과 우측 수량 배지, 그룹 한정 조회, 뒤로 가기, 전체 보기 전환을 확인한다.

### 개발 환경 확인 결과

- [x] 변경 파일 공백 검사와 UI 계층 CounterManager 직접 사용 검사 통과
- [x] 임시 SQLite DB에서 실제 ALTER TABLE 문 실행 후 기존 두 행 유지, 신규 번호 저장, 무결성 확인
- [x] Gradle 8.13, JDK 21, SDK 36에서 assembleDebug 및 testDebugUnitTest 성공. 178개 테스트 클래스, 941개 통과, 실패·건너뜀 0개
- [x] Robolectric에서 Room v1 → v2 기존 행·프로젝트 연결 보존과 새 카운터 기록 확인
- [x] 기기 현지 자정 경계 검증. UTC 기준 시각을 현지 자정으로 가정했던 테스트 2건은 입력만 수정
- [x] 별도 설치용 DZlog QA daily1217 · com.dudoziworkshop.dzlog.qa.daily1217 · 압축 무결성, zipalign, APK 서명 v2 검증 완료
- APK SHA-256 `c8a598357617e498115256f82e6cf04f59428f2000c2b455ee3142f88a508da8`

## 2026-12-18 · 날짜별 자동 촬영 표시

- [ ] 홈·촬영 정보에 오늘 날짜와 (자동)이 보이고, 직접 지정 시 해당 프로젝트 이름이 보인다.
- [ ] 촬영 대상 선택 화면 두 곳에 날짜별 자동 촬영이 한 번 표시된다. 직접 만든 날짜 이름은 선택할 수 있고, 자동 항목은 이름을 수정해도 선택 목록에 나타나지 않는다.
- [ ] 프로젝트 관리에서 날짜별 작업 현황과 사진을 볼 수 있다. 과거 자동 프로젝트 상세에는 이어서 촬영 버튼이 없다.

- [x] 자동 프로젝트의 선택 목록 제외와 관리 목록 유지, 사용자 지정 날짜 이름 구분 테스트 포함 942개 통과
- [x] DZlog QA daily1218 별도 설치본 빌드, APK 서명 v2·정렬·압축 무결성 확인
- SHA-256 `f3aa2c52a751c6bd070bd6d30624cf263f1cd816d7e2986e434b92231b57f701`


## 2026-12-18 · Play 업데이트 후보 1.0.3 (7)

- [x] 콘솔에서 프로덕션 및 내부 테스트 1.0.2 (6), 코드 5 기사용 확인. 이전 vc5 후보 사용 중지.
- [x] DZlog 정책 문제 없음. 업로드 키 SHA-256이 서명 도구의 인증서 지문과 일치.
- [x] 3257cbd 빌드 및 린트, bundletool validate, 재압축 전후 각 항목 내용 일치 확인.
- 전달용 미서명 AAB SHA-256 `63d274e6707d750dd004a4ddb25c2e7f49d9c22aa5dc27a3839cdb8786101f24`
- [x] 등록된 업로드 키 서명, 서명 및 번들 구조 검증 완료. 서명본 SHA-256 `afa3b027f8381cecebca7e3f98ed67479c9024e8309d3a2d8282e04b7b18ff4a`
- [x] 2026-12-18 프로덕션 1.0.3 (7) 전체 출시 요청 1건 전송. 게시 개요의 검토 중인 변경사항에서 빠른 검사 실행 확인. 관리형 게시 꺼짐. 가독화 파일과 네이티브 디버그 기호 미첨부 경고 2건.
- [ ] 실기기 업데이트 설치 및 데이터 유지 확인, Google 검토 승인 및 실제 배포 확인

</details>
