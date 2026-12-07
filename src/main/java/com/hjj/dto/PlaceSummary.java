package com.hjj.dto;

public record PlaceSummary(
        Long id,
        String name,
        Long categoryId,
        String coverImage,
        String area,
        String address,
        Double longitude,
        Double latitude,
        Long averagePrice,
        Double score,
        String openingHours,
        Double distance) {
}
