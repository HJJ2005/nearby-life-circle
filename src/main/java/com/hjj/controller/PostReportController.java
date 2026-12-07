package com.hjj.controller;

import com.hjj.dto.Result;
import com.hjj.entity.PostReport;
import com.hjj.entity.Post;
import com.hjj.mapper.PostMapper;
import com.hjj.mapper.PostReportMapper;
import com.hjj.utils.UserHolder;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/v1/posts/{postId}/reports")
public class PostReportController {
    @Resource
    private PostMapper postMapper;
    @Resource
    private PostReportMapper reportMapper;

    @PostMapping
    public Result report(@PathVariable Long postId, @RequestBody ReportRequest request) {
        if (request == null || request.reason() == null
                || request.reason().trim().isEmpty() || request.reason().trim().length() > 300) {
            return Result.fail("举报原因需为 1 到 300 个字符");
        }
        Post post = postMapper.selectById(postId);
        if (post == null) {
            return Result.fail("动态不存在");
        }
        if (post.getUserId().equals(UserHolder.getUser().getId())) {
            return Result.fail("不能举报自己的动态");
        }

        PostReport report = new PostReport();
        report.setPostId(postId);
        report.setReporterId(UserHolder.getUser().getId());
        report.setReason(request.reason().trim());
        report.setStatus(0);
        report.setCreateTime(LocalDateTime.now());
        reportMapper.insert(report);
        return Result.ok(report.getId());
    }

    public record ReportRequest(String reason) {
    }
}
