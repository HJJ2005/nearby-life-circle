package com.hjj.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hjj.entity.FeedOutbox;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface FeedOutboxMapper extends BaseMapper<FeedOutbox> {
    @Select("SELECT * FROM tb_feed_outbox WHERE status = 0 AND next_retry_time <= NOW() ORDER BY id LIMIT 100")
    List<FeedOutbox> selectPending();

    @Update("UPDATE tb_feed_outbox SET status = 1, last_error = NULL, update_time = NOW() WHERE id = #{id} AND status = 0")
    int markPublished(@Param("id") Long id);

    @Update("UPDATE tb_feed_outbox SET retry_count = retry_count + 1, next_retry_time = #{nextRetryTime}, last_error = #{error}, update_time = NOW() WHERE id = #{id} AND status = 0")
    int markFailed(@Param("id") Long id,
                   @Param("nextRetryTime") LocalDateTime nextRetryTime,
                   @Param("error") String error);
}
