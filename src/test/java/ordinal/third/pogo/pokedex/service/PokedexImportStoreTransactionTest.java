package ordinal.third.pogo.pokedex.service;

import ordinal.third.pogo.calcydex.mapper.CalcyDexMoveSetMapper;
import ordinal.third.pogo.pokedex.mapper.PokedexJsonMapper;
import ordinal.third.pogo.pokedex.mapper.PokemonSpeciesCsvMapper;
import ordinal.third.pogo.vo.PokedexJsonVO;
import ordinal.third.pogo.vo.PokemonSpeciesCsvVO;
import ordinal.third.pogo.vo.CalcyDexMoveSetVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PokedexImportStoreTransactionTest {

    private PokedexJsonMapper pokedexJsonMapper;
    private PokemonSpeciesCsvMapper speciesMapper;
    private CalcyDexMoveSetMapper moveSetMapper;
    private PlatformTransactionManager transactionManager;
    private TransactionStatus transactionStatus;
    private PokedexImportStore store;

    @BeforeEach
    void setUp() {
        pokedexJsonMapper = mock(PokedexJsonMapper.class);
        speciesMapper = mock(PokemonSpeciesCsvMapper.class);
        moveSetMapper = mock(CalcyDexMoveSetMapper.class);
        transactionManager = mock(PlatformTransactionManager.class);
        transactionStatus = mock(TransactionStatus.class);
        when(transactionManager.getTransaction(any())).thenReturn(transactionStatus);

        PokedexImportStore target = new PokedexImportStore(
                pokedexJsonMapper,
                speciesMapper,
                moveSetMapper);
        TransactionInterceptor interceptor = new TransactionInterceptor();
        interceptor.setTransactionManager(transactionManager);
        interceptor.setTransactionAttributeSource(new AnnotationTransactionAttributeSource());
        ProxyFactory proxyFactory = new ProxyFactory(target);
        proxyFactory.addAdvice(interceptor);
        store = (PokedexImportStore) proxyFactory.getProxy();
    }

    @Test
    void rollsBackDeleteWhenReplacementBatchFails() {
        List<PokedexJsonVO> pokemon = List.of(new PokedexJsonVO());
        doThrow(new IllegalStateException("batch insert failed"))
                .when(pokedexJsonMapper).insertBatch(anyList());

        assertThrows(
                IllegalStateException.class,
                () -> store.replacePokedex(pokemon, (current, total) -> { }));

        verify(pokedexJsonMapper).deleteAll();
        verify(transactionManager).rollback(transactionStatus);
    }

    @Test
    void rollsBackSpeciesDeleteWhenReplacementBatchFails() {
        List<PokemonSpeciesCsvVO> species = List.of(new PokemonSpeciesCsvVO());
        doThrow(new IllegalStateException("batch insert failed"))
                .when(speciesMapper).insertBatch(anyList());

        assertThrows(
                IllegalStateException.class,
                () -> store.replaceSpecies(species, (current, total) -> { }));

        verify(speciesMapper).deleteAll();
        verify(transactionManager).rollback(transactionStatus);
    }

    @Test
    void rollsBackMoveSetDeleteWhenReplacementBatchFails() {
        List<CalcyDexMoveSetVO> moveSets = List.of(new CalcyDexMoveSetVO());
        doThrow(new IllegalStateException("batch insert failed"))
                .when(moveSetMapper).insertBatch(anyList());

        assertThrows(
                IllegalStateException.class,
                () -> store.replaceMoveSets(moveSets));

        verify(moveSetMapper).deleteAll();
        verify(transactionManager).rollback(transactionStatus);
    }
}
