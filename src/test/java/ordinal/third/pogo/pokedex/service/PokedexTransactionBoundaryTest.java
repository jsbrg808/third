package ordinal.third.pogo.pokedex.service;

import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.function.BiConsumer;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class PokedexTransactionBoundaryTest {

    @Test
    void externalIoWorkflowsAreNotTransactional() throws Exception {
        assertNull(transactionalAnnotation("downloadPokedexJson"));
        assertNull(transactionalAnnotation("processPokedexStep2"));
        assertNull(transactionalAnnotation("processCalcyDexMoveSets"));
    }

    @Test
    void databaseReplacementMethodsOwnShortTransactions() throws Exception {
        assertNotNull(PokedexImportStore.class
                .getMethod("replacePokedex", List.class, BiConsumer.class)
                .getAnnotation(Transactional.class));
        assertNotNull(PokedexImportStore.class
                .getMethod("replaceSpecies", List.class, BiConsumer.class)
                .getAnnotation(Transactional.class));
        assertNotNull(PokedexImportStore.class
                .getMethod("replaceMoveSets", List.class)
                .getAnnotation(Transactional.class));
    }

    private Transactional transactionalAnnotation(String methodName) throws Exception {
        return PokedexService.class.getMethod(methodName).getAnnotation(Transactional.class);
    }
}
