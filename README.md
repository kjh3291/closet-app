# closet-app

캠퍼스 옷장 Android 앱 (Java, Android 8.0 / API 26 이상, BLE 지원 기기)
API 명세 기준 (0.3.1): [`closet-project/api/openapi.yaml`](https://github.com/kjh3291/closet-project/blob/ed15ffee4a8695e0f005e0a32195de22d7471eb3/api/openapi.yaml)

## 구조와 담당
패키지: `kr.ac.chungbuk.closet`

| 경로 | 내용 | 화면 | 담당 |
|---|---|---|---|
| `ble/` | 10초 스캔, -80dBm·10분 이내 패킷 선택, 파싱, 연구실 전송(최대 3회 재시도) | — | 오경원 |
| `onboarding/` | 권한 안내, 키·체중(앱에서 BMI 구간만 계산), 선호 스타일 1~3개 | U1, U10 | 오경원 |
| `home/` | 추천 카드, 아바타, 피드백, 센서 지도 | U2, U3 | 김동효 |
| `collect/` | 스캔 중 화면(오경원) + 수집 결과 화면(김동효) | U4, U5 | 오경원·김동효 |
| `closet/` | 옷장, 아바타 착용 | U6 | 김동효 |
| `reward/` | 포인트·교환, 쿠폰함 | U7, U8 | 김동효 |
| `api/` | 앱 HTTP 클라이언트, 응답 모델 | — | 공통 |
| `assets/` | 의복 이미지 `clothes/<의복 ID>.png`(예: `coat_wool_01.png`), 아바타 `avatar/`, 히어로 배경 `backgrounds/`. 규격은 [`docs/avatar-assets.md`](docs/avatar-assets.md) | — | 김동효 |
| `app/src/test/` | 패킷 파싱 단위 테스트 | — | 오경원 |

## 지켜야 할 것
- 키·체중 원본은 서버로 보내지 않는다. `bmi_band`(THIN/NORMAL/HEAVY)만 보낸다
- 수집·교환 요청에는 앱이 만든 `request_id`(UUID v4)를 붙인다. 재시도할 때 같은 번호를 쓴다
- 앱에는 서버 주소만 넣는다 (빌드 설정). 키는 넣지 않는다

## 시작하기

Android Studio에서 이 레포를 열거나 JDK 17 이상과 Android SDK 36으로 빌드한다.

```bash
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

서버가 준비되기 전에는 `closet-project`에서 이 앱과 호환되는 명세 0.3.1으로 Prism을 실행한다. 다음 명령은 현재 작업 브랜치를 바꾸지 않는다.

```bash
git fetch origin main
mock_dir=$(mktemp -d)
git show ed15ffee4a8695e0f005e0a32195de22d7471eb3:api/openapi.yaml > "$mock_dir/openapi.yaml"
npx @stoplight/prism-cli mock "$mock_dir/openapi.yaml"
```

1. 에뮬레이터에서 debug 앱을 열어 키·체중과 스타일을 입력하고 저장한다. 기본 debug 주소는 `http://10.0.2.2:4010`이다.
2. **테스트 센서로 수집**을 누르면 예제 패킷을 파싱해 가짜 서버에 저장을 요청한다. 실제 연구실 전송 상태는 **설정 대기**로 표시된다.
3. **설정**에서 서버에 저장된 현재 BMI 구간과 BMI·피드백·맞춤 요청 보정값을 확인하고 프로필을 다시 저장할 수 있다.

실서버를 연결할 때는 HTTPS 주소를 `-PclosetApiUrl=https://서버호스트`로 넘긴다. 예제 버튼은 기본 debug 서버를 쓸 때만 나타난다.

## BLE 연동

- 센서 공용 API v4에 따라 Service UUID `0x181A`의 광고를 파싱한다. 일반 센서는 8바이트이며, `opensrc1~5`는 13바이트 이상에서 앞 13바이트를 사용한다. 수업용 주소 매핑은 `S7`, `S15`, `S31`, `S32`, `S33`이다. `FixturePacket`은 기본 모의 서버 전용이다.
- HTTPS 팀 서버로 설정한 빌드에서 유효한 실기기 패킷을 수집하면 연구실 `mode=mobile` 전송도 시도한다. 최초 전송과 최대 3회 재시도가 하나의 3초 제한 안에서 실행된다. 기본 Prism 빌드는 연구실 전송을 끈다.
- 연구실 전송과 A6 업로드는 병렬로 실행한다. 연구실 전송 결과는 앱에 보관해 U5에 넘긴다. A6 요청에는 `lab_sent`를 보내지 않는다.
- A6는 한 번에 최대 4초 동안 응답을 기다린다. 시간 초과나 재시도 가능 응답이 오면 같은 `request_id`와 본문으로 A6만 다시 보낸다. 서버는 0.2.0 보류 본문의 추가 필드를 무시하므로 이전 요청도 보관한 그대로 다시 보낸다.
- A6의 `measured_at`과 연구실의 `time`은 같은 BLE 측정 초를 사용한다. 실기기 검증 시에는 연구실 최신값의 `mobile` 측정 시각(KST)을 UTC로 바꿔 같은 센서의 A6 시각과 비교한다.
- 성공 응답의 `sensor_name`과 `temperature_c`를 사용한다. 센서 데이터와 연구실 전송 결과를 담은 `CollectResult`로 U5에 넘길 수 있다. 현재 앱은 수집 화면에 저장 완료 문구를 표시한다.

## 협업 규칙
[closet-project/CONTRIBUTING.md](https://github.com/kjh3291/closet-project/blob/main/CONTRIBUTING.md)를 따른다.
릴리스: 시연 전 `v1.0.0` 태그, APK는 GitHub Releases에 올린다.
