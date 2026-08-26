-- MariaDB 11.4.10 기준
-- 같은 DB 연결에서 이 파일 전체를 한 번에 실행한다.
-- pokedex와 pogo_5f는 조회만 하며, 배정 상태는 세션 임시 테이블에만 저장한다.

DROP TEMPORARY TABLE IF EXISTS tmp_pogo5f_selected;
DROP TEMPORARY TABLE IF EXISTS tmp_pogo5f_slots;
DROP TEMPORARY TABLE IF EXISTS tmp_pogo5f_targets;

-- 대상 처리 순서를 evl DESC, no ASC로 고정한다.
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

-- gndr_rt에 따라 대상별 선택 슬롯 두 개를 만든다.
CREATE TEMPORARY TABLE tmp_pogo5f_slots (
    slot_seq      INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    target_seq    INT NOT NULL,
    slot_no       TINYINT NOT NULL,
    required_gndr CHAR(1) NOT NULL,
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

-- srl_no 기본 키로 같은 개체의 재사용을 차단한다.
CREATE TEMPORARY TABLE tmp_pogo5f_selected (
    srl_no      INT NOT NULL PRIMARY KEY,
    slot_seq    INT NOT NULL,
    target_seq  INT NOT NULL,
    slot_no     TINYINT NOT NULL,
    selected_no INT NOT NULL,
    match_type  VARCHAR(9) NOT NULL,
    UNIQUE KEY uq_selected_slot (slot_seq),
    UNIQUE KEY uq_target_selected_slot (target_seq, slot_no)
);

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
        SELECT s.target_seq,
               s.slot_no,
               s.required_gndr,
               t.no,
               t.base_no,
               t.evl
          INTO v_target_seq,
               v_slot_no,
               v_required_gndr,
               v_target_no,
               v_target_base_no,
               v_target_evl
          FROM tmp_pogo5f_slots s
          JOIN tmp_pogo5f_targets t
            ON t.target_seq = s.target_seq
         WHERE s.slot_seq = v_slot_seq;

        -- SELECT ... INTO가 0행일 때 이전 값이 남지 않도록 매 슬롯마다 초기화한다.
        SET v_selected_srl_no = NULL;
        SET v_selected_no = NULL;
        SET v_match_type = NULL;

        -- 1순위: 대상과 no가 같은 미사용 개체
        SELECT f.srl_no,
               f.no
          INTO v_selected_srl_no,
               v_selected_no
          FROM pogo_5f f
          LEFT JOIN tmp_pogo5f_selected used
            ON used.srl_no = f.srl_no
         WHERE f.no = v_target_no
           AND f.gndr = v_required_gndr
           AND used.srl_no IS NULL
         ORDER BY CAST(NULLIF(TRIM(f.iv), '') AS DECIMAL(10, 2)) DESC,
                  f.srl_no ASC
         LIMIT 1;

        IF v_selected_srl_no IS NOT NULL THEN
            SET v_match_type = 'EXACT';
        END IF;

        -- 2순위: 같은 진화 라인의 더 낮은 evl에 속하는 미사용 개체
        IF v_selected_srl_no IS NULL THEN
            SELECT f.srl_no,
                   f.no
              INTO v_selected_srl_no,
                   v_selected_no
              FROM pogo_5f f
              JOIN pokedex candidate_pk
                ON candidate_pk.no = f.no
              LEFT JOIN tmp_pogo5f_selected used
                ON used.srl_no = f.srl_no
             WHERE candidate_pk.base_no = v_target_base_no
               AND candidate_pk.evl < v_target_evl
               AND f.gndr = v_required_gndr
               AND used.srl_no IS NULL
             ORDER BY CAST(NULLIF(TRIM(f.iv), '') AS DECIMAL(10, 2)) DESC,
                      f.srl_no ASC
             LIMIT 1;

            IF v_selected_srl_no IS NOT NULL THEN
                SET v_match_type = 'EVOLUTION';
            END IF;
        END IF;

        IF v_selected_srl_no IS NOT NULL THEN
            INSERT INTO tmp_pogo5f_selected (
                srl_no,
                slot_seq,
                target_seq,
                slot_no,
                selected_no,
                match_type
            ) VALUES (
                v_selected_srl_no,
                v_slot_seq,
                v_target_seq,
                v_slot_no,
                v_selected_no,
                v_match_type
            );
        END IF;

        SET v_slot_seq = v_slot_seq + 1;
    END WHILE;
END//

DELIMITER ;

-- 대상 포켓몬당 한 행으로 선택 1과 선택 2를 출력한다.
SELECT t.rank_,
       t.no,
       t.name,
       t.base_no,
       t.evl,
       t.gndr_rt,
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
       CASE
           WHEN COUNT(x.srl_no) = 2 THEN 'COMPLETE'
           ELSE 'SHORTAGE'
       END AS selection_status
  FROM tmp_pogo5f_targets t
  JOIN tmp_pogo5f_slots s
    ON s.target_seq = t.target_seq
  LEFT JOIN tmp_pogo5f_selected x
    ON x.slot_seq = s.slot_seq
  LEFT JOIN pogo_5f f
    ON f.srl_no = x.srl_no
  LEFT JOIN pokedex selected_pk
    ON selected_pk.no = x.selected_no
 GROUP BY t.target_seq,
          t.rank_,
          t.no,
          t.name,
          t.base_no,
          t.evl,
          t.gndr_rt
 ORDER BY t.evl DESC,
          t.no ASC;

-- 검증 쿼리를 추가 실행하려면 아래 정리문을 잠시 주석 처리한다.
DROP TEMPORARY TABLE IF EXISTS tmp_pogo5f_selected;
DROP TEMPORARY TABLE IF EXISTS tmp_pogo5f_slots;
DROP TEMPORARY TABLE IF EXISTS tmp_pogo5f_targets;
