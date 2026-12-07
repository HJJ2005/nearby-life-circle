package com.hjj.service.impl;

import cn.hutool.json.JSONUtil;
import com.hjj.dto.Result;
import com.hjj.entity.PlaceCategory;
import com.hjj.mapper.PlaceCategoryMapper;
import com.hjj.service.IPlaceCategoryService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
@Service
public class PlaceCategoryServiceImpl extends ServiceImpl<PlaceCategoryMapper, PlaceCategory> implements IPlaceCategoryService {
@Resource
private StringRedisTemplate stringRedisTemplate;
    @Override
    public Result queryTypeList() {
        String shoptypeJson = stringRedisTemplate.opsForValue().get("cache:shop:type");
        if (shoptypeJson != null){
            List<PlaceCategory> typeList = JSONUtil.toList(shoptypeJson, PlaceCategory.class);
            return Result.ok(typeList);
        }
        List<PlaceCategory> typeList = query().orderByAsc("sort").list();
        if (typeList == null || typeList.isEmpty()) {
            return Result.fail("店铺类型不存在");
        }
        stringRedisTemplate.opsForValue().set("cache:shop:type", JSONUtil.toJsonStr(typeList), 30L, TimeUnit.MINUTES);
        return Result.ok(typeList);
    }
}
