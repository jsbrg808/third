# 외부 데이터 구성

Pokédex와 CalcyDex의 실제 데이터 파일은 소스 및 JAR에 포함하지 않는다.
애플리케이션은 `pogo.data.directory` 아래의 외부 파일만 사용한다.

기본 경로는 `%USERPROFILE%/Documents/정진우/data`이며 다음과 같이 구성된다.

```text
data/
├─ pokedex/
│  ├─ pokedex.json
│  ├─ pokedex.json.http.properties
│  ├─ pokemon_species.csv
│  └─ pokemon_species.csv.http.properties
└─ calcydex/
   ├─ normal-forms-00.tsv ... normal-forms-10.tsv
   └─ source-calcy.properties
```

이전 버전이 데이터 루트에 저장한 `pokedex.json`, `pokemon_species.csv`는 각 파일이 새 경로에
없을 때 `pokedex` 디렉터리로 복사한다.

## Pokédex 갱신

- `pokedex.json`: `https://pokemon-go-api.github.io/pokemon-go-api/api/pokedex.json`
- `pokemon_species.csv`: `https://raw.githubusercontent.com/PokeAPI/pokeapi/master/data/v2/csv/pokemon_species.csv`

로컬 파일과 함께 저장한 `ETag`, `Last-Modified`로 조건부 GET을 수행한다. 원격 응답이
`304 Not Modified`이면 로컬 파일을 그대로 사용하고, 변경됐거나 로컬 파일이 없으면 다운로드한다.
원격 연결에 실패했을 때 유효한 로컬 파일이 있으면 이를 사용하고, 로컬 파일도 없으면 실패한다.

## CalcyDex 갱신

CalcyDex TSV는 Calcy IV Android 배포 패키지에 포함된
`assets/gamestats/gamestats.db`에서 생성한다. 최신 XAPK 확인 주소는 다음과 같다.

`https://d.apkpure.net/b/XAPK/tesmath.calcy?version=latest`

릴리스 식별자가 `calcydex/source-calcy.properties`와 같고 TSV 11개가 모두 존재할 때만
다운로드를 생략한다. 릴리스가 변경됐거나 TSV가 하나라도 없으면 XAPK를 다운로드하고,
내부의 `tesmath.calcy.apk`에서 `gamestats.db`를 추출해 TSV 전체를 다시 생성한다.

TSV 생성에는 `BaseMonsters.educatedFormId`가 지정한 일반 폼과 `Monsters`, `Moves`,
`MonsterMoves`, `MonsterLegacyMoves`, `MonsterEliteTmMoves` 테이블을 사용한다.
