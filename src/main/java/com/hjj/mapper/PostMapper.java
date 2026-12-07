package com.hjj.mapper;

import com.hjj.entity.Post;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
public interface PostMapper extends BaseMapper<Post> {
    @Select("SELECT * FROM tb_post WHERE id = #{id} FOR UPDATE")
    Post lockById(@Param("id") Long id);
}
