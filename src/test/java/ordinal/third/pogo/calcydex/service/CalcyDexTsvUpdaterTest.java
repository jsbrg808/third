package ordinal.third.pogo.calcydex.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ordinal.third.pogo.data.PogoDataFileStore;
import ordinal.third.pogo.data.PogoDataProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CalcyDexTsvUpdaterTest {

    @TempDir
    Path tempDir;

    private PogoDataFileStore dataFileStore;
    private CalcyDexTsvUpdater updater;
    private CalcyDexPokemonClient pokemonClient;

    @BeforeEach
    void setUp() {
        PogoDataProperties properties = new PogoDataProperties();
        properties.setDirectory(tempDir);
        dataFileStore = new PogoDataFileStore(properties);
        updater = new CalcyDexTsvUpdater(dataFileStore);
        pokemonClient = new CalcyDexPokemonClient(new ObjectMapper(), dataFileStore);
    }

    @Test
    void CalcyDb의노말폼과기술분류를기존Tsv형식으로생성한다() throws Exception {
        Path database = tempDir.resolve("gamestats.db");
        createDatabase(database);

        int count = updater.update(database, "9.99", "ABCDEF");
        pokemonClient.refresh();
        JsonNode pokemon = pokemonClient.fetchNormalForm(1);

        assertEquals(1, count);
        assertEquals(118, pokemon.path("stats").path("attack").asInt());
        assertEquals("몸통박치기", moveName(pokemon, "quickMoves", "CALCY_MOVE_1"));
        assertEquals("잠재파워", moveName(pokemon, "quickMoves", "CALCY_MOVE_8"));
        assertEquals("전자포", moveName(pokemon, "cinematicMoves", "CALCY_MOVE_2"));
        assertEquals("레거시기술", moveName(
                pokemon, "legacyCinematicMoves", "CALCY_MOVE_3"));
        assertEquals("엘리트노말", moveName(pokemon, "eliteQuickMoves", "CALCY_MOVE_4"));
        assertEquals("엘리트스페셜", moveName(
                pokemon, "eliteCinematicMoves", "CALCY_MOVE_5"));
        assertTrue(pokemon.path("cinematicMoves").has("STRUGGLE"));
        assertFalse(pokemon.path("cinematicMoves").has("CALCY_MOVE_6"));

        String part = Files.readString(tempDir.resolve("calcydex/normal-forms-00.tsv"));
        assertTrue(part.startsWith("# Calcy IV 9.99 normal-form calculation data"));
        assertTrue(part.contains("# source-xapk-sha256 ABCDEF"));
        assertTrue(part.contains("P\t1\t118\t111\t128\tPOKEMON_TYPE_GRASS\t"));
        assertEquals("9.99", updater.localDataVersion().orElseThrow());
    }

    private void createDatabase(Path database) throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + database);
             Statement statement = connection.createStatement()) {
            statement.execute("create table BaseMonsters(number integer primary key, educatedFormId integer)");
            statement.execute("""
                    create table Monsters(
                        id integer primary key, baseAtt integer, baseDef integer, baseSta integer,
                        type1 integer, type2 integer)
                    """);
            statement.execute("""
                    create table Moves(
                        id integer primary key, form integer, nameEN text, nameKO text,
                        type integer, power integer, duration real, energy integer,
                        damageWindowStartMs integer)
                    """);
            for (String table : new String[]{
                    "MonsterMoves", "MonsterLegacyMoves", "MonsterEliteTmMoves"}) {
                statement.execute("create table " + table
                        + "(monsterId integer, moveId integer, primary key(monsterId,moveId))");
            }
            statement.execute("insert into BaseMonsters values(1,10)");
            statement.execute("insert into Monsters values(10,118,111,128,11,-1)");
            statement.execute("insert into Moves values(1,0,'Tackle','몸통박치기',0,5,0.5,5,300)");
            statement.execute("insert into Moves values(2,1,'Zap Cannon','전자포',12,140,3.5,-100,2800)");
            statement.execute("insert into Moves values(3,1,'Legacy Move','레거시기술',13,70,2.5,-50,1200)");
            statement.execute("insert into Moves values(4,0,'Elite Fast','엘리트노말',1,10,1.0,10,500)");
            statement.execute("insert into Moves values(5,1,'Elite Charged','엘리트스페셜',2,90,2.0,-50,1000)");
            statement.execute("insert into Moves values(6,1,'Struggle','발버둥',0,35,2.0,-33,1000)");
            statement.execute("insert into Moves values(7,0,'Hidden Power','잠재파워',0,15,1.5,15,1000)");
            statement.execute("insert into Moves values(8,0,'Hidden Power Fire','불꽃잠재파워',9,15,1.5,15,1000)");
            statement.execute("insert into MonsterMoves values(10,1),(10,2),(10,6),(10,8)");
            statement.execute("insert into MonsterLegacyMoves values(10,3)");
            statement.execute("insert into MonsterEliteTmMoves values(10,4),(10,5)");
        }
    }

    private String moveName(JsonNode pokemon, String field, String moveId) {
        return pokemon.path(field).path(moveId).path("names").path("Korean").asText();
    }
}
