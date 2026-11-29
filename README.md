# closet-app

캠퍼스 옷장 Android 앱 (Java, Android 8.0 / API 26 이상, BLE 지원 기기)
API 명세 기준: [`closet-project/api/openapi.yaml`](https://github.com/kjh3291/closet-project/blob/main/api/openapi.yaml)

## 구조와 담당
패키지: `kr.ac.chungbuk.closet`

| 경로 | 내용 | 화면 | 담당 |
|---|---|---|---|
| `ble/` | 10초 스캔, -80dBm·10분 이내 패킷 선택, 파싱, 연구실 전송(최대 3회 재시도) | — | 오경원 |
| `onboarding/` | 권한 안내, 키·체중(앱에서 BMI 구간만 계산), 선호 스타일 1~3개 | U1 | 오경원 |
| `home/` | 추천 카드, 아바타, 피드백, 센서 지도 | U2, U3 | 김동효 |
| `collect/` | 스캔 중 화면(오경원) + 수집 결과 화면(김동효) | U4, U5 | 오경원·김동효 |
| `closet/` | 옷장, 아바타 착용 | U6 | 김동효 |
| `reward/` | 포인트·교환, 쿠폰함 | U7, U8 | 김동효 |
| `api/` | Retrofit 클라이언트, 응답 모델 | — | 공통 |
| `res/drawable/clothes/` | 의복 이미지 (파일명 = 의복 ID, 예: `coat_wool_01.png`) | — | 김동효 |
| `app/src/test/` | 패킷 파싱 단위 테스트 | — | 오경원 |

## 지켜야 할 것
- 키·체중 원본은 서버로 보내지 않는다. `bmi_band`(THIN/NORMAL/HEAVY)만 보낸다
- 수집·교환 요청에는 앱이 만든 `request_id`(UUID v4)를 붙인다. 재시도할 때 같은 번호를 쓴다
- 앱에는 서버 주소만 넣는다 (빌드 설정). 키는 넣지 않는다

## 시작하기
1. Android Studio → **New Project → Empty Views Activity**, Language **Java**, Minimum SDK **API 26**, 패키지 `kr.ac.chungbuk.closet`, 저장 위치는 이 레포 폴더
2. 서버가 준비되기 전에는 가짜 서버로 개발:
   ```bash
   # closet-project 폴더에서
   npx @stoplight/prism-cli mock api/openapi.yaml   # http://localhost:4010
   ```
   에뮬레이터에서는 `http://10.0.2.2:4010`으로 접속

## 협업 규칙
[closet-project/CONTRIBUTING.md](https://github.com/kjh3291/closet-project/blob/main/CONTRIBUTING.md)를 따른다.
릴리스: 시연 전 `v1.0.0` 태그, APK는 GitHub Releases에 올린다.
