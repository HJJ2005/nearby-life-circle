package com.hjj.mapper;

import com.hjj.entity.Follow;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
public interface FollowMapper extends BaseMapper<Follow> {
    @Delete("DELETE FROM tb_follow WHERE user_id = #{userId} AND follow_user_id = #{followUserId}")
    int deleteFollow(@Param("userId") Long userId, @Param("followUserId") Long followUserId);

    @Select("SELECT a.follow_user_id FROM tb_follow a "
            + "INNER JOIN tb_follow b ON a.follow_user_id = b.follow_user_id "
            + "WHERE a.user_id = #{userId} AND b.user_id = #{otherUserId}")
    List<Long> selectCommonFollowIds(@Param("userId") Long userId,
                                     @Param("otherUserId") Long otherUserId);
}
