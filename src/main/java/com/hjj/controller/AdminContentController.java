package com.hjj.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hjj.dto.Result;
import com.hjj.dto.UserDTO;
import com.hjj.entity.Post;
import com.hjj.entity.PostReport;
import com.hjj.mapper.PostMapper;
import com.hjj.mapper.PostReportMapper;
import com.hjj.utils.UserHolder;
import org.springframework.web.bind.annotation.*;
import javax.servlet.http.HttpServletResponse;

import javax.annotation.Resource;
import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/v1/admin/content")
public class AdminContentController {
    @Resource
    private PostMapper postMapper;
    @Resource
    private PostReportMapper reportMapper;

    @GetMapping("/posts")
    public Result posts(@RequestParam(defaultValue = "1") Integer current,
                        @RequestParam(required = false) Integer status,
                        HttpServletResponse response) {
        if (!isAdmin(response)) return Result.fail("需要管理员权限");
        if (current == null || current < 1
                || (status != null && status != 0 && status != 2)) {
            return Result.fail("页码或状态不正确");
        }
        com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<Post> query =
                new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<Post>()
                        .orderByDesc("create_time");
        if (status != null) query.eq("status", status);
        Page<Post> page = postMapper.selectPage(new Page<>(current, 20), query);
        return Result.ok(page.getRecords(), page.getTotal());
    }

    @GetMapping("/reports")
    public Result reports(@RequestParam(defaultValue = "1") Integer current,
                          HttpServletResponse response) {
        if (!isAdmin(response)) return Result.fail("需要管理员权限");
        if (current == null || current < 1) return Result.fail("页码不正确");
        Page<PostReport> page = reportMapper.selectPage(new Page<>(current, 20),
                new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<PostReport>()
                        .orderByAsc("status").orderByDesc("id"));
        return Result.ok(page.getRecords(), page.getTotal());
    }

    @PutMapping("/reports/{reportId}/resolve")
    public Result resolve(@PathVariable Long reportId, HttpServletResponse response) {
        if (!isAdmin(response)) return Result.fail("需要管理员权限");
        PostReport report = reportMapper.selectById(reportId);
        if (report == null) return Result.fail("举报记录不存在");
        if (report.getStatus() == null || report.getStatus() != 0) {
            return Result.fail("该举报已处理");
        }
        report.setStatus(1);
        report.setHandledBy(UserHolder.getUser().getId());
        report.setHandledAt(LocalDateTime.now());
        reportMapper.updateById(report);
        return Result.ok();
    }

    @PutMapping("/posts/{postId}/status")
    public Result updatePostStatus(@PathVariable Long postId, @RequestBody StatusRequest request,
                                   HttpServletResponse response) {
        if (!isAdmin(response)) return Result.fail("需要管理员权限");
        if (request == null || (!Integer.valueOf(0).equals(request.status())
                && !Integer.valueOf(2).equals(request.status()))) {
            return Result.fail("状态仅支持 0（公开）或 2（下架）");
        }
        Post post = postMapper.selectById(postId);
        if (post == null) return Result.fail("动态不存在");
        post.setStatus(request.status());
        postMapper.updateById(post);
        return Result.ok();
    }

    private boolean isAdmin(HttpServletResponse response) {
        UserDTO user = UserHolder.getUser();
        boolean admin = user != null && "ADMIN".equals(user.getRole());
        if (!admin) response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        return admin;
    }

    public record StatusRequest(Integer status) {
    }
}
