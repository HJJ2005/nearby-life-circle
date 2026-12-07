package com.hjj.utils;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class RedisIdWorker {
    //开始时间戳
    private static final long BEGIN_TIMESTAMP = 1789776000L;
    //序列号位数
    private static final int COUNT_BITS = 32;

    /**
     * 上一次生成 ID 时用到的时间戳（秒，相对 BEGIN_TIMESTAMP）。
     *
     * 存在的意义只有一个：防止时钟回拨产生重复 ID。
     * 时间戳一旦回退，同一秒内就可能生成和之前完全相同的 ID
     * （时间部分相同、序列号又从各自的新 key 开始），订单号重复会直接撞唯一索引。
     */
    private final AtomicLong lastTimestamp = new AtomicLong(-1L);

    private final StringRedisTemplate stringRedisTemplate;

    public RedisIdWorker(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
    }

    /**
     * 生成全局唯一 ID：时间戳（秒，左移 32 位） | 当日自增序列号。
     *
     * 方法名原来是 newxId，属于笔误，已改为 nextId：
     * 语义上是「取下一个 ID」，不是「新建一个 xId」。
     */
    public long nextId(String keyPrefix) {
        //1.生成时间戳
        LocalDateTime now = LocalDateTime.now();
        long nowSecond = now.toEpochSecond(ZoneOffset.UTC);
        long timestamp = resolveTimestamp(nowSecond - BEGIN_TIMESTAMP);
        //2.生成序列号
        //获取当前日期，精确到天
        String date = now.format(DateTimeFormatter.ofPattern("yyyy:MM:dd"));
        //按天分 key：序列号只保证「当天内单调递增」，跨天重新从 1 开始，
        //所以 32 位序列号永远不会被耗尽，也不需要处理溢出
        long count = stringRedisTemplate.opsForValue().increment("icr" + keyPrefix + ":" + date);


        //3.拼接并返回

        return timestamp << COUNT_BITS | count;
    }

    /**
     * 时钟回拨保护：时间戳只允许前进，不允许后退。
     *
     * 处理方式是「钳制」到上一次的值，而不是抛异常。
     * 抛异常会让下单链路直接失败，代价太大；钳制的副作用只是这段时间内
     * ID 的时间部分不再前进，但序列号仍在递增，唯一性不受影响。
     *
     * 用 CAS 而不是 synchronized：这是极热路径，无锁更新更划算。
     */
    private long resolveTimestamp(long timestamp) {
        long last;
        long candidate;
        do {
            last = lastTimestamp.get();
            candidate = Math.max(timestamp, last);
        } while (!lastTimestamp.compareAndSet(last, candidate));
        return candidate;
    }

    public static void main(String[] args) {
        LocalDateTime time = LocalDateTime.of(2026, 9, 19, 0, 0);
        long second = time.toEpochSecond(ZoneOffset.UTC);
        System.out.println(second);
    }
}
