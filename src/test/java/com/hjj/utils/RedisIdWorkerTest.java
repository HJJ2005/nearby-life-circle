package com.hjj.utils;

import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RedisIdWorkerTest {

    @Test
    void generatesUniqueIdsUnderConcurrentRequests() throws Exception {
        int workers = 20;
        int idsPerWorker = 500;
        AtomicLong sequence = new AtomicLong();
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment(anyString()))
                .thenAnswer(invocation -> sequence.incrementAndGet());

        RedisIdWorker idWorker = new RedisIdWorker(redisTemplate);
        Set<Long> ids = ConcurrentHashMap.newKeySet();
        ExecutorService executor = Executors.newFixedThreadPool(workers);
        try {
            Future<?>[] tasks = new Future<?>[workers];
            for (int i = 0; i < workers; i++) {
                tasks[i] = executor.submit(() -> {
                    for (int j = 0; j < idsPerWorker; j++) {
                        ids.add(idWorker.nextId("post"));
                    }
                });
            }
            for (Future<?> task : tasks) {
                task.get(10, TimeUnit.SECONDS);
            }
        } finally {
            executor.shutdownNow();
        }

        assertEquals(workers * idsPerWorker, ids.size());
        assertTrue(sequence.get() == ids.size());
    }
}
