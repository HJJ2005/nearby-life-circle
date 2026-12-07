package com.hjj.service.impl;

import com.hjj.entity.FeedOutbox;
import com.hjj.mapper.FeedOutboxMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static com.hjj.utils.RedisConstants.FEED_KEY;

@Component
@Slf4j
public class FeedOutboxPublisher {
    @Resource
    private FeedOutboxMapper outboxMapper;
    @Resource(name = "stringRedisTemplate")
    private StringRedisTemplate redisTemplate;

    @Scheduled(fixedDelayString = "${app.feed.outbox-delay-ms:2000}")
    public void publishPending() {
        List<FeedOutbox> pending;
        try {
            pending = outboxMapper.selectPending();
            } catch (RuntimeException failure) {
                log.warn("Feed outbox poll failed", failure);
            return;
        }
        for (FeedOutbox event : pending) {
            try {
                redisTemplate.opsForZSet().add(FEED_KEY + event.getUserId(),
                        event.getPostId().toString(),
                        event.getCreateTime().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli());
                Long size = redisTemplate.opsForZSet().size(FEED_KEY + event.getUserId());
                if (size != null && size > 2000) {
                    redisTemplate.opsForZSet().removeRange(FEED_KEY + event.getUserId(), 0, size - 2001);
                }
                outboxMapper.markPublished(event.getId());
            } catch (RuntimeException failure) {
                int attempt = event.getRetryCount() == null ? 1 : event.getRetryCount() + 1;
                long delaySeconds = Math.min(300L, 1L << Math.min(attempt, 8));
                String error = failure.getClass().getSimpleName();
                log.warn("Feed outbox delivery failed, id={}, retry={}", event.getId(), attempt, failure);
                try {
                    outboxMapper.markFailed(event.getId(), LocalDateTime.now().plusSeconds(delaySeconds), error);
                } catch (RuntimeException databaseFailure) {
                    log.error("Could not schedule feed outbox retry, id={}", event.getId(), databaseFailure);
                }
            }
        }
    }
}
