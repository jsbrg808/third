package ordinal.third.pogo.pokedex.service;

import ordinal.third.pogo.calcydex.mapper.CalcyDexMoveSetMapper;
import ordinal.third.pogo.pokedex.mapper.PokedexJsonMapper;
import ordinal.third.pogo.pokedex.mapper.PokemonSpeciesCsvMapper;
import ordinal.third.pogo.vo.PokemonSpeciesCsvVO;
import ordinal.third.pogo.vo.PokedexUpdateStep;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;

import javax.sql.DataSource;
import java.util.List;
import ordinal.third.pogo.calcydex.service.CalcyDexMoveSetCalculator;
import ordinal.third.pogo.calcydex.service.CalcyDexPokemonClient;
import ordinal.third.pogo.calcydex.service.CalcyDexSourceClient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PokedexServiceTransactionTest {

    private PokemonSpeciesCsvMapper speciesMapper;
    private CalcyDexMoveSetMapper moveSetMapper;
    private CalcyDexPokemonClient pokemonClient;
    private CalcyDexSourceClient sourceClient;
    private PokedexImportStore importStore;
    private PlatformTransactionManager transactionManager;
    private TransactionStatus transactionStatus;
    private PokedexService service;

    @BeforeEach
    void setUp() {
        speciesMapper = mock(PokemonSpeciesCsvMapper.class);
        moveSetMapper = mock(CalcyDexMoveSetMapper.class);
        pokemonClient = mock(CalcyDexPokemonClient.class);
        sourceClient = mock(CalcyDexSourceClient.class);
        importStore = mock(PokedexImportStore.class);
        transactionManager = mock(PlatformTransactionManager.class);
        transactionStatus = mock(TransactionStatus.class);
        when(transactionManager.getTransaction(any())).thenReturn(transactionStatus);

        PokedexService target = new PokedexService(
                mock(PokedexJsonMapper.class),
                speciesMapper,
                moveSetMapper,
                mock(CalcyDexMoveSetCalculator.class),
                pokemonClient,
                sourceClient,
                mock(PokedexJsonParser.class),
                mock(PokemonSpeciesCsvParser.class),
                mock(PokedexDataProcessor.class),
                mock(PokedexSourceClient.class),
                importStore,
                mock(DataSource.class));

        TransactionInterceptor interceptor = new TransactionInterceptor();
        interceptor.setTransactionManager(transactionManager);
        interceptor.setTransactionAttributeSource(new AnnotationTransactionAttributeSource());
        ProxyFactory proxyFactory = new ProxyFactory(target);
        proxyFactory.addAdvice(interceptor);
        service = (PokedexService) proxyFactory.getProxy();
    }

    @Test
    void rollsBackWhenBatchUpdateFails() {
        when(speciesMapper.selectAll()).thenReturn(List.of(species(1, null, 1)));
        doThrow(new IllegalStateException("DB batch failed"))
                .when(speciesMapper).updateBaseNoAndEvlBatch(anyList());

        PokedexUpdateException exception = assertThrows(
                PokedexUpdateException.class,
                () -> service.processPokedexStep2_5());

        assertEquals(PokedexUpdateStep.STEP2_5, exception.getStep());
        assertEquals("오류 발생: DB batch failed", exception.getMessage());
        assertTrue(exception.getDetails().contains("예외 발생: DB batch failed"));
        verify(transactionManager).rollback(transactionStatus);
    }

    @Test
    void rollsBackCorrectionsWhenSourceTableIsEmpty() {
        when(speciesMapper.selectAll()).thenReturn(List.of());

        PokedexUpdateException exception = assertThrows(
                PokedexUpdateException.class,
                () -> service.processPokedexStep2_5());

        assertEquals(PokedexUpdateStep.STEP2_5, exception.getStep());
        verify(speciesMapper).updateEvolutionChainIdFor809();
        verify(speciesMapper).updateGenderRateFor916();
        verify(transactionManager).rollback(transactionStatus);
    }

    @Test
    void keepsExistingMoveSetsWhenRemoteFetchFails() throws Exception {
        when(moveSetMapper.selectTopRankedPokedexNos()).thenReturn(List.of(25));
        when(pokemonClient.fetchNormalForm(25))
                .thenThrow(new IllegalStateException("remote fetch failed"));

        assertThrows(
                IllegalStateException.class,
                () -> service.processCalcyDexMoveSets());

        verify(sourceClient).refresh(anyList());
        verify(pokemonClient).refresh();
        verifyNoInteractions(importStore);
        verifyNoInteractions(transactionManager);
    }

    private PokemonSpeciesCsvVO species(int id, Integer parentId, int chainId) {
        PokemonSpeciesCsvVO species = new PokemonSpeciesCsvVO();
        species.setId(id);
        species.setEvolvesFromSpeciesId(parentId);
        species.setEvolutionChainId(chainId);
        return species;
    }
}
