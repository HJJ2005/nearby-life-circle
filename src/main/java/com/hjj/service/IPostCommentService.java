package com.hjj.service;

import com.hjj.dto.Result;
import com.hjj.entity.PostComment;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
public interface IPostCommentService extends IService<PostComment> {

    Result listByPost(Long postId, Integer current);

    Result create(Long postId, String content);

    Result deleteOwn(Long commentId);
}
