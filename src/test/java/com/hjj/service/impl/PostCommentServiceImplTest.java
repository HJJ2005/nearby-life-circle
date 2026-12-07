package com.hjj.service.impl;

import com.hjj.dto.CommentView;
import com.hjj.dto.Result;
import com.hjj.dto.UserDTO;
import com.hjj.entity.Post;
import com.hjj.entity.PostComment;
import com.hjj.entity.User;
import com.hjj.mapper.PostCommentMapper;
import com.hjj.mapper.PostMapper;
import com.hjj.mapper.UserMapper;
import com.hjj.utils.UserHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PostCommentServiceImplTest {

    private PostCommentServiceImpl service;
    private PostCommentMapper commentMapper;
    private PostMapper blogMapper;
    private UserMapper userMapper;

    @BeforeEach
    void setUp() {
        service = new PostCommentServiceImpl();
        commentMapper = mock(PostCommentMapper.class);
        blogMapper = mock(PostMapper.class);
        userMapper = mock(UserMapper.class);
        ReflectionTestUtils.setField(service, "baseMapper", commentMapper);
        ReflectionTestUtils.setField(service, "blogMapper", blogMapper);
        ReflectionTestUtils.setField(service, "userMapper", userMapper);
    }

    @AfterEach
    void clearUserContext() {
        UserHolder.removeUser();
    }

    @Test
    void createRejectsBlankContentBeforeDatabaseAccess() {
        UserHolder.saveUser(user(10L));

        Result result = service.create(20L, "  ");

        assertFalse(result.getSuccess());
        verify(blogMapper, never()).selectById(any());
    }

    @Test
    void createStoresAuthorFromLoginContextAndUpdatesPostCount() {
        UserHolder.saveUser(user(10L));
        Post post = new Post();
        post.setStatus(0);
        when(blogMapper.selectById(20L)).thenReturn(post);
        when(commentMapper.insert(any(PostComment.class))).thenAnswer(invocation -> {
            PostComment comment = invocation.getArgument(0);
            comment.setId(30L);
            return 1;
        });
        when(blogMapper.update(isNull(), any())).thenReturn(1);
        when(userMapper.selectById(10L)).thenReturn(new User().setId(10L).setNickName("member"));

        Result result = service.create(20L, "  Nice place  ");

        assertTrue(result.getSuccess());
        CommentView view = assertInstanceOf(CommentView.class, result.getData());
        assertEquals(10L, view.userId());
        assertEquals(20L, view.postId());
        assertEquals("Nice place", view.content());
        verify(blogMapper).update(isNull(), any());
    }

    @Test
    void userCannotDeleteAnotherUsersComment() {
        UserHolder.saveUser(user(10L));
        PostComment comment = new PostComment();
        comment.setId(30L);
        comment.setPostId(20L);
        comment.setUserId(99L);
        comment.setStatus(0);
        when(commentMapper.selectById(30L)).thenReturn(comment);

        Result result = service.deleteOwn(30L);

        assertFalse(result.getSuccess());
        verify(commentMapper, never()).deleteById(30L);
        verify(blogMapper, never()).update(isNull(), any());
    }

    private static UserDTO user(Long id) {
        UserDTO user = new UserDTO();
        user.setId(id);
        return user;
    }
}
