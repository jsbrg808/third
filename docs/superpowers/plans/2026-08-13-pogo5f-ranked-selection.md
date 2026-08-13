# POGO_5F 상위 랭크 포켓몬 배정 쿼리 구현 계획

> **에이전트 작업자용:** 필수 하위 스킬로 `superpowers:subagent-driven-development`(권장) 또는 `superpowers:executing-plans`를 사용해 이 계획을 작업별로 구현한다. 진행 상태는 체크박스(`- [ ]`)로 관리한다.

**목표:** `pokedex.rank_ BETWEEN 1 AND 205`인 각 포켓몬에 대해 중복 없이 `pogo_5f` 개체를 최대 2마리 배정하고, 대상당 한 행으로 반환하는 MariaDB SQL 스크립트를 작성한다.

**아키텍처:** 대상별 성별 슬롯을 `evl DESC, no ASC, slot_no ASC` 순서로 세션 임시 테이블에 만든다. MariaDB 익명 복합문에서 슬롯을 순차 처리하며, 정확한 `no` 후보를 우선하고 없으면 같은 진화 라인의 더 낮은 `evl` 후보를 선택 결과 임시 테이블에 누적한다. 최종 조회는 조건부 집계로 선택 1과 선택 2를 한 행에 피벗한다.

**기술 스택:** MariaDB 11.4.10, SQL, 세션 임시 테이블, 익명 복합문 `BEGIN NOT ATOMIC`, 반복문, 조건부 집계

## 전역 제약

- 모든 Markdown 문서와 설계·계획 문서는 한국어로 작성한다.
- `pokedex`와 `pogo_5f` 원본 데이터는 변경하지 않는다.
- 실행 중 생성·삽입·삭제하는 객체는 세션 임시 테이블로 제한한다.
- 대상은 `pokedex.rank_ BETWEEN 1 AND 205`로 제한한다.
- 대상 배정 순서는 `pokedex.evl DESC, pokedex.no ASC`다.
- 대상별 선택 순서는 선택 1 다음 선택 2다.
- 성별 슬롯은 `'00' → g,g`, `'10' → m,m`, `'01' → f,f`, 기타 및 `NULL → m,f`다.
- 각 슬롯은 대상과 같은 `no`를 먼저 찾고, 없을 때만 같은 `base_no`이면서 `후보 evl < 대상 evl`인 후보를 찾는다.
- 정확한 `no` 후보와 진화 라인 보충 후보 모두 `IV DESC, SRL_NO ASC`로 정렬한다.
- `IV`는 문자 정렬이 아닌 숫자 정렬로 비교한다.
- 한 번 선택한 `pogo_5f.SRL_NO`는 다른 슬롯이나 대상에서 다시 선택하지 않는다.
- 최종 결과는 대상당 한 행이며 `evl DESC, no ASC`로 출력한다.
- 저장소 정책에 따라 사용자가 명시적으로 요청하기 전에는 커밋하지 않는다.

---

## 파일 구조

- 생성: `src/main/resources/sql/pogo5f_ranked_selection.sql` — 임시 테이블 준비, 순차 배정, 최종 피벗 조회, 정리까지 포함한 독립 실행 SQL 스크립트
- 참조: `docs/superpowers/specs/2026-08-13-pogo5f-ranked-selection-design.md` — 승인된 선택 규칙과 결과 계약
- 수정하지 않음: Java, MyBatis XML, 애플리케이션 설정 및 원본 데이터 파일

### 작업 1: 실행 가능한 배정 SQL 스크립트 작성

**파일:**

- 생성: `src/main/resources/sql/pogo5f_ranked_selection.sql`
- 참조: `docs/superpowers/specs/2026-08-13-pogo5f-ranked-selection-design.md`

**인터페이스:**

- 입력: 같은 MariaDB 연결에서 조회 가능한 `pokedex`와 `pogo_5f`
- 출력: 대상별 선택 결과 1행과 `selected1_*`, `selected2_*`, `selected_count`, `selection_status` 컬럼
- 부작용: 현재 세션의 `tmp_pogo5f_targets`, `tmp_pogo5f_slots`, `tmp_pogo5f_selected`만 일시적으로 생성하고 마지막에 제거

- [ ] **1단계: 스크립트 시작부에 재실행 정리문과 대상 임시 테이블 정의 작성**

다음 구조로 기존 임시 테이블을 안전하게 제거하고 대상의 처리 순서를 고정한다.

```sql
DROP TEMPORARY TABLE IF EXISTS tmp_pogo5f_selected;
DROP TEMPORARY TABLE IF EXISTS tmp_pogo5f_slots;
DROP TEMPORARY TABLE IF EXISTS tmp_pogo5f_targets;

CREATE TEMPORARY TABLE tmp_pogo5f_targets (
    target_seq INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    rank_      INT,
    no         INT NOT NULL,
    name       VARCHAR(255),
    base_no    INT NOT NULL,
    evl        INT NOT NULL,
    gndr_rt    VARCHAR(2)
);

INSERT INTO tmp_pogo5f_targets (rank_, no, name, base_no, evl, gndr_rt)
SELECT rank_, no, name, base_no, evl, gndr_rt
  FROM pokedex
 WHERE rank_ BETWEEN 1 AND 205
 ORDER BY evl DESC, no ASC;
```

`AUTO_INCREMENT`인 `target_seq`가 이후 반복문의 확정된 처리 순서가 된다.

- [ ] **2단계: 성비 규칙을 두 개의 순차 슬롯으로 확장**

`slot_seq`는 `target_seq`, `slot_no` 순서대로 부여하고, 성별은 아래 `CASE`로 고정한다.

```sql
CREATE TEMPORARY TABLE tmp_pogo5f_slots (
    slot_seq       INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    target_seq     INT NOT NULL,
    slot_no        TINYINT NOT NULL,
    required_gndr  CHAR(1) NOT NULL,
    UNIQUE KEY uq_target_slot (target_seq, slot_no)
);

INSERT INTO tmp_pogo5f_slots (target_seq, slot_no, required_gndr)
SELECT target_seq,
       slot_no,
       CASE
           WHEN gndr_rt = '00' THEN 'g'
           WHEN gndr_rt = '10' THEN 'm'
           WHEN gndr_rt = '01' THEN 'f'
           WHEN slot_no = 1 THEN 'm'
           ELSE 'f'
       END
  FROM tmp_pogo5f_targets
 CROSS JOIN (
       SELECT 1 AS slot_no
       UNION ALL
       SELECT 2 AS slot_no
  ) AS slot_numbers
 ORDER BY target_seq, slot_no;
```

- [ ] **3단계: 선택 결과 임시 테이블에 전역 중복 방지 제약 추가**

`srl_no`를 기본 키로 두고, 한 슬롯에도 최대 한 개만 들어가도록 별도 유일 키를 둔다.

```sql
CREATE TEMPORARY TABLE tmp_pogo5f_selected (
    srl_no       INT NOT NULL PRIMARY KEY,
    slot_seq     INT NOT NULL,
    target_seq   INT NOT NULL,
    slot_no      TINYINT NOT NULL,
    selected_no  INT NOT NULL,
    match_type   VARCHAR(9) NOT NULL,
    UNIQUE KEY uq_selected_slot (slot_seq),
    UNIQUE KEY uq_target_selected_slot (target_seq, slot_no)
);
```

- [ ] **4단계: 익명 복합문으로 슬롯을 순차 처리하는 최소 구현 작성**

`BEGIN NOT ATOMIC` 블록에서 `slot_seq`를 1부터 최댓값까지 증가시킨다. 각 반복에서 대상과 요구 성별을 읽고, 선택 변수를 `NULL`로 초기화한다.

```sql
DELIMITER //
BEGIN NOT ATOMIC
    DECLARE v_slot_seq INT DEFAULT 1;
    DECLARE v_max_slot_seq INT DEFAULT 0;
    DECLARE v_target_seq INT;
    DECLARE v_slot_no TINYINT;
    DECLARE v_required_gndr CHAR(1);
    DECLARE v_target_no INT;
    DECLARE v_target_base_no INT;
    DECLARE v_target_evl INT;
    DECLARE v_selected_srl_no INT;
    DECLARE v_selected_no INT;
    DECLARE v_match_type VARCHAR(9);

    SELECT COALESCE(MAX(slot_seq), 0)
      INTO v_max_slot_seq
      FROM tmp_pogo5f_slots;

    WHILE v_slot_seq <= v_max_slot_seq DO
        SELECT s.target_seq, s.slot_no, s.required_gndr,
               t.no, t.base_no, t.evl
          INTO v_target_seq, v_slot_no, v_required_gndr,
               v_target_no, v_target_base_no, v_target_evl
          FROM tmp_pogo5f_slots s
          JOIN tmp_pogo5f_targets t ON t.target_seq = s.target_seq
         WHERE s.slot_seq = v_slot_seq;

        SET v_selected_srl_no = NULL;
        SET v_selected_no = NULL;
        SET v_match_type = NULL;
```

- [ ] **5단계: 정확한 `no` 후보를 먼저 선택**

이미 선택된 `SRL_NO`를 제외하고 요구 성별이 일치하는 정확한 포켓몬을 찾는다. `IV`는 `CAST(NULLIF(TRIM(f.iv), '') AS DECIMAL(10,2))`로 숫자 변환하고 `NULL`은 가장 뒤로 보낸다.

```sql
        SELECT f.srl_no, f.no
          INTO v_selected_srl_no, v_selected_no
          FROM pogo_5f f
          LEFT JOIN tmp_pogo5f_selected used ON used.srl_no = f.srl_no
         WHERE f.no = v_target_no
           AND f.gndr = v_required_gndr
           AND used.srl_no IS NULL
         ORDER BY CAST(NULLIF(TRIM(f.iv), '') AS DECIMAL(10,2)) DESC,
                  f.srl_no ASC
         LIMIT 1;

        IF v_selected_srl_no IS NOT NULL THEN
            SET v_match_type = 'EXACT';
        END IF;
```

MariaDB의 `SELECT ... INTO`가 0행일 때 경고와 함께 변수를 기존 값으로 유지하므로, 조회 직전에 변수를 `NULL`로 초기화하는 순서를 바꾸지 않는다.

- [ ] **6단계: 부족한 슬롯을 낮은 진화 단계 후보로 보충**

정확한 후보가 없을 때만 `pokedex`를 조인해 같은 `base_no`와 더 낮은 `evl` 조건을 적용한다. 낮은 단계 후보 사이에 `evl` 정렬을 추가하지 않는다.

```sql
        IF v_selected_srl_no IS NULL THEN
            SELECT f.srl_no, f.no
              INTO v_selected_srl_no, v_selected_no
              FROM pogo_5f f
              JOIN pokedex candidate_pk ON candidate_pk.no = f.no
              LEFT JOIN tmp_pogo5f_selected used ON used.srl_no = f.srl_no
             WHERE candidate_pk.base_no = v_target_base_no
               AND candidate_pk.evl < v_target_evl
               AND f.gndr = v_required_gndr
               AND used.srl_no IS NULL
             ORDER BY CAST(NULLIF(TRIM(f.iv), '') AS DECIMAL(10,2)) DESC,
                      f.srl_no ASC
             LIMIT 1;

            IF v_selected_srl_no IS NOT NULL THEN
                SET v_match_type = 'EVOLUTION';
            END IF;
        END IF;
```

- [ ] **7단계: 선택 결과를 누적하고 다음 슬롯으로 이동**

후보를 찾은 경우에만 결과를 삽입하고 반복문을 종료한 뒤 구분자를 원복한다.

```sql
        IF v_selected_srl_no IS NOT NULL THEN
            INSERT INTO tmp_pogo5f_selected (
                srl_no, slot_seq, target_seq, slot_no, selected_no, match_type
            ) VALUES (
                v_selected_srl_no, v_slot_seq, v_target_seq,
                v_slot_no, v_selected_no, v_match_type
            );
        END IF;

        SET v_slot_seq = v_slot_seq + 1;
    END WHILE;
END//
DELIMITER ;
```

- [ ] **8단계: 선택 결과를 대상당 한 행으로 피벗**

선택 결과를 `pogo_5f`와 `pokedex`에 다시 조인하고 `MAX(CASE WHEN slot_no = N ...)`로 선택 1과 선택 2 컬럼을 생성한다.

```sql
SELECT t.rank_, t.no, t.name, t.base_no, t.evl, t.gndr_rt,
       MAX(CASE WHEN s.slot_no = 1 THEN x.srl_no END) AS selected1_srl_no,
       MAX(CASE WHEN s.slot_no = 1 THEN x.selected_no END) AS selected1_no,
       MAX(CASE WHEN s.slot_no = 1 THEN selected_pk.name END) AS selected1_name,
       MAX(CASE WHEN s.slot_no = 1 THEN f.gndr END) AS selected1_gndr,
       MAX(CASE WHEN s.slot_no = 1 THEN f.iv END) AS selected1_iv,
       MAX(CASE WHEN s.slot_no = 1 THEN f.lvl END) AS selected1_lvl,
       MAX(CASE WHEN s.slot_no = 1 THEN x.match_type END) AS selected1_match_type,
       MAX(CASE WHEN s.slot_no = 2 THEN x.srl_no END) AS selected2_srl_no,
       MAX(CASE WHEN s.slot_no = 2 THEN x.selected_no END) AS selected2_no,
       MAX(CASE WHEN s.slot_no = 2 THEN selected_pk.name END) AS selected2_name,
       MAX(CASE WHEN s.slot_no = 2 THEN f.gndr END) AS selected2_gndr,
       MAX(CASE WHEN s.slot_no = 2 THEN f.iv END) AS selected2_iv,
       MAX(CASE WHEN s.slot_no = 2 THEN f.lvl END) AS selected2_lvl,
       MAX(CASE WHEN s.slot_no = 2 THEN x.match_type END) AS selected2_match_type,
       COUNT(x.srl_no) AS selected_count,
       CASE WHEN COUNT(x.srl_no) = 2 THEN 'COMPLETE' ELSE 'SHORTAGE' END AS selection_status
  FROM tmp_pogo5f_targets t
  JOIN tmp_pogo5f_slots s ON s.target_seq = t.target_seq
  LEFT JOIN tmp_pogo5f_selected x ON x.slot_seq = s.slot_seq
  LEFT JOIN pogo_5f f ON f.srl_no = x.srl_no
  LEFT JOIN pokedex selected_pk ON selected_pk.no = x.selected_no
 GROUP BY t.target_seq, t.rank_, t.no, t.name, t.base_no, t.evl, t.gndr_rt
 ORDER BY t.evl DESC, t.no ASC;
```

- [ ] **9단계: 결과 조회 뒤 임시 테이블 정리문 작성**

```sql
DROP TEMPORARY TABLE IF EXISTS tmp_pogo5f_selected;
DROP TEMPORARY TABLE IF EXISTS tmp_pogo5f_slots;
DROP TEMPORARY TABLE IF EXISTS tmp_pogo5f_targets;
```

정리문은 결과 검증 쿼리를 실행할 때 잠시 주석 처리할 수 있다는 설명을 SQL 주석으로 함께 남긴다.

- [ ] **10단계: 정적 검토로 SQL 계약 확인**

다음 검색으로 원본 테이블 대상 DML이 없는지 확인한다.

```powershell
rg -n -i "(insert\s+into|update|delete\s+from)\s+(pokedex|pogo_5f)" src/main/resources/sql/pogo5f_ranked_selection.sql
```

예상 결과: 출력 없음. 임시 테이블에 대한 `INSERT`와 `DROP`만 존재해야 한다.

- [ ] **11단계: MariaDB 11.4.10에서 동일 연결로 전체 스크립트 실행**

DB 클라이언트에서 `src/main/resources/sql/pogo5f_ranked_selection.sql` 전체를 한 번에 실행한다.

예상 결과:

- 문법 오류 없이 완료
- 대상 포켓몬당 한 행 반환
- 정렬이 `evl DESC, no ASC`
- 후보 부족 시 선택 컬럼이 `NULL`이고 `selection_status = 'SHORTAGE'`

- [ ] **12단계: 정리문 실행 전에 불변 조건 검증**

검증 중에는 마지막 임시 테이블 정리문을 주석 처리하고 아래 쿼리를 실행한다.

```sql
-- 대상 행 수와 최종 결과 행 수의 기반이 되는 target 수
SELECT COUNT(*) AS target_count
  FROM tmp_pogo5f_targets;

-- 한 개체가 두 번 이상 선택되지 않았는지 확인: 0행이어야 함
SELECT srl_no, COUNT(*) AS duplicate_count
  FROM tmp_pogo5f_selected
 GROUP BY srl_no
HAVING COUNT(*) > 1;

-- EXACT 규칙 위반 확인: 0행이어야 함
SELECT x.*
  FROM tmp_pogo5f_selected x
  JOIN tmp_pogo5f_targets t ON t.target_seq = x.target_seq
 WHERE x.match_type = 'EXACT'
   AND x.selected_no <> t.no;

-- EVOLUTION 규칙 위반 확인: 0행이어야 함
SELECT x.*, t.base_no AS target_base_no, t.evl AS target_evl,
       p.base_no AS selected_base_no, p.evl AS selected_evl
  FROM tmp_pogo5f_selected x
  JOIN tmp_pogo5f_targets t ON t.target_seq = x.target_seq
  JOIN pokedex p ON p.no = x.selected_no
 WHERE x.match_type = 'EVOLUTION'
   AND (p.base_no <> t.base_no OR p.evl >= t.evl);

-- 성별 슬롯 위반 확인: 0행이어야 함
SELECT x.srl_no, s.required_gndr, f.gndr
  FROM tmp_pogo5f_selected x
  JOIN tmp_pogo5f_slots s ON s.slot_seq = x.slot_seq
  JOIN pogo_5f f ON f.srl_no = x.srl_no
 WHERE f.gndr <> s.required_gndr;
```

- [ ] **13단계: 샤미드와 에브이 배정 순서 표본 검증**

```sql
SELECT target_seq, rank_, no, name, base_no, evl
  FROM tmp_pogo5f_targets
 WHERE name IN ('샤미드', '에브이')
 ORDER BY target_seq;
```

예상 결과: 두 대상의 `evl`이 같다면 샤미드의 `target_seq`가 에브이보다 작다. `evl`이 다르면 더 높은 `evl` 대상이 먼저다.

- [ ] **14단계: 검증 후 임시 테이블 제거 및 변경 상태 확인**

마지막 세 개의 `DROP TEMPORARY TABLE`을 실행하고 저장소 상태를 확인한다.

```powershell
git status --short
```

예상 결과: 새 SQL 파일과 설계·계획 문서만 이 작업의 변경으로 나타나며, 기존 사용자 변경인 `src/main/resources/pokedex.json`은 그대로 보존된다. 자동 커밋은 수행하지 않는다.
