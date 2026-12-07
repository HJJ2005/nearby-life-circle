package com.hjj.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.hjj.dto.Result;
import com.hjj.dto.UserDTO;
import com.hjj.entity.Follow;
import com.hjj.mapper.FollowMapper;
import com.hjj.service.IFollowService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hjj.utils.UserHolder;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.List;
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
public class FollowServiceImpl extends ServiceImpl<FollowMapper, Follow> implements IFollowService {
    @Resource
    private StringRedisTemplate stringRedisTemplate;
    @Resource
    private FollowMapper followMapper;
    @Resource
    private UserServiceImpl userservice;

    @Override
    public Result follow(Long followUserId, Boolean isFollow) {
        if (followUserId == null || isFollow == null) {
            return Result.fail("关注参数不正确");
        }
        Long userid = UserHolder.getUser().getId();
        if (userid.equals(followUserId)) {
            return Result.fail("不能关注自己");
        }
        String key = "follows:" + userid;
        if (isFollow) {
            Follow follow = new Follow();
            follow.setUserId(userid);
            follow.setFollowUserId(followUserId);
            boolean relationExists = false;
            try {
                relationExists = save(follow);
            } catch (DuplicateKeyException ignored) {
                // The unique database constraint makes repeated/concurrent requests idempotent.
                relationExists = true;
            }
            if (relationExists) {
                try {
                    stringRedisTemplate.opsForSet().add(key, followUserId.toString());
                } catch (RuntimeException ignored) {
                    // The relational row is authoritative; Redis is only a derived index.
                }
            }
        } else {
            followMapper.deleteFollow(userid, followUserId);
            try {
                stringRedisTemplate.opsForSet().remove(key, followUserId.toString());
            } catch (RuntimeException ignored) {
                // Reads use MySQL, so a stale Redis index cannot change follow state.
            }
        }
        return Result.ok();
    }

    @Override
    public Result isfollow(Long followUserId) {
        //获取用户id
        Long userid = UserHolder.getUser().getId();
        if (followUserId == null) {
            return Result.fail("用户编号不正确");
        }
        int count = query().eq("user_id", userid).eq("follow_user_id", followUserId).count();
        return Result.ok(count > 0);
    }

    @Override
    public Result followCommons(Long id) {
        Long userid = UserHolder.getUser().getId();
        if (id == null) {
            return Result.fail("用户编号不正确");
        }
        List<Long> ids = followMapper.selectCommonFollowIds(id, userid);
        if (ids == null || ids.isEmpty()) {
            return Result.ok(List.of());
        }
        List<UserDTO> userDTOS = userservice.listByIds(ids).stream()
                .map(user -> BeanUtil.copyProperties(user, UserDTO.class))
                .collect(Collectors.toList());
        return Result.ok(userDTOS);
    }
}
