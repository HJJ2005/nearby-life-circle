package com.hjj.controller;


import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hjj.dto.PlaceSummary;
import com.hjj.dto.Result;
import com.hjj.entity.Place;
import com.hjj.service.IPlaceService;
import com.hjj.utils.SystemConstants;
import com.hjj.utils.UserHolder;
import org.springframework.web.bind.annotation.*;
import javax.servlet.http.HttpServletResponse;

import javax.annotation.Resource;
import java.util.Collections;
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
@RequestMapping({"/api/v1/places", "/shop"})
public class PlaceController {

    @Resource
    public IPlaceService shopService;

    /**
     * 根据id查询商铺信息
     * @param id 商铺id
     * @return 商铺详情数据
     */
    @GetMapping("/{id}")
    public Result queryPlaceById(@PathVariable("id") Long id) {
        return shopService.queryPlaceById(id);
    }

    /**
     * 新增商铺信息
     * @param shop 商铺数据
     * @return 商铺id
     */
    @PostMapping
    public Result savePlace(@RequestBody Place shop, HttpServletResponse response) {
        if (!requireAdmin(response)) return Result.fail("需要管理员权限");
        Result result = shopService.savePlace(shop);
        if (!Boolean.TRUE.equals(result.getSuccess())) return result;
        // 返回店铺id
        return result;
    }

    /**
     * 更新商铺信息
     * @param shop 商铺数据
     * @return 无
     */
    @PutMapping
    public Result updatePlace(@RequestBody Place shop, HttpServletResponse response) {
        if (!requireAdmin(response)) return Result.fail("需要管理员权限");
        // 写入数据库

        return shopService.updatePlace(shop);
    }

    private boolean requireAdmin(HttpServletResponse response) {
        boolean admin = UserHolder.getUser() != null
                && "ADMIN".equals(UserHolder.getUser().getRole());
        if (!admin) response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        return admin;
    }

    /**
     * 根据商铺类型分页查询商铺信息
     * @param typeId 商铺类型
     * @param current 页码
     * @return 商铺列表
     */
    @GetMapping("/of/type")
    public Result queryPlaceByType(
            @RequestParam("typeId") Integer typeId,
            @RequestParam(value = "current", defaultValue = "1") Integer current,
            @RequestParam(value = "x",required = false)Double x,
            @RequestParam(value = "y", required = false)Double y
    ) {
        // 根据类型分页查询

        return shopService.queryPlaceByType(typeId, current, x, y);
    }

    @GetMapping("/nearby")
    public Result queryNearbyPlaces(
            @RequestParam("categoryId") Integer categoryId,
            @RequestParam("longitude") Double longitude,
            @RequestParam("latitude") Double latitude,
            @RequestParam(value = "current", defaultValue = "1") Integer current) {
        if (categoryId == null || categoryId < 1
                || longitude == null || !Double.isFinite(longitude) || longitude < -180 || longitude > 180
                || latitude == null || !Double.isFinite(latitude) || latitude < -90 || latitude > 90
                || current == null || current < 1 || current > 1000) {
            return Result.fail("分类、坐标或页码不正确");
        }

        Result result = shopService.queryPlaceByType(categoryId, current, longitude, latitude);
        if (!Boolean.TRUE.equals(result.getSuccess())) {
            return result;
        }
        if (!(result.getData() instanceof List<?>)) {
            return Result.ok(Collections.emptyList(), 0L);
        }

        List<PlaceSummary> places = ((List<?>) result.getData()).stream()
                .filter(Place.class::isInstance)
                .map(Place.class::cast)
                .map(this::toPlaceSummary)
                .toList();
        return Result.ok(places, result.getTotal());
    }

    private PlaceSummary toPlaceSummary(Place shop) {
        String coverImage = shop.getImages() == null ? null : shop.getImages().split(",", 2)[0].trim();
        Double score = shop.getScore() == null ? null : shop.getScore() / 10.0;
        return new PlaceSummary(
                shop.getId(),
                shop.getName(),
                shop.getTypeId(),
                coverImage,
                shop.getArea(),
                shop.getAddress(),
                shop.getX(),
                shop.getY(),
                shop.getAvgPrice(),
                score,
                shop.getOpenHours(),
                shop.getDistance());
    }

    /**
     * 根据商铺名称关键字分页查询商铺信息
     * @param name 商铺名称关键字
     * @param current 页码
     * @return 商铺列表
     */
    @GetMapping("/of/name")
    public Result queryPlaceByName(
            @RequestParam(value = "name", required = false) String name,
            @RequestParam(value = "current", defaultValue = "1") Integer current
    ) {
        // 根据类型分页查询
        Page<Place> page = shopService.query()
                .like(StrUtil.isNotBlank(name), "name", name)
                .page(new Page<>(current, SystemConstants.MAX_PAGE_SIZE));
        // 返回数据
        return Result.ok(page.getRecords());
    }
}
