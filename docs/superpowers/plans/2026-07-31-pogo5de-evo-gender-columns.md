# Pogo 5de EVO Gender Columns Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Split every 5f, 5s, and 5t EVO body value into separate male, female, and genderless cells without changing the header or other columns.

**Architecture:** Keep the existing SQL and mapped EVO strings unchanged. Add a normalization accessor to `Pogo5deVO`, test its handling of missing gender segments, and render the three normalized values as 5%-wide body cells in Thymeleaf.

**Tech Stack:** Java 21, Lombok, Spring Boot 3.3.4, Thymeleaf, JUnit 5, Maven

## Global Constraints

- Keep the seven existing header cells and add `colspan="3"` only to each EVO header.
- Split each EVO body area from one 15% column into three 5% columns ordered male, female, genderless.
- Do not change the name or DUP columns.
- Do not change the SQL or EVO detection logic.
- Do not commit planning documents separately; include them with related source changes if a source commit is requested.

---

### Task 1: Normalize EVO Values by Gender

**Files:**
- Modify: `src/main/java/ordinal/third/pogo/vo/Pogo5deVO.java`
- Create: `src/test/java/ordinal/third/pogo/vo/Pogo5deVOTest.java`

**Interfaces:**
- Consumes: Existing `pogo5fEvo`, `pogo5sEvo`, and `pogo5tEvo` strings in `male,female,genderless` order.
- Produces: `List<String> getPogo5fEvoByGender()`, `getPogo5sEvoByGender()`, and `getPogo5tEvoByGender()`, each containing exactly three values.

- [ ] **Step 1: Write the failing VO tests**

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

- [ ] **Step 2: Run the tests and verify RED**

Run: `mvn -q -Dtest=Pogo5deVOTest test`

Expected: compilation failure because the three `get...EvoByGender()` methods do not exist.

- [ ] **Step 3: Add the minimal normalization accessors**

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

Add equivalent public accessors for 5s and 5t using the same private helper.

- [ ] **Step 4: Run the target tests and verify GREEN**

Run: `mvn -q -Dtest=Pogo5deVOTest test`

Expected: PASS.

### Task 2: Render Three Body Cells for Every EVO Value

**Files:**
- Modify: `src/main/resources/templates/pogo/pogo5deList.html`
- Create: `src/test/java/ordinal/third/pogo/Pogo5deTemplateTest.java`

**Interfaces:**
- Consumes: The three `get...EvoByGender()` lists from Task 1 through Thymeleaf properties `pogo5fEvoByGender`, `pogo5sEvoByGender`, and `pogo5tEvoByGender`.
- Produces: Nine EVO body cells per row, three per storage group, while retaining the existing seven header cells.

- [ ] **Step 1: Write a failing static template structure test**

Render the template body with Thymeleaf, load the result with Jsoup, and assert:

```java
assertThat(document.select("thead th")).hasSize(7);
assertThat(document.select("thead th[colspan=\\\"3\\\"]")).hasSize(3);
assertThat(document.select("colgroup col")).hasSize(13);
assertThat(document.select("colgroup col[width=\\\"5%\\\"]")).hasSize(9);
assertThat(document.select("tbody tr td")).hasSize(13);
assertThat(document.select("td[th\\:text*=EvoByGender]")).hasSize(9);
```

- [ ] **Step 2: Run the template test and verify RED**

Run: `mvn -q -Dtest=Pogo5deTemplateTest test`

Expected: FAIL because the template still has seven body cells and no 5% columns.

- [ ] **Step 3: Make the minimal template change**

Keep the name and DUP `<col>` elements unchanged. Replace each EVO 15% `<col>` with:

```html
<col width="5%" /><col width="5%" /><col width="5%" />
```

Keep the seven existing header cells and add `colspan="3"` to the 5f, 5s, and 5t EVO headers. Replace each EVO body cell with three cells using indexes 0, 1, and 2:

```html
<td class="bg-f" th:text="${row.pogo5fEvoByGender[0]}"></td>
<td class="bg-f" th:text="${row.pogo5fEvoByGender[1]}"></td>
<td class="bg-f" th:text="${row.pogo5fEvoByGender[2]}"></td>
```

Apply the equivalent change to 5s and 5t with their existing CSS classes.

- [ ] **Step 4: Run the template test and verify GREEN**

Run: `mvn -q -Dtest=Pogo5deTemplateTest test`

Expected: PASS.

- [ ] **Step 5: Run the complete test suite**

Run: `mvn test`

Expected: BUILD SUCCESS with all existing and new tests passing.

- [ ] **Step 6: Inspect the final diff**

Run: `git diff --check` and `git diff -- AGENTS.md docs/superpowers src/main src/test`

Expected: no whitespace errors; changes are limited to the repository rule, approved documents, Pogo5de VO/template, and focused tests.
