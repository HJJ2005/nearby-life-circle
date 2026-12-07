package com.hjj.controller;


import com.hjj.dto.Result;
import com.hjj.service.IFollowService;
import org.springframework.web.bind.annotation.*;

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
@RequestMapping({"/api/v1/follows", "/follow"})
public class FollowController {
    @Resource
    private IFollowService followService;
@PutMapping("/{id}/{isFollow}")
    public Result follow(@PathVariable("id") Long followUserId,@PathVariable("isFollow") Boolean isFollow){
    return followService.follow(followUserId,isFollow);
}
@GetMapping("/or/not/{id}")
    public Result isFollow(@PathVariable("id") Long followUserId){
    return followService.isfollow(followUserId);
}
@GetMapping("/common/{id}")
    public Result followCommons(@PathVariable("id") Long id){
    return followService.followCommons(id);
}
}
