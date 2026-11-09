# Dearby Android 협업 기준

## 디자인

- 플랫폼 네이티브 디자인을 지향한다. 같은 역할의 Material 3 컴포넌트가 있으면 그것을 쓰고, 배치와 동작은 One UI 관례를 따른다. 구조와 정보 배치는 시안에 맞추되 표현 관용구는 Android를 따르고, 네이티브 대응물이 없는 요소만 직접 그린다.
- 누름 표현은 Material 3 컴포넌트와 `Modifier.clickable`의 기본 리플을 그대로 쓰고, 눌린 바탕을 직접 그리지 않는다.
- 값을 복사하면 Android 13(API 33) 이상은 시스템이 복사 확인을 띄우므로 앱은 따로 알리지 않는다. 12L(API 32) 이하에서만 앱 안 알림(Snackbar)으로 "복사했어요"를 알린다.
- 디자인 원천은 claude.ai 아티팩트 시안 [NT7wjjRMjWdSkQn3D4GzS6](https://claude.ai/artifact/NT7wjjRMjWdSkQn3D4GzS6)이다.

## 구조

- 패키지는 웹과 같은 FSD 계층 이름(app · views · widgets · features · entities · shared)으로 나누고 아래로만 참조한다. 빈 패키지는 미리 만들지 않고 쓸 때 만든다.

## 확인

- 화면 확인은 실기기 원격 디버깅으로만 한다. 에뮬레이터를 띄우지 않고, 기기가 연결되어 있지 않으면 화면 확인을 건너뛰고 실행하지 않았다고 적는다. `./gradlew assembleDebug`처럼 기기를 띄우지 않는 빌드 검사는 쓴다.
- 사용자와 합의하기 전에는 새 자동 테스트(테스트 소스 폴더 · 테스트 의존성 포함)를 만들지 않는다.
- 코드를 바꾸면 `./gradlew ktlintCheck`와 `./gradlew assembleDebug`를 돌린다. 실제로 돌린 것만 통과로 적는다.

## 비밀 값

- 서명 키(.jks · .keystore), 그 비밀번호, API 비밀 값은 커밋하지 않는다. 출시 서명 키는 저장소 밖에 둔다.
