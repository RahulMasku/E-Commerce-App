package com.ecommerce.delivery.api.dto;

import java.util.List;

public record ServiceabilityResponse(
        boolean serviceable,
        String postalCode,
        String country,
        String zoneCode,
        List<AvailableMethodDto> availableMethods
) {
    public record AvailableMethodDto(
            String code,
            String displayName,
            int estimatedMinDays,
            int estimatedMaxDays
    ) {
    }
}
