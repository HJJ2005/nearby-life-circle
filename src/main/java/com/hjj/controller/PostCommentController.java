package com.hjj.controller;


import com.hjj.dto.CommentCreateRequest;
import com.hjj.dto.Result;
import com.hjj.service.IPostCommentService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;

import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
/**
 * <p>
 *  前端控制器
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
@RestController
@RequestMapping({"/api/v1/comments", "/blog-comments"})
public class PostCommentController {

    @Resource
    private IPostCommentService commentService;

    @GetMapping("/{postId}")
    public Result listByPost(
            @PathVariable Long postId,
            @RequestParam(value = "current", defaultValue = "1") Integer current) {
        return commentService.listByPost(postId, current);
    }

    @PostMapping("/{postId}")
    public Result create(
            @PathVariable Long postId,
            @RequestBody CommentCreateRequest request) {
        return commentService.create(postId, request == null ? null : request.content());
    }

    @DeleteMapping("/item/{commentId}")
    public Result deleteOwn(@PathVariable Long commentId) {
        return commentService.deleteOwn(commentId);
    }
}
