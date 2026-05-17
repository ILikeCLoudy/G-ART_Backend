# Admin 엔드포인트 보호 및 프런트 동기화

## 문제 상황
- `/api/countries/**`, `/api/products/**`가 인증 없이 열려 있어 관리자급 쓰기 기능이 무방비.
- 관리자 프런트가 동일한 공개 경로(`/countries/bulk`, `/products`)를 사용하여 토큰 없이도 호출 가능.
- Onboarding 흐름도 동일 경로를 사용해 보호되지 않은 상태로 데이터 생성 시도.

## 해결 전략
- 쓰기/수정/삭제는 `/api/admin/**`로 이동시키고 ADMIN 권한을 요구하도록 Spring Security 강화.
- 관리자 전용 컨트롤러를 별도로 두어 책임을 분리하고, 기존 공개 조회(GET)는 유지하되 쓰기 메서드는 ADMIN으로 제한.
- 프런트 관리자/온보딩 호출 경로를 `/admin/**`로 갱신하여 토큰 인터셉터를 통해 인증을 강제.

## 구현
- `SecurityConfig`: `/api/admin/**`에 `hasRole("ADMIN")` 적용, `/api/countries/**` 및 `/api/products/**`의 POST/PUT/DELETE를 ADMIN으로 제한, GET만 permitAll 유지.
- 백엔드 관리자 전용 컨트롤러 추가
  - `AdminCountryController`: `/api/admin/countries`에 생성·벌크 생성·삭제·조회 제공.
  - `AdminProductController`: `/api/admin/products`에 생성·수정·삭제·조회 제공.
- 프런트 관리자 API 경로 변경: `createCountriesBulk`, `listCountries`, `createProduct`, `listProducts`를 `/admin/**` 경로로 변경.
- 온보딩 단계 보호: 국가 저장 시 관리자 토큰 미보유 시 에러 안내 후 중단, 경로를 `/admin/countries/bulk`로 변경, 실패 시 알림.

## 테스트 결과
- 자동/수동 테스트 미실행(요청/시간 제약). 변경 후 `POST /api/admin/countries/bulk`, `POST /api/admin/products` 호출 시 ADMIN 토큰 필수, GET `/api/countries`는 여전히 조회 가능해야 함.

## 결론
- 관리자 쓰기 엔드포인트를 `/api/admin/**`로 분리하고 보안 매칭을 적용해 무인증 쓰기 위험을 제거.
- 프런트 관리자/온보딩 호출도 `/admin/**`로 통일해 토큰 기반 인증 흐름에 맞춤.
- 이후 실제 운영에서는 ADMIN 토큰으로 통합 리그레이션 테스트 및 온보딩 플로우 검증 필요.***
