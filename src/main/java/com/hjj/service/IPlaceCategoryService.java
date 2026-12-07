package com.hjj.service;

import com.hjj.dto.Result;
import com.hjj.entity.PlaceCategory;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
public interface IPlaceCategoryService extends IService<PlaceCategory> {

    Result queryTypeList();
}
