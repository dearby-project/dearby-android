# Dearby Android 협업 기준

## 디자인

- 겉모양(색 · 글자 · 모서리 · 여백 · 버튼 · 배지 · 카드 · 입력 칸의 생김새)은 웹 디자인 시스템을 따라 웹 · iOS와 같게 맞춘다(2026-11-16 사용자 결정). 값은 `shared/ui`의 토큰(`DearbyColors` · `DearbyTypography` · `DearbyShapes` · `DearbySpacing`)과 공용 부품(`DearbyButton` · `DearbyCard` · `DearbyTextField` 등)에만 두고 화면에 숫자 · 색을 직접 적지 않는다. 회색 채움은 쓰지 않는다(구분은 그림자 · 선 · 여백).
- 모양은 NT7 시안 그대로 한다(2026-11-17 사용자 결정, 같은 날의 "평평하게" · "회색 바탕" · "옅은 카드 면 `#F4F6F6`" · 내 활동 23번 카드 결정을 대신함): 라이트는 흰 바탕에 흰 면 카드와 부드러운 그림자(`Modifier.dearbyShadow`, 시안 `0 2px 14px rgba(20,32,31,.08)`), 떠 있는 반투명 탭 막대 · 앱 막대 단추 알약(`DearbyGlass`, 흐림은 Android 12 이상 `BlurEffect`, 그 밑은 반투명 면으로 근사), 흰 바탕 + 구분선 목록, 간결 행(왼쪽 64 열: 종류 → 썸네일 → 상태 → LIVE, 글 열: 조직 줄 → 제목 → 정보 줄들, 아래 진행 막대). 다크는 밝기로 높이를 나타낸다: 바탕 `#0F1112` → 카드 면 · 떠 있는 면 `cardFill()` · `controlFill()`(`#202427`) + 0.5dp 흰색 6% 선. 화면에서 `colorScheme.background`로 면을 직접 칠하지 않고 이 역할과 공용 부품을 쓴다. 시안과 계약이 다르면 동작 · 문구는 계약(`dearby-contracts/product`)을 따른다.
- 전환 · 애니메이션은 기본 부품의 것을 살린다(2026-11-17 사용자 결정): Navigation Compose 기본 enter/exit, `ModalBottomSheet`, `AnimatedVisibility` · `animateItem`(LazyColumn 넣고 빼기), 예측형 뒤로 가기(`enableOnBackInvokedCallback`). 직접 만든 긴 애니메이션은 두지 않고, 기기의 "동작 줄이기"면 화면 전환을 없앤다(`DearbyMotion`). 탭 막대 · 화면 이동 · 애니메이션과 시스템 동작(리플, 예측형 뒤로 가기, edge to edge, 바텀 시트 · 대화상자 · 메뉴가 열리고 닫히는 방식, 당겨서 새로 고침)은 Android 관례를 따른다. 같은 역할의 Material 3 컴포넌트가 있으면 그것을 쓰고 색 · 모서리만 토큰으로 맞추며, 네이티브 대응물이 없는 요소만 직접 그린다.
- 웹 값을 그대로 옮기면 Android 관례나 접근성(대비, 누르는 영역 48dp, 리플)이 깨지는 곳은 Android 쪽을 지키고 README "테마"에 까닭을 적는다.
- 누름 표현은 Material 3 컴포넌트와 `Modifier.clickable`의 기본 리플을 그대로 쓰고, 눌린 바탕을 직접 그리지 않는다.
- 값을 복사하면 Android 13(API 33) 이상은 시스템이 복사 확인을 띄우므로 앱은 따로 알리지 않는다. 12L(API 32) 이하에서만 앱 안 알림(Snackbar)으로 "복사했어요"를 알린다.
- 겉모양 값의 원천은 웹 디자인 시스템([dearby-design-system](https://github.com/fixabley/dearby-design-system)의 `src/styles.css` 토큰과 `src/components`)이다. 화면의 구조와 정보 배치는 claude.ai 아티팩트 시안 [NT7wjjRMjWdSkQn3D4GzS6](https://claude.ai/artifact/NT7wjjRMjWdSkQn3D4GzS6)을 따른다.

## 구조

- 패키지는 웹과 같은 FSD 계층 이름(app · views · widgets · features · entities · shared)으로 나누고 아래로만 참조한다. 빈 패키지는 미리 만들지 않고 쓸 때 만든다.

## 확인

- 화면 확인은 이미 떠 있는 에뮬레이터(`emulator-5554`)에서 디버그 가짜 데이터로 한다(NT7 갈아엎기 작업, 2026-11-17 사용자 지시). 실기기에는 명령을 보내지 않는다(설치는 사용자가 한다). 연결된 에뮬레이터가 없으면 화면 확인을 건너뛰고 실행하지 않았다고 적는다. `./gradlew assembleDebug`처럼 기기를 띄우지 않는 빌드 검사는 쓴다.
- 사용자와 합의하기 전에는 새 자동 테스트(테스트 소스 폴더 · 테스트 의존성 포함)를 만들지 않는다.
- 코드를 바꾸면 `./gradlew ktlintCheck`와 `./gradlew assembleDebug`를 돌린다. 실제로 돌린 것만 통과로 적는다.

## 비밀 값

- 서명 키(.jks · .keystore), 그 비밀번호, API 비밀 값은 커밋하지 않는다. 출시 서명 키는 저장소 밖에 둔다.
