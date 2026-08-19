-- 프로젝트의 전체 쿼리를 기준으로 필요한 PK와 보조 인덱스를 생성한다.
-- 현재 스키마에 키가 없는 상태에서 한 번만 실행하는 스크립트다.

ALTER TABLE calcydex
    ADD PRIMARY KEY (no, move_set_no);

ALTER TABLE code
    ADD PRIMARY KEY (CODE_DIV, CODE_NO);

ALTER TABLE coin
    ADD PRIMARY KEY (CONT_NO, CTRY_NO, COIN_NO),
    ADD KEY ix_coin_ctry_no (CTRY_NO);

ALTER TABLE pogo_1y
    ADD PRIMARY KEY (NO, DV);

ALTER TABLE pogo_5f
    ADD PRIMARY KEY (SRL_NO),
    ADD KEY ix_pogo_5f_no_gndr (NO, GNDR);

ALTER TABLE pogo_5s
    ADD PRIMARY KEY (SRL_NO),
    ADD KEY ix_pogo_5s_no_gndr (NO, GNDR);

ALTER TABLE pogo_5t
    ADD PRIMARY KEY (SRL_NO),
    ADD KEY ix_pogo_5t_no_gndr (NO, GNDR);

ALTER TABLE pokedex
    ADD PRIMARY KEY (no),
    ADD KEY ix_pokedex_name (name),
    ADD KEY ix_pokedex_base_evl_no (base_no, evl, no),
    ADD KEY ix_pokedex_rank_no (rank_, no);

ALTER TABLE pokedex_json
    ADD PRIMARY KEY (id, form_id),
    ADD KEY ix_pokedex_json_dex_form (dex_nr, dex_form_nr);

ALTER TABLE pokemon_species_csv
    ADD PRIMARY KEY (id);
