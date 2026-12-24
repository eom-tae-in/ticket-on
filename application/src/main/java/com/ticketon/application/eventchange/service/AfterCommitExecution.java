package com.ticketon.application.eventchange.service;

import java.util.concurrent.Executor;
import java.util.function.Consumer;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 저장이 끝난 뒤에 할 일을 응답과 떼어 실행한다. 예매가 수백 건인 회차를 취소하면 환불과 알림에 몇 분이 걸려 주최자를 기다리게 할 수 없다. 되돌려진
 * 트랜잭션의 일은 하지 않는다.
 * <p>
 * 도중에 서버가 멈추면 남은 환불은 배치가 이어서 요청한다(환불은 이미 저장돼 있다). 알림은 다시 보내지 않는다 — 관객은 예매 내역과 결제 내역에서
 * 본다.
 */
@Component
public class AfterCommitExecution {

    private static final System.Logger LOG = System.getLogger(AfterCommitExecution.class.getName());

    private final Executor executor;

    AfterCommitExecution(@Qualifier("applicationTaskExecutor") Executor executor) {
        this.executor = executor;
    }

    /** 지금 트랜잭션이 커밋되면 실행한다. */
    public void run(String taskName, Runnable task) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                executor.execute(() -> runLoggingFailure(taskName, task));
            }
        });
    }

    /** 하나가 실패해도 나머지를 이어서 한다. */
    public static <T> void forEach(String taskName, Iterable<T> items, Consumer<T> task) {
        items.forEach(item -> runLoggingFailure(taskName, () -> task.accept(item)));
    }

    private static void runLoggingFailure(String taskName, Runnable task) {
        try {
            task.run();
        } catch (RuntimeException exception) {
            LOG.log(System.Logger.Level.ERROR, "저장한 뒤 이어서 하던 일이 실패했습니다: " + taskName, exception);
        }
    }
}
