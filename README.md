# closet-app

캠퍼스 센서 기온 기반 옷차림 추천 Android 앱 (Java, Android Studio)

## 담당
- 김동효, 오경원

## 범위
- BLE(Bluetooth Low Energy) 센서 데이터 수집
- 시작 설정(온보딩), 옷장, 포인트·쿠폰 화면
- 서버 업로드 형식은 `closet-project/api/openapi.yaml`을 유일한 기준으로 따른다

## 시작하기
1. Android Studio에서 **New Project → Empty Views Activity (Java)** 로 이 폴더에 프로젝트 생성
2. `local.properties`, 키 파일(`*.jks`)은 커밋하지 않는다 (`.gitignore` 참고)

## 브랜치 전략
- `main`: 발표·데모 가능한 상태만
- `develop`: 통합 브랜치
- `feature/<기능명>`: 기능 개발 → `develop`으로 PR(Pull Request, 병합 요청)
