package com.hjj.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hjj.dto.CommentView;
import com.hjj.dto.Result;
import com.hjj.dto.UserDTO;
import com.hjj.entity.Post;
import com.hjj.entity.PostComment;
import com.hjj.entity.User;
import com.hjj.mapper.PostCommentMapper;
import com.hjj.mapper.PostMapper;
import com.hjj.mapper.UserMapper;
import com.hjj.service.IPostCommentService;
import com.hjj.utils.UserHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
@Service
public class PostCommentServiceImpl extends ServiceImpl<PostCommentMapper, PostComment> implements IPostCommentService {

    private static final int MAX_CONTENT_LENGTH = 500;
    private static final int PAGE_SIZE = 20;

    @Resource
    private PostMapper blogMapper;
    @Resource
    private UserMapper userMapper;

    public Result listByPost(Long postId, Integer current) {
        if (postId == null || current == null || current < 1) {
            return Result.fail("动态编号或页码不正确");
        }
        Post post = blogMapper.selectById(postId);
        if (post == null || !Integer.valueOf(0).equals(post.getStatus())) {
            return Result.fail("动态不存在");
        }

        Page<PostComment> page = lambdaQuery()
                .eq(PostComment::getPostId, postId)
                .eq(PostComment::getStatus, 0)
                .orderByDesc(PostComment::getCreateTime)
                .orderByDesc(PostComment::getId)
                .page(new Page<>(current, PAGE_SIZE));
        List<PostComment> comments = page.getRecords();
        if (comments.isEmpty()) {
            return Result.ok(List.of(), page.getTotal());
        }

        List<Long> userIds = comments.stream()
                .map(PostComment::getUserId)
                .distinct()
                .collect(Collectors.toList());
        Map<Long, User> users = userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(User::getId, user -> user));
        List<CommentView> views = comments.stream()
                .map(comment -> toView(comment, users.get(comment.getUserId())))
                .collect(Collectors.toList());
        return Result.ok(views, page.getTotal());
    }

    @Transactional
    public Result create(Long postId, String content) {
        UserDTO currentUser = UserHolder.getUser();
        if (currentUser == null || currentUser.getId() == null) {
            return Result.fail("请先登录");
        }
        String normalizedContent = content == null ? "" : content.trim();
        if (normalizedContent.isEmpty() || normalizedContent.length() > MAX_CONTENT_LENGTH) {
            return Result.fail("评论内容需为 1 到 500 个字符");
        }
        Post post = blogMapper.selectById(postId);
        if (post == null || !Integer.valueOf(0).equals(post.getStatus())) {
            return Result.fail("动态不存在");
        }

        LocalDateTime now = LocalDateTime.now();
        PostComment comment = new PostComment();
        comment.setUserId(currentUser.getId());
        comment.setPostId(postId);
        comment.setParentId(0L);
        comment.setAnswerId(0L);
        comment.setContent(normalizedContent);
        comment.setLiked(0);
        comment.setStatus(0);
        comment.setCreateTime(now);
        comment.setUpdateTime(now);
        if (!save(comment)) {
            throw new IllegalStateException("评论保存失败");
        }

        int updated = blogMapper.update(null, new LambdaUpdateWrapper<Post>()
                .eq(Post::getId, postId)
                .setSql("comments = COALESCE(comments, 0) + 1"));
        if (updated != 1) {
            throw new IllegalStateException("动态评论数更新失败");
        }
        User author = userMapper.selectById(currentUser.getId());
        return Result.ok(toView(comment, author));
    }

    @Transactional
    public Result deleteOwn(Long commentId) {
        UserDTO currentUser = UserHolder.getUser();
        if (currentUser == null || currentUser.getId() == null) {
            return Result.fail("请先登录");
        }
        PostComment comment = getById(commentId);
        if (comment == null || !Integer.valueOf(0).equals(comment.getStatus())) {
            return Result.fail("评论不存在");
        }
        if (!currentUser.getId().equals(comment.getUserId())) {
            return Result.fail("只能删除自己的评论");
        }
        if (!removeById(commentId)) {
            return Result.fail("评论删除失败");
        }

        int updated = blogMapper.update(null, new LambdaUpdateWrapper<Post>()
                .eq(Post::getId, comment.getPostId())
                .setSql("comments = GREATEST(COALESCE(comments, 0) - 1, 0)"));
        if (updated != 1) {
            throw new IllegalStateException("动态评论数更新失败");
        }
        return Result.ok();
    }

    private CommentView toView(PostComment comment, User user) {
        return new CommentView(
                comment.getId(),
                comment.getPostId(),
                comment.getUserId(),
                user == null ? null : user.getNickName(),
                user == null ? null : user.getIcon(),
                comment.getContent(),
                comment.getCreateTime());
    }
}
