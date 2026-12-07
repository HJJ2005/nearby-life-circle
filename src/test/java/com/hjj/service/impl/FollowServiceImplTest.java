package com.hjj.service.impl;

import com.hjj.dto.Result;
import com.hjj.dto.UserDTO;
import com.hjj.entity.Follow;
import com.hjj.mapper.FollowMapper;
import com.hjj.utils.UserHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FollowServiceImplTest {

    private FollowServiceImpl service;
    private FollowMapper followMapper;
    private StringRedisTemplate redisTemplate;
    private SetOperations<String, String> setOperations;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        service = new FollowServiceImpl();
        followMapper = mock(FollowMapper.class);
        redisTemplate = mock(StringRedisTemplate.class);
        setOperations = mock(SetOperations.class);
        ReflectionTestUtils.setField(service, "baseMapper", followMapper);
        ReflectionTestUtils.setField(service, "followMapper", followMapper);
        ReflectionTestUtils.setField(service, "stringRedisTemplate", redisTemplate);
        when(redisTemplate.opsForSet()).thenReturn(setOperations);
        UserDTO user = new UserDTO();
        user.setId(10L);
        UserHolder.saveUser(user);
    }

    @AfterEach
    void clearUserContext() {
        UserHolder.removeUser();
    }

    @Test
    void rejectsFollowingSelfWithoutWritingToDatabaseOrRedis() {
        Result result = service.follow(10L, true);

        assertFalse(result.getSuccess());
        verify(followMapper, never()).insert(any(Follow.class));
        verify(redisTemplate, never()).opsForSet();
    }

    @Test
    void duplicateFollowIsIdempotentWhenUniqueIndexRejectsInsert() {
        when(followMapper.insert(any(Follow.class)))
                .thenThrow(new DuplicateKeyException("duplicate relation"));

        Result result = service.follow(20L, true);

        assertTrue(result.getSuccess());
        verify(setOperations).add("follows:10", "20");
    }
}
