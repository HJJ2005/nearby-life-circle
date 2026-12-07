package com.hjj.service.impl;

import com.hjj.entity.Place;
import com.hjj.entity.PlaceCategory;
import com.hjj.mapper.PlaceCategoryMapper;
import com.hjj.mapper.PlaceMapper;
import com.hjj.utils.RedisConstants;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.geo.Point;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import javax.annotation.Resource;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class PlaceGeoIndexSync {
    @Resource
    private PlaceMapper placeMapper;
    @Resource
    private PlaceCategoryMapper categoryMapper;
    @Resource(name = "stringRedisTemplate")
    private StringRedisTemplate redisTemplate;

    @EventListener(ApplicationReadyEvent.class)
    public void initializeIndex() {
        rebuildAll();
    }

    @Scheduled(fixedDelayString = "${app.place.geo-rebuild-delay-ms:300000}")
    public void repairIndex() {
        rebuildAll();
    }

    public void afterCommitSync(Place previous, Place current) {
        Runnable sync = () -> {
            try {
                if (previous != null && previous.getTypeId() != null) {
                    redisTemplate.opsForGeo().remove(key(previous.getTypeId()), previous.getId().toString());
                }
                if (current != null && isIndexable(current)) {
                    redisTemplate.opsForGeo().add(key(current.getTypeId()),
                            new Point(current.getX(), current.getY()), current.getId().toString());
                }
            } catch (RuntimeException e) {
                log.warn("Place GEO index update failed; scheduled rebuild will repair it", e);
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    sync.run();
                }
            });
        } else {
            sync.run();
        }
    }

    public void rebuildAll() {
        try {
            List<PlaceCategory> categories = categoryMapper.selectList(null);
            List<Place> places = placeMapper.selectList(null);
            Map<Long, List<Place>> byCategory = new HashMap<>();
            for (Place place : places) {
                if (isIndexable(place)) {
                    byCategory.computeIfAbsent(place.getTypeId(), ignored -> new java.util.ArrayList<>()).add(place);
                }
            }
            for (PlaceCategory category : categories) {
                String key = key(category.getId());
                redisTemplate.delete(key);
                for (Place place : byCategory.getOrDefault(category.getId(), List.of())) {
                    redisTemplate.opsForGeo().add(key, new Point(place.getX(), place.getY()),
                            place.getId().toString());
                }
            }
        } catch (RuntimeException e) {
            log.error("Could not rebuild place GEO indexes", e);
        }
    }

    private boolean isIndexable(Place place) {
        return place != null && place.getId() != null && place.getTypeId() != null
                && place.getX() != null && place.getY() != null
                && Double.isFinite(place.getX()) && Double.isFinite(place.getY())
                && place.getX() >= -180 && place.getX() <= 180
                && place.getY() >= -90 && place.getY() <= 90;
    }

    private String key(Long categoryId) {
        return RedisConstants.SHOP_GEO_KEY + categoryId;
    }
}
