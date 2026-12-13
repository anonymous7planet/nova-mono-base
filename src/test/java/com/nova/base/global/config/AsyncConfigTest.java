package com.nova.base.global.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.core.task.TaskDecorator;

class AsyncConfigTest {

    private final TaskDecorator decorator = new AsyncConfig().mdcTaskDecorator();

    @AfterEach
    void tearDown() {
        MDC.clear();
    }

    @Test
    @DisplayName("요청 스레드의 traceId 가 비동기 작업으로 넘어가고, 끝나면 원래 값으로 돌아온다")
    void copiesMdc() throws Exception {
        MDC.put("traceId", "trace-1");
        AtomicReference<String> seen = new AtomicReference<>();
        Runnable decorated = decorator.decorate(() -> seen.set(MDC.get("traceId")));

        MDC.put("traceId", "other"); // 실행 스레드에 원래 있던 값
        decorated.run();

        assertThat(seen.get()).isEqualTo("trace-1");
        assertThat(MDC.get("traceId")).isEqualTo("other");
    }

    @Test
    @DisplayName("요청 스레드에 MDC 가 없으면 비동기 작업에서도 비어 있다")
    void emptyMdc() throws Exception {
        AtomicReference<String> seen = new AtomicReference<>("x");
        Runnable decorated = decorator.decorate(() -> seen.set(MDC.get("traceId")));

        Thread thread = new Thread(decorated);
        thread.start();
        thread.join();

        assertThat(seen.get()).isNull();
    }
}
