# 변경 이력

## [v1.0.13] — 2026-12-15

### 📦 변경 사항
- ✨ feat: Minecraft 26.2 빌드 다시 지원

26.2 사용자도 받을 수 있도록 버전 표에 26.2(Fabric API 0.161.2+26.2)를 되돌린다. 앞선 정리에서 26.2까지 잘못 뺐다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 🐛 fix: 26.2 HUD 배경 텍스처 import 분기 복구

26.2는 AddressMode·FilterMode가 com.mojang.blaze3d.textures 패키지에 있어 버전별 import를 되돌린다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 📝 docs: gradle.properties 설명에 26.2 추가

-Pmc=26.2로도 빌드할 수 있음을 적는다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 👷 ci: 26.2 jar도 빌드해 릴리즈

빌드 매트릭스에 26.2를 되돌려 릴리즈에 26.2·26.3·26.4 jar를 함께 올린다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 📝 docs: README 지원 버전에 26.2 추가

지원 표·배포 파일 예시·빌드 방법에 26.2를 되돌린다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 버전 v1.0.13 빌드 카운터 업데이트 [skip ci]


## [v1.0.12] — 2026-12-14

### 📦 변경 사항
- 🔥 remove: Minecraft 1.21.x 프로젝트 삭제

1.21.x 지원을 v1.0.11을 마지막으로 끝내므로 루트의 Yarn 기반 1.21.x 소스와 빌드 설정을 지운다. 이후 26.x판을 루트로 옮긴다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 🚚 move: 26.x 프로젝트를 mc26.3에서 저장소 루트로 이동

1.21.x를 지웠으므로 26.x판이 이 저장소의 유일한 프로젝트다. 하위 폴더 없이 루트에서 빌드하도록 파일을 그대로 옮긴다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ✨ feat: Minecraft 26.3·26.4 여러 버전 빌드 스크립트 추가

-Pmc=26.3|26.4로 버전을 고르고, 소스의 //#if 주석으로 버전마다 다른 줄을 걸러 build/pp에 옮긴 사본을 컴파일한다. 한 소스로 버전별 jar를 만들기 위해서다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 🔧 config: Loom 1.20.2로 올리고 여러 버전 빌드 적용

Loom 1.19.6은 26.4 설정에 실패한다. mc.gradle을 적용하고, 소스 jar가 전처리한 소스를 묶도록 순서를 맞춘다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 📝 docs: gradle.properties 설명을 26.3·26.4 기준으로 수정

1.21.x 폴더 안내를 지우고 -Pmc로 다른 버전을 고른다는 설명으로 바꾼다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ✨ feat: 명령 자동 완성 도우미 추가

26.4에는 SharedSuggestionProvider가 없어 두 버전에서 같이 쓰는 제안 함수를 둔다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ♻️ refactor: 작물 가격 명령 자동 완성을 CommandSuggest로 변경

26.4에서 사라진 SharedSuggestionProvider 대신 공용 도우미를 쓴다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ♻️ refactor: HUD 명령 자동 완성을 CommandSuggest로 변경

26.4에서 사라진 SharedSuggestionProvider 대신 공용 도우미를 쓴다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 🐛 fix: 26.4 HUD 렌더 람다와 단축키 등록 대응

26.4는 HudElement가 인자 하나만 받으므로 버전별로 나누고, 단축키는 두 버전 공통 생성자로 만든다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 🐛 fix: 26.4 HUD 편집 화면 렌더 메서드 대응

26.4는 extractRenderState·extractBackground에 마우스 인자가 없어 context.mouseX()/mouseY()를 쓰도록 나눈다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 🐛 fix: 26.4 HUD 배경 이미지 텍스처 대응

26.4에는 DynamicTexture·RenderPipelines가 없어 TextureResources로 만들고 텍스처 뷰·샘플러로 그린다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ✅ test: 사용자 배경 이미지 HUD 스크린샷 단계 추가

버전마다 바뀐 텍스처 코드를 확인하도록 배경 그림을 넣고 HUD를 찍는다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 👷 ci: 1.21.x 빌드를 빼고 26.3·26.4만 빌드

1.21.x 지원을 끝냈으므로 1.21.x 매트릭스 작업을 지우고, 루트에서 -Pmc로 26.3·26.4 jar를 만들어 릴리즈에 올린다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 📝 docs: README를 26.3·26.4 전용으로 정리

1.21.x 지원 표·빌드 안내를 지우고 지원 종료와 -Pmc 빌드 방법을 적는다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 버전 v1.0.12 빌드 카운터 업데이트 [skip ci]

- CHANGELOG.md v1.0.12 업데이트 [skip ci]


## [v1.0.11] — 2026-12-05

### 📦 변경 사항
- 🔥 remove: HUD 시간당 수익 행 다시 제거(1.21.x)

3월에 뺀 시간당 수익 행이 12월 HUD 카드 렌더러 분리 때 다시 들어갔다. 행과 계산을 지우고 카드 높이를 92에서 82로 줄인다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 🔥 remove: HUD 시간당 수익 행 다시 제거(26.3)

1.21.x와 같이 시간당 수익 행과 계산을 지우고 카드 높이를 92에서 82로 줄인다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 🌐 i18n: 쓰지 않는 시간당 수익 문구 제거(한국어, 1.21.x)

HUD에서 시간당 수익 행을 뺐으므로 rate_label·value_per_hour_label 문구를 지운다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 🌐 i18n: 쓰지 않는 시간당 수익 문구 제거(영어, 1.21.x)

HUD에서 시간당 수익 행을 뺐으므로 rate_label·value_per_hour_label 문구를 지운다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 🌐 i18n: 쓰지 않는 시간당 수익 문구 제거(한국어, 26.3)

HUD에서 시간당 수익 행을 뺐으므로 rate_label·value_per_hour_label 문구를 지운다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 🌐 i18n: 쓰지 않는 시간당 수익 문구 제거(영어, 26.3)

HUD에서 시간당 수익 행을 뺐으므로 rate_label·value_per_hour_label 문구를 지운다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 버전 v1.0.11 빌드 카운터 업데이트 [skip ci]

- CHANGELOG.md v1.0.11 업데이트 [skip ci]


## [v1.0.10] — 2026-12-05

### 📦 변경 사항
- 🔖 chore: 빌드 번호를 기존 릴리스 v1.0.9 다음(1.0.10)으로 맞춤

기존 v1.0.6~v1.0.9 릴리스와 번호가 겹치지 않고 최신 릴리스가 되도록 카운터를 올린다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 버전 v1.0.10 빌드 카운터 업데이트 [skip ci]

- CHANGELOG.md v1.0.10 업데이트 [skip ci]


## [v1.0.5] — 2026-12-05

### 📦 변경 사항
- 📝 docs: 자동 설치기 안내 삭제, 자동 업데이트 없음 문구만 유지 [skip ci]

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 🔥 remove: 설치기 실행용 배치 파일 제거 [skip ci]

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 🔥 remove: 자동 설치기 스크립트 제거 [skip ci]

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 🐛 fix: 1.21.4·1.21.5에서 HUD 크기 조절이 적용되지 않던 문제 수정

JOML Matrix3x2fStack 클래스가 구버전에도 있어 행렬 API를 잘못 판정했다. getMatrices() 반환 객체의 실제 타입으로 판정하고, 변환이 일부만 적용되면 되돌린다. 1.21.4~1.21.11 클라이언트 게임테스트로 100/150/60% 폭이 1:1.5:0.6임을 확인했다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 버전 v1.0.5 빌드 카운터 업데이트 [skip ci]

- CHANGELOG.md v1.0.5 업데이트 [skip ci]


## [v1.0.4] — 2026-12-04

### 📦 변경 사항
- ⚡ perf: HUD 설정 저장을 지연·원자적 쓰기로 바꿔 슬라이더 조작 시 파일 쓰기 폭주 방지

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ⚡ perf: 배경 이미지 파일 상태 확인을 매 프레임에서 1초 간격으로 제한

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 💄 style: HUD 카드 렌더러 분리, 상태 알약·시간당 수익·그림자·그라데이션 적용과 표시값 캐시

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ♻️ refactor: HUD 그리기를 HudRenderer로 위임하고 설정 저장 시점(틱·접속 종료·게임 종료) 연결

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 💄 style: 편집 화면의 배경 제거 버튼을 패널 안으로 옮기고 패널 스타일·간격 개선

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 🌐 i18n: 시간당 수익 문구 추가(영어)

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 🌐 i18n: 시간당 수익 문구 추가(한국어)

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ⚡ perf: HUD 설정 저장을 지연·원자적 쓰기로 바꿔 슬라이더 조작 시 파일 쓰기 폭주 방지

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ⚡ perf: 배경 이미지 파일 상태 확인을 매 프레임에서 1초 간격으로 제한

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 💄 style: HUD 카드 렌더러 분리, 상태 알약·시간당 수익·그림자·그라데이션 적용과 표시값 캐시

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ♻️ refactor: HUD 그리기를 HudRenderer로 위임하고 설정 저장 시점(틱·접속 종료·게임 종료) 연결

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 💄 style: 편집 화면의 배경 제거 버튼을 패널 안으로 옮기고 패널 스타일·간격 개선

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 🌐 i18n: 시간당 수익 문구 추가(영어)

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 🌐 i18n: 시간당 수익 문구 추가(한국어)

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ⚡ perf: 틱마다 두 번 훑던 인벤토리 스캔을 한 번으로 통합

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 버전 v1.0.4 빌드 카운터 업데이트 [skip ci]

- CHANGELOG.md v1.0.4 업데이트 [skip ci]


## [v1.0.3] — 2026-12-04

### 📦 변경 사항
- ✨ feat: HUD 크기(50~200%) 설정 저장 추가

카드 렌더 배율을 hudScalePercent로 저장하고 불러오도록 해 HUD 크기 조절의 기반을 만든다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ✨ feat: 마인크래프트 내부 이름 리플렉션 보조 클래스 추가

배포 jar는 intermediary 이름으로 바뀌므로 문자열 리플렉션이 매핑 해석기를 거치도록 공통 헬퍼를 둔다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ✨ feat: 버전별 행렬 스택 차이를 흡수하는 HUD 크기 변환 추가

1.21.7 이전 MatrixStack과 이후 Matrix3x2fStack의 이동·확대 호출을 하나로 맞춰 HUD 배율을 적용한다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ♻️ refactor: 배경 이미지 텍스처 로딩을 MinecraftReflect 기반으로 정리

클래스·메서드 이름 해석을 공통 헬퍼로 옮겨 배포 환경에서도 배경 이미지가 그려지게 한다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ✨ feat: HUD 편집 화면에 크기 슬라이더와 위치 초기화 추가

배경 설정 패널에 크기 슬라이더, 위치 초기화 버튼을 더하고 배율을 반영해 카드를 그리고 스냅한다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ✨ feat: /hud size 와 /hud position reset 명령 추가

HUD 크기를 50~200%로 설정·조회하고, 드래그로 옮긴 위치를 기본(우상단)으로 되돌릴 수 있게 한다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 🐛 fix: 자동완성에 작물 별칭이 중복 표시되던 문제 수정

별칭 전체 대신 작물당 대표 이름만 제안해 같은 작물이 여러 개로 보이지 않게 한다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ✨ feat: HUD 카드를 설정한 크기로 그리도록 변경

배율을 적용해 위치를 계산하고 카드를 확대·축소해 그린다. 지원하지 않는 버전에서는 원래 크기로 그린다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 🌐 i18n: HUD 크기·위치 초기화 영어 문구 추가

크기 슬라이더와 /hud size, 위치 초기화에 쓰는 영어 번역을 추가한다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 🌐 i18n: HUD 크기·위치 초기화 한국어 문구 추가

크기 슬라이더와 /hud size, 위치 초기화에 쓰는 한국어 번역을 추가한다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 🔧 chore: 26.3 전용 Gradle 설정 추가

1.21.x와 별도 빌드로 분리하기 위해 mc26.3에 독립 settings.gradle을 둔다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 🔧 chore: 26.3 빌드 속성 추가

Minecraft 26.3, Fabric Loader 0.20.1, Fabric API 0.167.0+26.3 기준 버전을 정의한다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ✨ feat: Minecraft 26.3 빌드 스크립트 추가

Loom 1.19.6, Java 25, 클라이언트 게임테스트를 설정하고 버전은 CI가 넘긴 값을 쓴다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 🔧 chore: 26.3용 Gradle 래퍼 추가

Gradle 9.9.3 래퍼와 Java 25 데몬 설정을 추가한다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ✨ feat: 26.3용 fabric.mod.json 추가

minecraft ~26.3, Java 25 이상, Fabric Loader 0.20 이상을 요구하도록 선언한다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 🌐 i18n: 26.3 영어 번역 추가

26.3의 키 카테고리 이름(key.category.crophud.main)에 맞춰 영어 문구를 둔다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 🌐 i18n: 26.3 한국어 번역 추가

26.3의 키 카테고리 이름(key.category.crophud.main)에 맞춰 한국어 문구를 둔다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ✨ feat: 26.3용 모드 초기화 추가

가격·HUD 위치 저장소와 수확 추적기를 클라이언트 시작 시 준비한다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ✨ feat: 26.3용 세션 상태 보관 클래스 추가

HUD가 읽는 수확량·활성 시간·예상 수익 등 현재 세션 값을 보관한다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ✨ feat: 26.3 HUD 등록·키·명령 초기화 구현

HudElementRegistry와 KeyMappingHelper를 직접 써 리플렉션 없이 HUD를 그리고 편집 키를 등록한다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ✨ feat: 26.3용 배경 이미지 텍스처 구현

DynamicTexture와 GUI_TEXTURED 파이프라인으로 사용자 배경 이미지를 선형 필터로 그린다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ✨ feat: 26.3용 배경 이미지 가공기 이식

선택한 이미지를 카드 비율에 맞게 잘라 config 폴더에 PNG로 저장한다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ✨ feat: 26.3용 HUD 편집 화면 구현

SDL 입력 체계에 맞춰 GLFW 폴링 대신 마우스 이벤트로 드래그·슬라이더를 처리한다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ✨ feat: 26.3용 한국어 명령 별칭 정규화 이식

한국어 명령과 하위 명령을 내부 영어 명령으로 바꿔 준다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ✨ feat: 26.3용 /작물가격 명령 이식

작물 가격 설정·조회·목록 명령을 ClientCommands API로 옮긴다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ✨ feat: 26.3용 /허드 명령 이식

초기화·위치·편집·배경·대기시간·작물고정·크기 하위 명령을 옮긴다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ✨ feat: 26.3용 작물 한국어 이름 이식

작물 아이템별 한국어 이름과 별칭을 Mojang 이름의 Items로 옮긴다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ✨ feat: 26.3용 HUD 앵커 이식

프리셋 위치와 표시 이름을 Component 기반으로 옮긴다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ✨ feat: 26.3용 HUD 위치·배경·크기 저장소 이식

위치, 배경 색·투명도·이미지 사용, 크기, 일시정지 대기시간을 JSON으로 저장한다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ✨ feat: 26.3용 수확 추적기 이식

블록 파괴·사용 이벤트와 인벤토리 증가량으로 수확량과 특수 드랍을 센다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ✨ feat: 26.3용 작물 가격 저장소 이식

작물별 가격을 BuiltInRegistries 기준으로 저장하고 불러온다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ✨ feat: 26.3용 세션 스냅샷 이식

세션 값을 한 번에 담는 불변 레코드를 옮긴다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ✨ feat: 26.3용 특수 드랍 정의 이식

작물별 특수 드랍 아이템과 표시 이름 조건을 옮긴다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ✨ feat: 26.3용 새 버전 안내 이식

접속 시 최신 릴리스 번호만 읽어 채팅에 안내한다. 파일을 내려받거나 설치하지 않는다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ✅ test: 26.3 클라이언트 게임테스트 등록

게임테스트 진입점을 fabric.mod.json에 등록한다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ✅ test: HUD와 편집 화면 렌더 게임테스트 추가

실제 클라이언트로 HUD 카드, 확대, 편집 화면이 그려지는지 확인한다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ✨ feat: Windows 자동 설치기 추가

Fabric 로더, 26.3용 Fabric API, 모드를 설치하고 런처 프로필을 만든다. 받은 jar는 GitHub가 알려 주는 SHA-256과 일치할 때만 설치하며 자동 업데이트는 하지 않는다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- ✨ feat: 설치기 실행용 배치 파일 추가

같은 폴더의 install.ps1만 실행하며 다른 스크립트를 내려받지 않는다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 👷 ci: 26.3 빌드 잡 추가하고 릴리스에 포함

JDK 25로 mc26.3을 빌드해 같은 릴리스에 crophud-<버전>+mc26.3.jar를 올린다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 📝 docs: 26.3 지원, 자동 설치기, 크기 설정 안내 추가

지원 버전 표에 26.3을 더하고 설치기 사용법과 26.3 빌드 방법을 적는다. 모드에 자동 업데이트가 없음을 명시한다.

Co-Authored-By: Claude Sonnet 4.5 <noreply@anthropic.com>

- 버전 v1.0.3 빌드 카운터 업데이트 [skip ci]

- CHANGELOG.md v1.0.3 업데이트 [skip ci]


## [v1.0.2] — 2026-07-22

### 📦 변경 사항
- 👷 ci: VirusTotal 검사 결과를 CHANGELOG.md에도 링크로 첨부

- CHANGELOG.md 생성 방식을 전체 재생성(--output)에서 증분 방식
  (--current --prepend)으로 변경 — 과거 섹션이 다음 릴리즈 때 통째로
  재생성되며 사라지지 않도록 함
- virustotal.yml이 스캔 완료 후 해당 태그의 CHANGELOG.md 섹션 아래에
  jar별 VirusTotal 분석 링크를 삽입하고 커밋/푸시하도록 추가
- 삽입 스크립트는 실제 CHANGELOG.md 스냅샷으로 로컬 검증 완료

Co-Authored-By: Claude Sonnet 5 <noreply@anthropic.com>

- 버전 v1.0.1 빌드 카운터 업데이트 [skip ci]

- 👷 ci: VirusTotal 자동 검사 기능 제거

- virustotal.yml 삭제
- CHANGELOG.md 생성 방식을 원래의 전체 재생성(--output)으로 복원
  (--current --prepend은 VirusTotal 링크 삽입을 위해서만 필요했음)

Co-Authored-By: Claude Sonnet 5 <noreply@anthropic.com>

- 버전 v1.0.2 빌드 카운터 업데이트 [skip ci]

- CHANGELOG.md v1.0.2 업데이트 [skip ci]


## [v1.0.0] — 2026-07-22

### 📦 변경 사항
- ✨ feat: 초기 릴리즈

Co-Authored-By: Claude Sonnet 4.6 <noreply@anthropic.com>

- 버전 v1.0.0 빌드 카운터 업데이트 [skip ci]

- CHANGELOG.md v1.0.0 업데이트 [skip ci]

- 📝 docs: 명령어 사용 가이드 업데이트

대기시간, 작물고정, 배경 설정 명령어 추가.
자동 일시정지 설명을 고정 5초에서 설정 가능으로 수정.
한/영 명령어 병기 및 예시 보강.

Co-Authored-By: Claude Sonnet 4.6 <noreply@anthropic.com>

- 버전 v1.0.1 빌드 카운터 업데이트 [skip ci]

- CHANGELOG.md v1.0.1 업데이트 [skip ci]

- ✨ feat: HUD 시간당 수익 제거 및 예상 수익 소숫점 미표시 처리

- 시간당 수익 행 제거 (CARD_HEIGHT 86→76)
- 예상 수익 표시를 소숫점 절사(RoundingMode.DOWN) 정수로 변경
- formatInteger() 헬퍼 메서드 추가

Co-Authored-By: Claude Sonnet 4.6 <noreply@anthropic.com>

- 버전 v1.0.2 빌드 카운터 업데이트 [skip ci]

- CHANGELOG.md v1.0.2 업데이트 [skip ci]

- ♻️ refactor: 자동 업데이트를 수동 알림 방식으로 전환

- ⚖️ license: fabric 메타데이터를 GPL-3.0-only로 변경

- ⚖️ license: GPL-3.0-only 라이선스 파일 추가

- 📝 docs: v1.0.3 변경 이력 업데이트

- 버전 v1.0.3 빌드 카운터 업데이트 [skip ci]

- CHANGELOG.md v1.0.3 업데이트 [skip ci]

- 📝 docs: README 문서로 전환하고 사용 가이드 재작성

Ultraworked with [Sisyphus](https://github.com/code-yeongyu/oh-my-openagent)

Co-authored-by: Sisyphus <clio-agent@sisyphuslabs.ai>

- 버전 v1.0.4 빌드 카운터 업데이트 [skip ci]

- CHANGELOG.md v1.0.4 업데이트 [skip ci]

- ♻️ refactor: HUD 호환 렌더링과 입력 처리를 정리

Ultraworked with [Sisyphus](https://github.com/code-yeongyu/oh-my-openagent)

Co-authored-by: Sisyphus <clio-agent@sisyphuslabs.ai>

- 🏗️ build: 지원 버전 빌드 구성을 1.21.8까지로 재정리

Ultraworked with [Sisyphus](https://github.com/code-yeongyu/oh-my-openagent)

Co-authored-by: Sisyphus <clio-agent@sisyphuslabs.ai>

- 👷 ci: 멀티버전 워크플로우를 지원 범위에 맞게 축소

Ultraworked with [Sisyphus](https://github.com/code-yeongyu/oh-my-openagent)

Co-authored-by: Sisyphus <clio-agent@sisyphuslabs.ai>

- 📝 docs: 지원 버전과 빌드 가이드를 최신화

Ultraworked with [Sisyphus](https://github.com/code-yeongyu/oh-my-openagent)

Co-authored-by: Sisyphus <clio-agent@sisyphuslabs.ai>

- 버전 v1.0.5 빌드 카운터 업데이트 [skip ci]

- CHANGELOG.md v1.0.5 업데이트 [skip ci]

- 🐛 fix: HUD 오버레이 등록 시 JDK 모듈 경계에서 발생하는 IllegalAccessException 수정

- Event.register() 호출을 impl 서브클래스가 아닌 공개 Event 베이스 클래스에서 조회하도록 변경
- setAccessible(true) 추가로 JDK 16+ 모듈 시스템 접근 제한 우회
- registerOldestHudLayer()를 별도 메서드로 분리하여 폴백 체인 명확화
- registerHudRendererCompat() 폴백 흐름에 누락된 return 추가

Co-Authored-By: Claude Sonnet 4.6 <noreply@anthropic.com>

- 버전 v1.0.6 빌드 카운터 업데이트 [skip ci]

- CHANGELOG.md v1.0.6 업데이트 [skip ci]

- 🐛 fix: HUD 예외 처리 범위 확장 및 1.21.10 KeyBinding.Category 탐색 로직 수정

- registerHudRendererCompat() catch 블록을 ReflectiveOperationException → Exception으로 확장
- findMethod()가 NoSuchMethodException을 던지도록 수정하여 catch 블록에서 올바르게 처리
- findKeyBindingCategoryClass()를 create(Identifier) 또는 constructor(Identifier) 중
  하나만 있어도 Category 클래스를 찾도록 변경 (MC 1.21.10에서 String 생성자 제거 대응)

Co-Authored-By: Claude Sonnet 4.6 <noreply@anthropic.com>

- 🏗️ build: 1.21.10·1.21.11 지원 추가 및 로더 의존성 버전 동적 주입

- supportedVersionMatrix에 1.21.10, 1.21.11 항목 추가
  - 1.21.10: yarn 1.21.10+build.2 / fabric-api 0.138.4 / loader 0.17.2
  - 1.21.11: yarn 1.21.11+build.4 / fabric-api 0.141.1 / loader 0.18.1
- loader_dependency 프로퍼티를 추가하여 버전별 최소 로더 요구사항을
  fabric.mod.json에 빌드 시 동적으로 주입
- buildAllSupportedMcVersions 태스크에 loader_dependency 파라미터 전달

Co-Authored-By: Claude Sonnet 4.6 <noreply@anthropic.com>

- 🔧 chore: fabric.mod.json Fabric Loader 의존 버전을 빌드 시 주입 방식으로 변경

hardcode된 >=0.16.10 대신 ${loader_dependency} 플레이스홀더를 사용하여
버전별 JAR마다 올바른 최소 로더 요구사항이 기록되도록 수정

Co-Authored-By: Claude Sonnet 4.6 <noreply@anthropic.com>

- 📝 docs: 지원 버전 1.21.10·1.21.11 및 Fabric Loader 요구사항 반영

- 지원 버전 목록을 표 형식으로 변경하고 버전별 최소 Loader 요구사항 명시
- 특정 버전 빌드 예시에 1.21.10, 1.21.11 추가 및 loader_dependency 파라미터 포함
- dist 출력 경로에 1.21.10, 1.21.11 디렉터리 추가

Co-Authored-By: Claude Sonnet 4.6 <noreply@anthropic.com>

- 📝 docs: CHANGELOG v1.0.8 추가

Co-Authored-By: Claude Sonnet 4.6 <noreply@anthropic.com>

- 버전 v1.0.8 빌드 카운터 업데이트 [skip ci]

- CHANGELOG.md v1.0.8 업데이트 [skip ci]

- 👷 ci: 1.21.10·1.21.11 matrix 추가 및 loader_dependency 파라미터 전달

- build matrix에 1.21.10, 1.21.11 항목 추가
- 모든 matrix 항목에 loader_dependency 필드 추가
- Build 스텝에 -Ploader_dependency 파라미터 전달 추가

Co-Authored-By: Claude Sonnet 4.6 <noreply@anthropic.com>

- 버전 v1.0.9 빌드 카운터 업데이트 [skip ci]

- CHANGELOG.md v1.0.9 업데이트 [skip ci]

- ✨ feat: HUD 배경 색상/투명도/커스텀 이미지 커스터마이징 기능 추가

- /hud edit 화면에 배경 색상(프리셋+헥스 입력)·투명도 슬라이더·커스텀 이미지
  토글·이미지 선택(드래그앤드롭 및 네이티브 파일 대화상자) 패널을 통합
- 선택한 이미지는 카드 비율에 맞춰 고품질 리샘플링(단계적 다운스케일+bicubic)
  후 config/crophud/background.png로 저장
- DrawContext#drawTexture, NativeImageBackedTexture 생성자 등 1.21.4~1.21.11
  사이에 시그니처가 바뀌는 API를 리플렉션으로 흡수
- net.minecraft.* 클래스/메서드 리플렉션은 FabricLoader의 MappingResolver로
  intermediary 이름을 런타임 이름으로 변환하도록 수정 (프로덕션 환경에서
  Class.forName 문자열이 리매핑되지 않아 항상 실패하던 문제의 근본 원인 수정)
- 6개 지원 버전(1.21.4~1.21.11) 전체 compileJava 통과 확인

👷 ci: 릴리즈 발행 시 VirusTotal 자동 검사 워크플로우 추가

- release event(published) 트리거로 첨부된 jar를 스캔하고 결과 링크를
  릴리즈 노트에 자동 첨부 (crazy-max/ghaction-virustotal)
- VT_API_KEY 시크릿 등록 필요

🔧 chore: 로컬 빌드 카운터를 0으로 리셋

Co-Authored-By: Claude Sonnet 5 <noreply@anthropic.com>

- 버전 v1.0.0 빌드 카운터 업데이트 [skip ci]

- CHANGELOG.md v1.0.0 업데이트 [skip ci]



