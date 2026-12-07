package com.hjj.dto;

import java.time.LocalDateTime;

public record CommentView(
        Long id,
        Long postId,
        Long userId,
        String nickname,
        String avatar,
        String content,
        LocalDateTime createdAt) {
}
