package com.hjj.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("tb_post_report")
public class PostReport {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long postId;
    private Long reporterId;
    private String reason;
    private Integer status;
    private Long handledBy;
    private LocalDateTime handledAt;
    private LocalDateTime createTime;
}
