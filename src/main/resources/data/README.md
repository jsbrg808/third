# 기본 데이터 리소스 구성

- `pokedex`: 도감 JSON 및 종 정보 CSV의 초기 사본이다.
- `calcydex`: 기술 조합 계산에 사용하는 CalcyDex 일반 폼 데이터의 초기 사본이다.

두 데이터는 모두 가변 데이터로 취급한다. 애플리케이션은 최초 사용 시 위 리소스를
`pogo.data.directory` 아래의 `pokedex`, `calcydex` 디렉터리에 복사하고 이후에는 외부 파일을 읽는다.
기본 경로는 `%USERPROFILE%/Documents/정진우/data`이며, JAR 내부 리소스는 외부 파일이 없을 때만 초기값으로 사용한다.

이전 버전이 루트에 저장한 `pokedex.json`, `pokemon_species.csv`는 새 `pokedex` 디렉터리로 복사한다.

## CalcyDex 데이터 출처와 갱신

CalcyDex TSV의 원본은 [Pokemon GO API](https://pokemon-go-api.github.io/pokemon-go-api/)의
`api/pokedex.json`이다. 이 API는 Pokémon GO GameMaster를 바탕으로 스탯, 타입, PvE 기술과
한국어 기술명을 제공한다.

기술 조합 갱신 단계에서는 먼저 `api/hashes.json`의 `pokedex.json` SHA-512 값을
`calcydex/source-pokedex.sha512`와 비교한다. 값이 같으면 다운로드를 생략하고, 다를 때만
최신 JSON을 내려받아 TSV에 병합한다. 기존 계산 결과의 호환성을 위해 이미 존재하는 기술의
일반·레거시·엘리트 구분, 기술 식별자와 `damageWindowStartMs`는 유지한다.
