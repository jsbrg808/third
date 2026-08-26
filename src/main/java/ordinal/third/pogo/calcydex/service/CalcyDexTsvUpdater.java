package ordinal.third.pogo.calcydex.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import ordinal.third.pogo.data.PogoDataFileStore;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

@Component
@RequiredArgsConstructor
public class CalcyDexTsvUpdater {

    static final int PART_COUNT = 11;
    private static final String DATA_FILE_PATTERN = "calcydex/normal-forms-%02d.tsv";
    private static final List<MoveBucket> MOVE_BUCKETS = List.of(
            new MoveBucket("quickMoves", "Q"),
            new MoveBucket("cinematicMoves", "C"),
            new MoveBucket("legacyQuickMoves", "LQ"),
            new MoveBucket("legacyCinematicMoves", "LC"),
            new MoveBucket("eliteQuickMoves", "EQ"),
            new MoveBucket("eliteCinematicMoves", "EC"));
    private static final List<MoveBucket> SOURCE_MOVE_BUCKETS = List.of(
            new MoveBucket("quickMoves", "Q"),
            new MoveBucket("cinematicMoves", "C"),
            new MoveBucket("eliteQuickMoves", "EQ"),
            new MoveBucket("eliteCinematicMoves", "EC"));

    private final CalcyDexPokemonClient pokemonClient;
    private final PogoDataFileStore dataFileStore;

    public int update(JsonNode source, String sourceHash) throws IOException {
        if (!source.isArray()) {
            throw new IOException("CalcyDex 원본 Pokédex 데이터가 배열이 아닙니다.");
        }

        Map<Integer, JsonNode> merged = new TreeMap<>(pokemonClient.fetchAllNormalForms());
        int sourceCount = 0;
        for (JsonNode sourcePokemon : source) {
            int no = sourcePokemon.path("dexNr").asInt();
            if (no <= 0) {
                throw new IOException("CalcyDex 원본 데이터에 올바르지 않은 도감 번호가 있습니다.");
            }
            JsonNode previous = merged.get(no);
            merged.put(no, previous == null
                    ? newPokemon(sourcePokemon)
                    : mergePokemon(previous, sourcePokemon));
            sourceCount++;
        }
        if (sourceCount == 0) {
            throw new IOException("CalcyDex 원본 Pokédex 데이터가 비어 있습니다.");
        }

        writeParts(merged, sourceHash);
        return merged.size();
    }

    private JsonNode mergePokemon(JsonNode previous, JsonNode source) {
        ObjectNode merged = previous.deepCopy();
        copyObject(source, merged, "stats");
        copyObject(source, merged, "primaryType");
        if (source.path("secondaryType").isObject()) {
            copyObject(source, merged, "secondaryType");
        } else {
            merged.remove("secondaryType");
        }

        Map<String, JsonNode> sourceMoves = sourceMoves(source);
        Set<String> existingMoves = new HashSet<>();
        for (MoveBucket bucket : MOVE_BUCKETS) {
            JsonNode moves = merged.path(bucket.field());
            if (!moves.isObject()) {
                merged.putObject(bucket.field());
                continue;
            }
            moves.fields().forEachRemaining(entry -> {
                ObjectNode move = (ObjectNode) entry.getValue();
                String identity = moveIdentity(move);
                existingMoves.add(identity);
                JsonNode latest = sourceMoves.get(identity);
                if (latest != null) {
                    mergeMove(move, latest);
                }
            });
        }

        for (MoveBucket bucket : SOURCE_MOVE_BUCKETS) {
            JsonNode moves = source.path(bucket.field());
            if (!moves.isObject()) {
                continue;
            }
            ObjectNode target = (ObjectNode) merged.path(bucket.field());
            moves.fields().forEachRemaining(entry -> {
                JsonNode move = entry.getValue();
                if (existingMoves.add(moveIdentity(move))) {
                    target.set(entry.getKey(), newMove(move));
                }
            });
        }
        return merged;
    }

    private JsonNode newPokemon(JsonNode source) {
        ObjectNode pokemon = ((ObjectNode) source).deepCopy();
        pokemon.putObject("legacyQuickMoves");
        pokemon.putObject("legacyCinematicMoves");
        for (MoveBucket bucket : SOURCE_MOVE_BUCKETS) {
            JsonNode moves = pokemon.path(bucket.field());
            if (!moves.isObject()) {
                pokemon.putObject(bucket.field());
                continue;
            }
            moves.elements().forEachRemaining(move -> {
                if (move instanceof ObjectNode moveObject
                        && !moveObject.has("damageWindowStartMs")) {
                    moveObject.put("damageWindowStartMs",
                            Math.round(moveObject.path("durationMs").asDouble() * 0.85));
                }
            });
        }
        return pokemon;
    }

    private Map<String, JsonNode> sourceMoves(JsonNode source) {
        Map<String, JsonNode> moves = new HashMap<>();
        for (MoveBucket bucket : SOURCE_MOVE_BUCKETS) {
            JsonNode node = source.path(bucket.field());
            if (node.isObject()) {
                node.elements().forEachRemaining(move -> moves.put(moveIdentity(move), move));
            }
        }
        return moves;
    }

    private void mergeMove(ObjectNode target, JsonNode source) {
        target.set("names", source.path("names").deepCopy());
        target.set("type", source.path("type").deepCopy());
        target.set("power", source.path("power").deepCopy());
        target.set("durationMs", source.path("durationMs").deepCopy());
        target.set("energy", source.path("energy").deepCopy());
    }

    private ObjectNode newMove(JsonNode source) {
        ObjectNode move = ((ObjectNode) source).deepCopy();
        if (!move.has("damageWindowStartMs")) {
            move.put("damageWindowStartMs", Math.round(move.path("durationMs").asDouble() * 0.85));
        }
        return move;
    }

    private void copyObject(JsonNode source, ObjectNode target, String field) {
        target.set(field, source.path(field).deepCopy());
    }

    private String moveIdentity(JsonNode move) {
        return move.path("names").path("Korean").asText()
                + '\u0000' + move.path("type").path("type").asText();
    }

    private void writeParts(Map<Integer, JsonNode> pokemon, String sourceHash) throws IOException {
        Map<Integer, List<String>> linesByPart = new LinkedHashMap<>();
        for (int part = 0; part < PART_COUNT; part++) {
            List<String> lines = new ArrayList<>();
            lines.add("# pokemon-go-api normal-form calculation data");
            lines.add("# source-sha512 " + sourceHash);
            lines.add("# P no attack defense stamina primaryType secondaryType");
            lines.add("# M no bucket moveId nameKOBase64 type power durationMs energy damageWindowStartMs");
            linesByPart.put(part, lines);
        }

        for (Map.Entry<Integer, JsonNode> entry : pokemon.entrySet()) {
            int no = entry.getKey();
            int part = (no - 1) / 100;
            if (part < 0 || part >= PART_COUNT) {
                throw new IOException("지원 범위를 벗어난 도감 번호입니다: " + no);
            }
            JsonNode node = entry.getValue();
            JsonNode stats = node.path("stats");
            linesByPart.get(part).add(String.join("\t",
                    "P",
                    Integer.toString(no),
                    stats.path("attack").asText(),
                    stats.path("defense").asText(),
                    stats.path("stamina").asText(),
                    node.path("primaryType").path("type").asText(),
                    node.path("secondaryType").path("type").asText()));
            for (MoveBucket bucket : MOVE_BUCKETS) {
                JsonNode moves = node.path(bucket.field());
                if (!moves.isObject()) {
                    continue;
                }
                moves.fields().forEachRemaining(move -> linesByPart.get(part).add(
                        moveLine(no, bucket.code(), move.getKey(), move.getValue())));
            }
        }

        Map<Path, Path> candidates = new LinkedHashMap<>();
        try {
            for (int part = 0; part < PART_COUNT; part++) {
                Path target = dataFileStore.prepare(DATA_FILE_PATTERN.formatted(part));
                Path candidate = target.resolveSibling(target.getFileName() + ".tmp");
                Files.write(candidate, linesByPart.get(part), StandardCharsets.UTF_8);
                candidates.put(target, candidate);
            }
            for (Map.Entry<Path, Path> candidate : candidates.entrySet()) {
                replace(candidate.getValue(), candidate.getKey());
            }
        } finally {
            for (Path candidate : candidates.values()) {
                Files.deleteIfExists(candidate);
            }
        }
    }

    private String moveLine(int no, String bucket, String id, JsonNode move) {
        String koreanName = move.path("names").path("Korean").asText();
        String encodedName = Base64.getEncoder().encodeToString(
                koreanName.getBytes(StandardCharsets.UTF_8));
        double duration = move.path("durationMs").asDouble();
        String damageWindow = move.has("damageWindowStartMs")
                ? move.path("damageWindowStartMs").asText()
                : Long.toString(Math.round(duration * 0.85));
        return String.join("\t",
                "M",
                Integer.toString(no),
                bucket,
                id,
                encodedName,
                move.path("type").path("type").asText(),
                move.path("power").asText(),
                move.path("durationMs").asText(),
                move.path("energy").asText(),
                damageWindow);
    }

    private void replace(Path source, Path target) throws IOException {
        try {
            Files.move(source, target,
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException exception) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private record MoveBucket(String field, String code) {
    }
}
