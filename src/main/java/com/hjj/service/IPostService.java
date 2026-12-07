package com.hjj.service;

import com.hjj.dto.Result;
import com.hjj.entity.Post;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
public interface IPostService extends IService<Post> {

    Result setPostLike(Long id, boolean liked);

    Result queryMyPosts(Integer current);

    Result queryPostsByUser(Long userId, Integer current);

    Result deleteOwnPost(Long postId);


    Result queryPostById(Long id);

    Result queryHotPost(Integer current);

    Result queryPostLikes(Long id);

    Result queryPostUv(Long id);

    Result savePost(Post blog);

    Result queryPostFollow(Long max, Integer offset);
}
