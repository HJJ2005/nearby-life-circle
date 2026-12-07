package com.hjj.service;

import com.hjj.dto.Result;
import com.hjj.entity.Follow;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
public interface IFollowService extends IService<Follow> {

    Result follow(Long followUserId, Boolean isFollow);

    Result isfollow(Long followUserId);

    Result followCommons(Long id);
}
