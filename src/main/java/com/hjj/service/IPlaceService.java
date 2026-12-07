package com.hjj.service;

import com.hjj.dto.Result;
import com.hjj.entity.Place;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
public interface IPlaceService extends IService<Place> {

    Result queryPlaceById(Long id);

    Result savePlace(Place place);

    Result updatePlace(Place shop);

    Result queryPlaceByType(Integer typeId, Integer current, Double x, Double y);
}
