package com.hjj.controller;

import com.hjj.dto.PlaceSummary;
import com.hjj.dto.Result;
import com.hjj.entity.Place;
import com.hjj.service.IPlaceService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PlaceControllerTest {

    @Test
    void nearbyRejectsOutOfRangeCoordinates() {
        PlaceController controller = new PlaceController();
        controller.shopService = mock(IPlaceService.class);

        Result result = controller.queryNearbyPlaces(1, 181.0, 30.0, 1);

        assertFalse(result.getSuccess());
        verify(controller.shopService, never()).queryPlaceByType(1, 1, 181.0, 30.0);
    }

    @Test
    void nearbyMapsLegacyPlaceEntityToPlaceSummary() {
        PlaceController controller = new PlaceController();
        controller.shopService = mock(IPlaceService.class);
        Place shop = new Place();
        shop.setId(3L);
        shop.setName("Community Cafe");
        shop.setTypeId(2L);
        shop.setImages("/images/cafe.jpg,/images/inside.jpg");
        shop.setX(120.1);
        shop.setY(30.2);
        shop.setScore(48);
        shop.setDistance(1.25);
        when(controller.shopService.queryPlaceByType(2, 1, 120.1, 30.2))
                .thenReturn(Result.ok(List.of(shop), 1L));

        Result result = controller.queryNearbyPlaces(2, 120.1, 30.2, 1);

        assertTrue(result.getSuccess());
        PlaceSummary place = assertInstanceOf(PlaceSummary.class,
                ((List<?>) result.getData()).get(0));
        assertEquals("Community Cafe", place.name());
        assertEquals("/images/cafe.jpg", place.coverImage());
        assertEquals(4.8, place.score());
        assertEquals(1.25, place.distance());
        assertEquals(1L, result.getTotal());
    }
}
