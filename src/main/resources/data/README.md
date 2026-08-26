# 기본 데이터 리소스 구성

- `pokedex`: 도감 JSON 및 종 정보 CSV의 초기 사본이다.
- `calcydex`: 기술 조합 계산에 사용하는 CalcyDex 일반 폼 데이터의 초기 사본이다.

두 데이터는 모두 가변 데이터로 취급한다. 애플리케이션은 최초 사용 시 위 리소스를
`pogo.data.directory` 아래의 `pokedex`, `calcydex` 디렉터리에 복사하고 이후에는 외부 파일을 읽는다.
기본 경로는 `%USERPROFILE%/Documents/정진우/data`이며, JAR 내부 리소스는 외부 파일이 없을 때만 초기값으로 사용한다.

이전 버전이 루트에 저장한 `pokedex.json`, `pokemon_species.csv`는 새 `pokedex` 디렉터리로 복사한다.
