package com.hjj.controller;


import com.hjj.dto.Result;
import com.hjj.entity.PlaceCategory;
import com.hjj.service.IPlaceCategoryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.util.List;

/**
 * <p>
 * 前端控制器
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
@RestController
@RequestMapping({"/api/v1/place-categories", "/shop-type"})
public class PlaceCategoryController {
    @Resource
    private IPlaceCategoryService typeService;

    @GetMapping("list")
    public Result queryTypeList() {

        return typeService.queryTypeList();
    }
}
