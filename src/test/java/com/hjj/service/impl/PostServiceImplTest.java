package com.hjj.service.impl;

import com.hjj.dto.Result;
import com.hjj.dto.UserDTO;
import com.hjj.entity.Post;
import com.hjj.entity.PostLike;
import com.hjj.mapper.FeedOutboxMapper;
import com.hjj.mapper.FollowMapper;
import com.hjj.mapper.PostLikeMapper;
import com.hjj.mapper.PostMapper;
import com.hjj.utils.UserHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PostServiceImplTest {
    private PostServiceImpl service;
    private PostMapper postMapper;
    private PostLikeMapper postLikeMapper;

    @BeforeEach
    void setUp() {
        service = new PostServiceImpl();
        postMapper = mock(PostMapper.class);
        postLikeMapper = mock(PostLikeMapper.class);
        ReflectionTestUtils.setField(service, "baseMapper", postMapper);
        ReflectionTestUtils.setField(service, "postLikeMapper", postLikeMapper);
        ReflectionTestUtils.setField(service, "followMapper", mock(FollowMapper.class));
        ReflectionTestUtils.setField(service, "feedOutboxMapper", mock(FeedOutboxMapper.class));
        UserDTO user = new UserDTO();
        user.setId(10L);
        UserHolder.saveUser(user);
    }

    @AfterEach
    void clearUserContext() {
        UserHolder.removeUser();
    }

    @Test
    void repeatedPutLikeDoesNotDuplicateRelationOrIncrementCount() {
        Post post = new Post();
        post.setId(20L);
        post.setStatus(0);
        when(postMapper.lockById(20L)).thenReturn(post);
        when(postLikeMapper.findLike(20L, 10L)).thenReturn(new PostLike());

        Result result = service.setPostLike(20L, true);

        assertTrue(result.getSuccess());
        verify(postLikeMapper, never()).insert(org.mockito.ArgumentMatchers.any(PostLike.class));
        verify(postMapper, never()).update(org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.any());
    }

    @Test
    void repeatedDeleteLikeDoesNotDecrementCountAgain() {
        Post post = new Post();
        post.setId(20L);
        post.setStatus(0);
        when(postMapper.lockById(20L)).thenReturn(post);
        when(postLikeMapper.findLike(20L, 10L)).thenReturn(null);

        Result result = service.setPostLike(20L, false);

        assertTrue(result.getSuccess());
        verify(postLikeMapper, never()).deleteById(org.mockito.ArgumentMatchers.anyLong());
        verify(postMapper, never()).update(org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.any());
    }
}
