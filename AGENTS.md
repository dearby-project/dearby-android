# Dearby Android 협업 기준

## 디자인

- 겉모양(색 · 글자 · 모서리 · 여백 · 버튼 · 배지 · 카드 · 입력 칸의 생김새)은 웹 디자인 시스템을 따라 웹 · iOS와 같게 맞춘다(2026-11-16 사용자 결정). 값은 `shared/ui`의 토큰(`DearbyColors` · `DearbyTypography` · `DearbyShapes` · `DearbySpacing`)과 공용 부품(`DearbyButton` · `DearbyCard` · `DearbyTextField` 등)에만 두고 화면에 숫자 · 색을 직접 적지 않는다. 회색 채움은 쓰지 않는다(구분은 그림자 · 선 · 여백).
- 면의 경계는 외곽선이 아니라 그림자 면으로 낸다(2026-11-16 사용자 결정, 웹과 같게): 카드 · 줄 묶음(`DearbyGroup`) · 바탕색 버튼 · 민트 버튼은 테두리 없이 `dearbyControlShadow`(웹 `shadow-control`, 다크는 0.5dp 선)를 쓴다. 선이 남는 곳은 입력 칸 · 분할 전환(`DearbySegmented`)의 옅은 1dp 테두리색 선과 줄 사이 구분선뿐이고, Material 3 기본 외곽선(OutlinedButton · OutlinedCard · AssistChip · SegmentedButton의 선)은 쓰지 않는다.
- 다크는 그림자가 보이지 않아 밝기로 높이를 나타낸다(2026-11-16 사용자 결정, 웹과 같게): 바탕 `#0F1112` → 카드 면 `cardFill()`(`#171A1B`, 0.5dp 흰색 6% 선) → 조작 면 · 떠 있는 면 `controlFill()`(`#1F2325`, 위쪽 안쪽 1dp 흰색 8% 선 + 0.5dp 흰색 6% 선). 화면에서 `colorScheme.background`로 면을 직접 칠하지 않고 이 역할과 공용 부품을 쓴다. 입력 칸 · 칩 · 테두리 배지는 면을 올리지 않고 선만 둔다(다크에서 바탕은 투명).
- 탭 막대 · 화면 이동 · 애니메이션과 시스템 동작(리플, 예측형 뒤로 가기, edge to edge, 바텀 시트 · 대화상자 · 메뉴가 열리고 닫히는 방식, 당겨서 새로 고침)은 Android 관례를 따른다. 같은 역할의 Material 3 컴포넌트가 있으면 그것을 쓰고 색 · 모서리만 토큰으로 맞추며, 네이티브 대응물이 없는 요소만 직접 그린다.
- 웹 값을 그대로 옮기면 Android 관례나 접근성(대비, 누르는 영역 48dp, 리플)이 깨지는 곳은 Android 쪽을 지키고 README "테마"에 까닭을 적는다.
- 누름 표현은 Material 3 컴포넌트와 `Modifier.clickable`의 기본 리플을 그대로 쓰고, 눌린 바탕을 직접 그리지 않는다.
- 값을 복사하면 Android 13(API 33) 이상은 시스템이 복사 확인을 띄우므로 앱은 따로 알리지 않는다. 12L(API 32) 이하에서만 앱 안 알림(Snackbar)으로 "복사했어요"를 알린다.
- 겉모양 값의 원천은 웹 디자인 시스템([dearby-design-system](https://github.com/fixabley/dearby-design-system)의 `src/styles.css` 토큰과 `src/components`)이다. 화면의 구조와 정보 배치는 claude.ai 아티팩트 시안 [NT7wjjRMjWdSkQn3D4GzS6](https://claude.ai/artifact/NT7wjjRMjWdSkQn3D4GzS6)을 따른다.

## 구조

- 패키지는 웹과 같은 FSD 계층 이름(app · views · widgets · features · entities · shared)으로 나누고 아래로만 참조한다. 빈 패키지는 미리 만들지 않고 쓸 때 만든다.

## 확인

- 화면 확인은 실기기 원격 디버깅으로만 한다. 에뮬레이터를 띄우지 않고, 기기가 연결되어 있지 않으면 화면 확인을 건너뛰고 실행하지 않았다고 적는다. `./gradlew assembleDebug`처럼 기기를 띄우지 않는 빌드 검사는 쓴다.
- 사용자와 합의하기 전에는 새 자동 테스트(테스트 소스 폴더 · 테스트 의존성 포함)를 만들지 않는다.
- 코드를 바꾸면 `./gradlew ktlintCheck`와 `./gradlew assembleDebug`를 돌린다. 실제로 돌린 것만 통과로 적는다.

## 비밀 값

- 서명 키(.jks · .keystore), 그 비밀번호, API 비밀 값은 커밋하지 않는다. 출시 서명 키는 저장소 밖에 둔다.
