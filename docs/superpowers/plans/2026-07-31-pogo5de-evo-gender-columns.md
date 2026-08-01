# 포고 5de EVO 성별 열 분리 구현 계획

> **에이전트 작업자 안내:** 필수 하위 기술로 `superpowers:subagent-driven-development`(권장) 또는 `superpowers:executing-plans`를 사용해 이 계획을 작업별로 구현한다. 진행 상황은 체크박스(`- [ ]`) 문법으로 추적한다.

**목표:** 헤더나 다른 열을 변경하지 않고 5f, 5s, 5t의 각 EVO 본문 값을 수컷, 암컷, 성별불명 셀로 분리한다.

**구조:** 기존 SQL과 매핑된 EVO 문자열을 변경하지 않는다. `Pogo5deVO`에 정규화 접근자를 추가하고 누락된 성별 부분의 처리를 테스트한 뒤, 정규화된 값 세 개를 Thymeleaf에서 너비 5%의 본문 셀로 렌더링한다.

**기술 스택:** Java 21, Lombok, Spring Boot 3.3.4, Thymeleaf, JUnit 5, Maven

## 전체 제약 조건

- 기존 헤더 셀 일곱 개를 유지하고 각 EVO 헤더에만 `colspan="3"`을 추가한다.
- 각 EVO 본문 영역을 15% 열 하나에서 수컷, 암컷, 성별불명 순서의 5% 열 세 개로 분리한다.
- 이름 열이나 DUP 열은 변경하지 않는다.
- SQL이나 EVO 판정 로직은 변경하지 않는다.
- 계획 문서를 별도로 커밋하지 않는다. 소스 커밋을 요청받으면 관련 소스 변경과 함께 포함한다.

---

### 작업 1: 성별에 따른 EVO 값 정규화

**파일:**
- 수정: `src/main/java/ordinal/third/pogo/vo/Pogo5deVO.java`
- 생성: `src/test/java/ordinal/third/pogo/vo/Pogo5deVOTest.java`

**인터페이스:**
- 입력: `수컷,암컷,성별불명` 순서의 기존 `pogo5fEvo`, `pogo5sEvo`, `pogo5tEvo` 문자열.
- 출력: 각각 정확히 세 값을 포함하는 `List<String> getPogo5fEvoByGender()`, `getPogo5sEvoByGender()`, `getPogo5tEvoByGender()`.

- [ ] **1단계: 실패하는 VO 테스트 작성**

```java
class Pogo5deVOTest {
    @Test
    void splitsEvoIntoMaleFemaleAndGenderlessValues() {
        Pogo5deVO vo = new Pogo5deVO();
        vo.setPogo5fEvo(",1");
        vo.setPogo5sEvo("1");
        vo.setPogo5tEvo("1,,2");

        assertThat(vo.getPogo5fEvoByGender()).containsExactly("", "1", "");
        assertThat(vo.getPogo5sEvoByGender()).containsExactly("1", "", "");
        assertThat(vo.getPogo5tEvoByGender()).containsExactly("1", "", "2");
    }

    @Test
    void returnsThreeEmptyValuesForNullEvo() {
        Pogo5deVO vo = new Pogo5deVO();
        assertThat(vo.getPogo5fEvoByGender()).containsExactly("", "", "");
    }
}
```

- [ ] **2단계: 테스트를 실행해 실패 상태 확인**

실행: `mvn -q -Dtest=Pogo5deVOTest test`

예상 결과: 세 `get...EvoByGender()` 메서드가 없으므로 컴파일에 실패한다.

- [ ] **3단계: 최소한의 정규화 접근자 추가**

```java
public List<String> getPogo5fEvoByGender() {
    return splitEvo(pogo5fEvo);
}

private List<String> splitEvo(String evo) {
    String[] parts = evo == null ? new String[0] : evo.split(",", -1);
    return IntStream.range(0, 3)
        .mapToObj(i -> i < parts.length ? parts[i] : "")
        .toList();
}
```

같은 비공개 도우미를 사용해 5s와 5t에도 동일한 공개 접근자를 추가한다.

- [ ] **4단계: 대상 테스트를 실행해 통과 상태 확인**

실행: `mvn -q -Dtest=Pogo5deVOTest test`

예상 결과: 통과.

### 작업 2: 각 EVO 값을 본문 셀 세 개로 렌더링

**파일:**
- 수정: `src/main/resources/templates/pogo/pogo5deList.html`
- 생성: `src/test/java/ordinal/third/pogo/Pogo5deTemplateTest.java`

**인터페이스:**
- 입력: 작업 1의 `get...EvoByGender()` 목록 세 개를 Thymeleaf 속성 `pogo5fEvoByGender`, `pogo5sEvoByGender`, `pogo5tEvoByGender`로 사용한다.
- 출력: 기존 헤더 셀 일곱 개를 유지하면서 각 행에 저장소 그룹별 세 개씩 총 아홉 개의 EVO 본문 셀을 만든다.

- [ ] **1단계: 실패하는 정적 템플릿 구조 테스트 작성**

Thymeleaf로 템플릿 본문을 렌더링하고 결과를 Jsoup으로 불러와 다음을 검증한다.

```java
assertThat(document.select("thead th")).hasSize(7);
assertThat(document.select("thead th[colspan=\\\"3\\\"]")).hasSize(3);
assertThat(document.select("colgroup col")).hasSize(13);
assertThat(document.select("colgroup col[width=\\\"5%\\\"]")).hasSize(9);
assertThat(document.select("tbody tr td")).hasSize(13);
assertThat(document.select("td[th\\:text*=EvoByGender]")).hasSize(9);
```

- [ ] **2단계: 템플릿 테스트를 실행해 실패 상태 확인**

실행: `mvn -q -Dtest=Pogo5deTemplateTest test`

예상 결과: 템플릿에 아직 본문 셀이 일곱 개뿐이고 5% 열이 없으므로 실패한다.

- [ ] **3단계: 최소한의 템플릿 변경 적용**

이름 및 DUP `<col>` 요소는 변경하지 않는다. 각 EVO 15% `<col>`을 다음으로 교체한다.

```html
<col width="5%" /><col width="5%" /><col width="5%" />
```

기존 헤더 셀 일곱 개를 유지하고 5f, 5s, 5t EVO 헤더에 `colspan="3"`을 추가한다. 각 EVO 본문 셀을 인덱스 0, 1, 2를 사용하는 셀 세 개로 교체한다.

```html
<td class="bg-f" th:text="${row.pogo5fEvoByGender[0]}"></td>
<td class="bg-f" th:text="${row.pogo5fEvoByGender[1]}"></td>
<td class="bg-f" th:text="${row.pogo5fEvoByGender[2]}"></td>
```

5s와 5t에도 기존 CSS 클래스를 사용해 같은 변경을 적용한다.

- [ ] **4단계: 템플릿 테스트를 실행해 통과 상태 확인**

실행: `mvn -q -Dtest=Pogo5deTemplateTest test`

예상 결과: 통과.

- [ ] **5단계: 전체 테스트 모음 실행**

실행: `mvn test`

예상 결과: 기존 테스트와 새 테스트가 모두 통과하고 `BUILD SUCCESS`가 표시된다.

- [ ] **6단계: 최종 차이 확인**

실행: `git diff --check`와 `git diff -- AGENTS.md docs/superpowers src/main src/test`

예상 결과: 공백 오류가 없으며 변경 범위는 저장소 규칙, 승인된 문서, Pogo5de VO·템플릿 및 관련 테스트로 제한된다.
