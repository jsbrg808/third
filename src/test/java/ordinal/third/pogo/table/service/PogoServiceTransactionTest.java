package ordinal.third.pogo.table.service;

import ordinal.third.pogo.table.mapper.Pogo5TableMapper;
import ordinal.third.pogo.table.mapper.Pogo5deMapper;
import ordinal.third.pogo.vo.Pogo5TableVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PogoServiceTransactionTest {

    private Pogo5TableMapper mapper;
    private PlatformTransactionManager transactionManager;
    private TransactionStatus transactionStatus;
    private PogoService service;

    @BeforeEach
    void setUp() {
        mapper = mock(Pogo5TableMapper.class);
        transactionManager = mock(PlatformTransactionManager.class);
        transactionStatus = mock(TransactionStatus.class);
        when(transactionManager.getTransaction(any())).thenReturn(transactionStatus);

        PogoService target = new PogoService(mapper, mock(Pogo5deMapper.class));
        TransactionInterceptor interceptor = new TransactionInterceptor();
        interceptor.setTransactionManager(transactionManager);
        interceptor.setTransactionAttributeSource(new AnnotationTransactionAttributeSource());
        ProxyFactory proxyFactory = new ProxyFactory(target);
        proxyFactory.addAdvice(interceptor);
        service = (PogoService) proxyFactory.getProxy();
    }

    @Test
    void rollsBackDeleteWhenSequenceCompactionFails() {
        Pogo5TableVO vo = new Pogo5TableVO();
        vo.setSrlNo(3);
        doThrow(new IllegalStateException("sequence compaction failed"))
                .when(mapper).updateDec("POGO_5F", vo);

        assertThrows(
                IllegalStateException.class,
                () -> service.deletePogo5Table("5f", vo));

        verify(mapper).delete("POGO_5F", vo);
        verify(transactionManager).rollback(transactionStatus);
    }

    @Test
    void rollsBackSequenceShiftWhenInsertFails() {
        Pogo5TableVO vo = new Pogo5TableVO();
        vo.setSrlNo(3);
        vo.setAls("Xm40피카츄 98");
        doThrow(new IllegalStateException("insert failed"))
                .when(mapper).insert("POGO_5T", vo);

        assertThrows(
                IllegalStateException.class,
                () -> service.insertPogo5Table("5t", vo));

        verify(mapper).updateInc("POGO_5T", vo);
        verify(transactionManager).rollback(transactionStatus);
    }
}
