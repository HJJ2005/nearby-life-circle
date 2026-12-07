package com.hjj.controller;


import com.hjj.dto.Result;
import com.hjj.entity.Post;
import com.hjj.service.IPostService;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;

/**
 * <p>
 * 前端控制器
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
@RestController
@RequestMapping({"/api/v1/posts", "/blog"})
public class PostController {

    @Resource
    private IPostService blogService;

/**
 * 保存探店博文的接口方法
 * @param blog 探店博文的实体数据，通过请求体传递
 * @return 返回操作结果，包含新创建的博客ID
 */
    @PostMapping
    public Result savePost(@RequestBody Post blog) {
        // 获取登录用户

        return blogService.savePost(blog);
    }

    @PutMapping({"/like/{id}", "/{id}/like"})
    public Result likePost(@PathVariable("id") Long id) {
        return blogService.setPostLike(id, true);
    }

    @DeleteMapping({"/like/{id}", "/{id}/like"})
    public Result unlikePost(@PathVariable("id") Long id) {
        return blogService.setPostLike(id, false);
    }

    @DeleteMapping("/{id}")
    public Result deleteOwnPost(@PathVariable("id") Long id) {
        return blogService.deleteOwnPost(id);
    }

    @GetMapping("/of/me")
    public Result queryMyPost(@RequestParam(value = "current", defaultValue = "1") Integer current) {
        return blogService.queryMyPosts(current);
    }

    @GetMapping("/hot")
    public Result queryHotPost(@RequestParam(value = "current", defaultValue = "1") Integer current) {

        return blogService.queryHotPost(current);
    }

   @GetMapping("{id}")
    private Result queryPostById(@PathVariable ("id") Long id){
        return blogService.queryPostById(id);
   }
    @GetMapping("/likes/{id}")
    private Result queryPostLikes(@PathVariable ("id") Long id){
        return blogService.queryPostLikes(id);
    }

    /**
     * 查询笔记当天的独立访客数（UV）
     */
    @GetMapping("/uv/{id}")
    public Result queryPostUv(@PathVariable("id") Long id) {
        return blogService.queryPostUv(id);
    }
    @GetMapping("/of/user")
    public Result queryPostByUserId(
            @RequestParam(value = "current", defaultValue = "1") Integer current,
            @RequestParam("id") Long id) {
        return blogService.queryPostsByUser(id, current);
    }
    @GetMapping("/of/follow")
    public Result queryPostFollow(@RequestParam("lasted") Long max,
    @RequestParam(value = "ofset",defaultValue = "0") Integer offset){

        return blogService.queryPostFollow(max,offset);
    }

}
