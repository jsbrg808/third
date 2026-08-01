# 포고 5f/5s/5t 특수 키워드 검색 구현 계획

> **에이전트 작업자 안내:** 필수 하위 기술로 `superpowers:subagent-driven-development`(권장) 또는 `superpowers:executing-plans`를 사용해 이 계획을 작업별로 구현한다. 진행 상황은 체크박스(`- [ ]`) 문법으로 추적한다.

**목표:** `srchNm`의 다섯 가지 정확 일치 키워드로 `ALS` 첫째 또는 둘째 문자를 검색하면서 기존 이름 및 진화계열 검색을 보존한다.

**구조:** `PogoService`가 사용자 입력을 검색 유형으로 해석하고, `Pogo5TableMapper`의 공통 위치 기반 `ALS` 조회를 호출한다. 5f, 5s, 5t는 현재의 공통 서비스·매퍼 흐름을 그대로 공유하며 화면과 컨트롤러는 변경하지 않는다.

**기술 스택:** Java 21, Spring Boot 3.3.4, MyBatis 3.0.3, MariaDB SQL, JUnit 5, Mockito, Maven

## 전체 제약 조건

- 특수 키워드는 `y`, `n`, `수컷`, `암컷`, `성별불명`과 정확히 일치할 때만 적용한다.
- 기존 일반 이름 검색과 선두 `+` 진화계열 검색 동작을 유지한다.
- 5f, 5s, 5t 모두 동일하게 적용한다.
- 커밋하지 않는다.
- 기존 `pokedex.json`과 `pokemon_species.csv` 사용자 변경을 수정하거나 포함하지 않는다.

---

### 작업 1: 서비스 검색 분기 단위 테스트

**파일:**
- 수정: `pom.xml`
- 생성: `src/test/java/ordinal/third/pogo/service/PogoServiceTest.java`

**인터페이스:**
- 입력: `PogoService.selectPogo5TableList(String tbl, Pogo5TableVO vo)`
- 출력: 특수 키워드 및 기존 검색 회귀를 고정하는 Mockito 단위 테스트

- [ ] **1단계: 테스트 의존성 추가**

`pom.xml`의 dependencies에 다음을 추가한다.

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-test</artifactId>
    <scope>test</scope>
</dependency>
```

- [ ] **2단계: 실패하는 서비스 테스트 작성**

`Pogo5TableMapper`와 `Pogo5deMapper`를 Mockito로 생성하고 `PogoService`에 전달한다.
다섯 키워드의 `(position, value)` 매핑, 정확 일치가 아닌 입력의 `listByNm`
호출, `+피카`의 `listByBasNm` 호출, 공백 입력의 `list` 호출, 세 화면의
테이블명 변환을 검증한다.

- [ ] **3단계: 테스트를 실행해 실패 확인**

실행:

```powershell
.\mvnw.cmd -Dtest=PogoServiceTest test
```

`mvnw.cmd`가 없으면 다음을 실행한다.

```powershell
mvn -Dtest=PogoServiceTest test
```

예상 결과: `listByAlsChar`가 아직 없어 테스트 컴파일이 실패한다.

### 작업 2: ALS 위치 검색 구현

**파일:**
- 수정: `src/main/java/ordinal/third/pogo/service/PogoService.java`
- 수정: `src/main/java/ordinal/third/pogo/mapper/Pogo5TableMapper.java`
- 수정: `src/main/resources/mapper/pogo/Pogo5Table.xml`
- 테스트: `src/test/java/ordinal/third/pogo/service/PogoServiceTest.java`

**인터페이스:**
- 입력: 정확 일치한 `srchNm`, 허용된 논리 테이블명 `5f|5s|5t`
- 출력: `Pogo5TableMapper.listByAlsChar(String tableName, int position, String value)`

- [ ] **1단계: 매퍼 인터페이스 추가**

```java
List<Pogo5TableVO> listByAlsChar(
        @Param("tableName") String tableName,
        @Param("position") int position,
        @Param("value") String value);
```

- [ ] **2단계: MyBatis 조회문 추가**

기존 목록 쿼리와 동일한 SELECT 및 `ORDER BY SRL_NO DESC`를 사용하고 다음 조건을
추가한다.

```sql
WHERE SUBSTRING(ALS, #{position}, 1) = #{value}
```

- [ ] **3단계: 서비스의 정확 일치 분기 구현**

`resolveList()`의 공백 검사 다음, `+` 검사 전에 다음 매핑을 처리한다.

```java
return switch (srch) {
    case "y" -> pogo5TableMapper.listByAlsChar(tblName, 1, "y");
    case "n" -> pogo5TableMapper.listByAlsChar(tblName, 1, "n");
    case "수컷" -> pogo5TableMapper.listByAlsChar(tblName, 2, "m");
    case "암컷" -> pogo5TableMapper.listByAlsChar(tblName, 2, "f");
    case "성별불명" -> pogo5TableMapper.listByAlsChar(tblName, 2, "g");
    default -> 기존 `+` 및 이름 검색 흐름;
};
```

- [ ] **4단계: 단위 테스트 통과 확인**

실행:

```powershell
mvn -Dtest=PogoServiceTest test
```

예상 결과: 모든 `PogoServiceTest` 테스트가 통과한다.

### 작업 3: 전체 회귀 검증

**파일:**
- 검증: `pom.xml`
- 검증: `src/main/java/ordinal/third/pogo/service/PogoService.java`
- 검증: `src/main/java/ordinal/third/pogo/mapper/Pogo5TableMapper.java`
- 검증: `src/main/resources/mapper/pogo/Pogo5Table.xml`
- 검증: `src/test/java/ordinal/third/pogo/service/PogoServiceTest.java`

**인터페이스:**
- 입력: 작업 1과 작업 2의 완성된 변경
- 출력: 컴파일 및 전체 테스트 검증 결과

- [ ] **1단계: 전체 테스트 실행**

실행:

```powershell
mvn test
```

예상 결과: `BUILD SUCCESS`

- [ ] **2단계: 패키지 빌드 실행**

실행:

```powershell
mvn -DskipTests package
```

예상 결과: `BUILD SUCCESS`

- [ ] **3단계: 변경 범위 확인**

실행:

```powershell
git diff --check
git status --short
```

예상 결과: 공백 오류가 없고, 이 작업의 코드·테스트·문서 변경 외에 기존 사용자
변경인 `pokedex.json`과 `pokemon_species.csv`만 별도로 표시된다. 커밋은 만들지
않는다.
