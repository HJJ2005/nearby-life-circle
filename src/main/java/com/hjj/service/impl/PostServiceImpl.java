package com.hjj.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hjj.dto.Result;
import com.hjj.dto.ScrollResult;
import com.hjj.dto.UserDTO;
import com.hjj.entity.FeedOutbox;
import com.hjj.entity.Follow;
import com.hjj.entity.Post;
import com.hjj.entity.PostLike;
import com.hjj.entity.Place;
import com.hjj.entity.User;
import com.hjj.mapper.FeedOutboxMapper;
import com.hjj.mapper.FollowMapper;
import com.hjj.mapper.PostLikeMapper;
import com.hjj.mapper.PostMapper;
import com.hjj.mapper.PlaceMapper;
import com.hjj.service.IPostService;
import com.hjj.utils.SystemConstants;
import com.hjj.utils.UserHolder;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static com.hjj.utils.RedisConstants.FEED_KEY;
import static com.hjj.utils.RedisConstants.UV_POST_KEY;
import static com.hjj.utils.RedisConstants.UV_POST_TTL;

@Service
public class PostServiceImpl extends ServiceImpl<PostMapper, Post> implements IPostService {
    private static final int MAX_TITLE_LENGTH = 100;
    private static final int MAX_CONTENT_LENGTH = 2000;
    private static final int MAX_IMAGES_LENGTH = 2048;

    @Resource
    private UserServiceImpl userService;
    @Resource
    private FollowMapper followMapper;
    @Resource
    private PostLikeMapper postLikeMapper;
    @Resource
    private PlaceMapper placeMapper;
    @Resource
    private FeedOutboxMapper feedOutboxMapper;
    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Override
    @Transactional
    public Result setPostLike(Long postId, boolean liked) {
        UserDTO user = UserHolder.getUser();
        if (user == null || user.getId() == null) return Result.fail("请先登录");
        if (postId == null) return Result.fail("动态编号不正确");

        // Lock one post row to serialize concurrent state changes and keep the counter accurate.
        Post post = baseMapper.lockById(postId);
        if (post == null || !Integer.valueOf(0).equals(post.getStatus())) {
            return Result.fail("动态不存在或已下架");
        }
        PostLike current = postLikeMapper.findLike(postId, user.getId());
        boolean changed = false;
        if (liked && current == null) {
            PostLike relation = new PostLike();
            relation.setPostId(postId);
            relation.setUserId(user.getId());
            relation.setCreateTime(LocalDateTime.now());
            try {
                postLikeMapper.insert(relation);
                changed = true;
            } catch (DuplicateKeyException ignored) {
                // The unique key is the final idempotency guard across application instances.
            }
        } else if (!liked && current != null) {
            changed = postLikeMapper.deleteById(current.getId()) == 1;
        }

        if (changed) {
            int delta = liked ? 1 : -1;
            int countUpdated = baseMapper.update(null, new LambdaUpdateWrapper<Post>()
                    .eq(Post::getId, postId)
                    .setSql("liked = GREATEST(COALESCE(liked, 0) + (" + delta + "), 0)"));
            if (countUpdated != 1) throw new IllegalStateException("动态点赞数更新失败");
        }
        return Result.ok();
    }

    @Override
    public Result queryPostById(Long id) {
        Post post = getById(id);
        if (post == null || !Integer.valueOf(0).equals(post.getStatus())) return Result.fail("动态不存在");
        fillUser(post);
        setLikeFlags(List.of(post));
        recordUv(id);
        return Result.ok(post);
    }

    private void recordUv(Long postId) {
        UserDTO user = UserHolder.getUser();
        if (user == null || user.getId() == null) return;
        String key = UV_POST_KEY + postId + ":" + LocalDate.now();
        stringRedisTemplate.opsForHyperLogLog().add(key, user.getId().toString());
        stringRedisTemplate.expire(key, UV_POST_TTL, TimeUnit.DAYS);
    }

    @Override
    public Result queryPostUv(Long id) {
        Post post = getById(id);
        if (post == null || !Integer.valueOf(0).equals(post.getStatus())) return Result.fail("动态不存在");
        String key = UV_POST_KEY + id + ":" + LocalDate.now();
        Long uv = stringRedisTemplate.opsForHyperLogLog().size(key);
        return Result.ok(uv == null ? 0L : uv);
    }

    @Override
    public Result queryHotPost(Integer current) {
        if (current == null || current < 1) return Result.fail("页码不正确");
        Page<Post> page = lambdaQuery().eq(Post::getStatus, 0)
                .orderByDesc(Post::getLiked).orderByDesc(Post::getId)
                .page(new Page<>(current, SystemConstants.MAX_PAGE_SIZE));
        List<Post> posts = page.getRecords();
        posts.forEach(this::fillUser);
        setLikeFlags(posts);
        return Result.ok(posts, page.getTotal());
    }

    @Override
    public Result queryMyPosts(Integer current) {
        UserDTO user = UserHolder.getUser();
        if (user == null || user.getId() == null) return Result.fail("请先登录");
        if (current == null || current < 1) return Result.fail("页码不正确");
        Page<Post> page = lambdaQuery().eq(Post::getUserId, user.getId()).eq(Post::getStatus, 0)
                .orderByDesc(Post::getCreateTime)
                .page(new Page<>(current, SystemConstants.MAX_PAGE_SIZE));
        List<Post> posts = page.getRecords();
        posts.forEach(this::fillUser);
        setLikeFlags(posts);
        return Result.ok(posts, page.getTotal());
    }

    @Override
    public Result queryPostsByUser(Long userId, Integer current) {
        if (userId == null || current == null || current < 1) return Result.fail("用户编号或页码不正确");
        Page<Post> page = lambdaQuery().eq(Post::getUserId, userId).eq(Post::getStatus, 0)
                .orderByDesc(Post::getCreateTime)
                .page(new Page<>(current, SystemConstants.MAX_PAGE_SIZE));
        List<Post> posts = page.getRecords();
        posts.forEach(this::fillUser);
        setLikeFlags(posts);
        return Result.ok(posts, page.getTotal());
    }

    @Override
    public Result deleteOwnPost(Long postId) {
        UserDTO user = UserHolder.getUser();
        if (user == null || user.getId() == null) return Result.fail("请先登录");
        Post post = getById(postId);
        if (post == null || !user.getId().equals(post.getUserId())) {
            return Result.fail("动态不存在或无权删除");
        }
        if (!Integer.valueOf(0).equals(post.getStatus())) return Result.ok();
        post.setStatus(2);
        post.setUpdateTime(LocalDateTime.now());
        return updateById(post) ? Result.ok() : Result.fail("删除动态失败");
    }

    private void setLikeFlags(List<Post> posts) {
        UserDTO user = UserHolder.getUser();
        if (user == null || posts == null || posts.isEmpty()) return;
        List<Long> postIds = posts.stream().map(Post::getId).collect(Collectors.toList());
        Set<Long> likedIds = postLikeMapper.findLikedPostIds(user.getId(), postIds)
                .stream().collect(Collectors.toSet());
        posts.forEach(post -> post.setIsLike(likedIds.contains(post.getId())));
    }

    @Override
    public Result queryPostLikes(Long id) {
        Post post = getById(id);
        if (post == null || !Integer.valueOf(0).equals(post.getStatus())) return Result.fail("动态不存在");
        List<PostLike> likes = postLikeMapper.selectList(new LambdaQueryWrapper<PostLike>()
                .eq(PostLike::getPostId, id).orderByDesc(PostLike::getCreateTime).last("LIMIT 5"));
        if (likes.isEmpty()) return Result.ok(List.of());
        List<Long> userIds = likes.stream().map(PostLike::getUserId).collect(Collectors.toList());
        List<UserDTO> users = userService.listByIds(userIds).stream()
                .map(user -> BeanUtil.copyProperties(user, UserDTO.class)).collect(Collectors.toList());
        return Result.ok(users);
    }

    @Override
    @Transactional
    public Result savePost(Post post) {
        UserDTO user = UserHolder.getUser();
        if (user == null || user.getId() == null) return Result.fail("请先登录");
        if (post == null || StrUtil.isBlank(post.getTitle())
                || post.getTitle().trim().length() > MAX_TITLE_LENGTH
                || StrUtil.isBlank(post.getContent())
                || post.getContent().trim().length() > MAX_CONTENT_LENGTH
                || (post.getImages() != null && post.getImages().length() > MAX_IMAGES_LENGTH)
                || (post.getImages() != null && !post.getImages().isBlank()
                && post.getImages().split(",").length > 9)) {
            return Result.fail("标题、内容或图片信息不符合要求");
        }

        boolean hasLocalPlace = post.getLocalPlaceId() != null && post.getLocalPlaceId() > 0;
        boolean hasAmapPlace = "AMAP".equals(post.getPlaceProvider())
                && StrUtil.isNotBlank(post.getExternalPlaceId())
                && StrUtil.isNotBlank(post.getPlaceName())
                && validLongitude(post.getPlaceLongitude()) && validLatitude(post.getPlaceLatitude());
        if (hasLocalPlace == hasAmapPlace) return Result.fail("请选择一个有效的关联地点");
        Place localPlace = hasLocalPlace ? placeMapper.selectById(post.getLocalPlaceId()) : null;
        if (hasLocalPlace && localPlace == null) return Result.fail("关联的地点不存在");
        if (hasAmapPlace) {
            post.setLocalPlaceId(null);
        } else {
            post.setPlaceProvider(null);
            post.setExternalPlaceId(null);
            post.setPlaceName(localPlace.getName());
            post.setPlaceAddress(localPlace.getAddress());
            post.setPlaceLongitude(localPlace.getX());
            post.setPlaceLatitude(localPlace.getY());
        }

        post.setTitle(post.getTitle().trim());
        post.setContent(post.getContent().trim());
        post.setUserId(user.getId());
        post.setLiked(0);
        post.setComments(0);
        post.setStatus(0);
        post.setCreateTime(LocalDateTime.now());
        post.setUpdateTime(LocalDateTime.now());
        if (!save(post)) return Result.fail("动态发布失败");

        LocalDateTime now = LocalDateTime.now();
        for (Follow follow : followMapper.selectList(new LambdaQueryWrapper<Follow>()
                .eq(Follow::getFollowUserId, user.getId()))) {
            FeedOutbox event = new FeedOutbox();
            event.setPostId(post.getId());
            event.setUserId(follow.getUserId());
            event.setStatus(0);
            event.setRetryCount(0);
            event.setNextRetryTime(now);
            event.setCreateTime(now);
            event.setUpdateTime(now);
            feedOutboxMapper.insert(event);
        }
        return Result.ok(post);
    }

    private boolean validLongitude(Double value) {
        return value != null && Double.isFinite(value) && value >= -180 && value <= 180;
    }

    private boolean validLatitude(Double value) {
        return value != null && Double.isFinite(value) && value >= -90 && value <= 90;
    }

    @Override
    public Result queryPostFollow(Long max, Integer offset) {
        UserDTO user = UserHolder.getUser();
        if (user == null || user.getId() == null) return Result.fail("请先登录");
        if (max == null || max < 0 || offset == null || offset < 0) return Result.fail("游标参数不正确");
        Set<ZSetOperations.TypedTuple<String>> tuples = stringRedisTemplate.opsForZSet()
                .reverseRangeByScoreWithScores(FEED_KEY + user.getId(), 0, max, offset, 5);
        if (tuples == null || tuples.isEmpty()) {
            ScrollResult empty = new ScrollResult();
            empty.setList(List.of());
            empty.setOffset(0);
            empty.setMinTime(0L);
            return Result.ok(empty);
        }

        List<Long> ids = new ArrayList<>(tuples.size());
        long minTime = 0;
        int nextOffset = 0;
        for (ZSetOperations.TypedTuple<String> tuple : tuples) {
            if (tuple.getValue() == null || tuple.getScore() == null) continue;
            ids.add(Long.valueOf(tuple.getValue()));
            long score = tuple.getScore().longValue();
            if (score == minTime) nextOffset++;
            else {
                minTime = score;
                nextOffset = 1;
            }
        }
        if (ids.isEmpty()) return Result.ok(new ScrollResult());
        List<Long> followedUserIds = followMapper.selectList(new LambdaQueryWrapper<Follow>()
                        .eq(Follow::getUserId, user.getId()))
                .stream().map(Follow::getFollowUserId).collect(Collectors.toList());
        if (followedUserIds.isEmpty()) return Result.ok(new ScrollResult());
        String order = StrUtil.join(",", ids);
        List<Post> posts = lambdaQuery().in(Post::getId, ids).eq(Post::getStatus, 0)
                .in(Post::getUserId, followedUserIds)
                .last("ORDER BY FIELD(id," + order + ")").list();
        posts.forEach(this::fillUser);
        setLikeFlags(posts);
        ScrollResult result = new ScrollResult();
        result.setList(posts);
        result.setOffset(nextOffset);
        result.setMinTime(minTime);
        return Result.ok(result);
    }

    private void fillUser(Post post) {
        User author = userService.getById(post.getUserId());
        if (author != null) {
            post.setName(author.getNickName());
            post.setIcon(author.getIcon());
        }
    }
}
