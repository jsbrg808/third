# third

개인용 유틸리티 모음 Spring Boot 애플리케이션. 동전 도감 조회와 Pokémon GO 관련 도구(목록 관리, 엑셀 리포트, 도감/칼시덱스 데이터 갱신)를 제공한다.

## 기술 스택

- Java 21, Spring Boot 3.3.4
- MyBatis (`mybatis-spring-boot-starter`) + MariaDB
- Thymeleaf (서버 사이드 렌더링, 별도 프론트엔드 빌드 없음)
- Apache POI (엑셀 리포트 생성)
- Lombok

## 실행 방법

MariaDB에 `third` 스키마와 필요한 테이블이 미리 준비되어 있어야 한다 (`src/main/resources/application.yml`의 접속 정보: `jdbc:mariadb://localhost:3306/third`, `scott`/`tiger`). 임베디드 DB나 마이그레이션 도구는 포함되어 있지 않다.

```bash
mvn spring-boot:run
```

또는 Windows에서 `third.bat`을 실행한다 (UTF-8 코드 페이지를 먼저 설정한다).

패키징:

```bash
mvn package
```

`target/third.jar`가 생성된다 (Lombok은 `spring-boot-maven-plugin` 설정에 의해 fat jar에서 제외된다).

## 주요 기능

- **동전 도감 (`coin`)** — 대륙 → 국가 → 동전 구조의 읽기 전용 목록 조회.
- **포켓몬 GO 도구 (`pogo`)**
  - 수기 관리 테이블(`POGO_5F`/`POGO_5S`/`POGO_5T`)과 진화 목록 CRUD/조회 화면.
  - `.xlsx` 엑셀 리포트 생성 및 다운로드 전 HTML 미리보기.
  - 외부 소스(PokéAPI 계열 데이터, Calcy IV 앱 데이터)를 내려받아 도감(Pokédex)·칼시덱스(CalcyDex) 테이블을 단계별로 갱신하는 파이프라인.

외부 데이터 파일은 `pogo.data.directory` 설정(`THIRD_DATA_DIR` 환경변수로 변경 가능, 기본값은 저장소 외부의 `~/Documents/정진우/data`)에서 읽고 쓴다.

## 개발 참고

저장소 구조, 아키텍처, 코딩/문서화 정책에 대한 자세한 내용은 [`CLAUDE.md`](CLAUDE.md)를 참고한다.
