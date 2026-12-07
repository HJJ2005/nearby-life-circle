package com.hjj.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hjj.entity.PostLike;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface PostLikeMapper extends BaseMapper<PostLike> {
    @Select("SELECT * FROM tb_post_like WHERE post_id = #{postId} AND user_id = #{userId} LIMIT 1")
    PostLike findLike(@Param("postId") Long postId, @Param("userId") Long userId);

    @Select({
            "<script>",
            "SELECT post_id FROM tb_post_like WHERE user_id = #{userId} AND post_id IN",
            "<foreach collection='postIds' item='id' open='(' separator=',' close=')'>#{id}</foreach>",
            "</script>"
    })
    List<Long> findLikedPostIds(@Param("userId") Long userId,
                                @Param("postIds") List<Long> postIds);
}
