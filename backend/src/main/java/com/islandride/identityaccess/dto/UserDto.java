package com.islandride.identityaccess.dto;

import java.util.List;

public record UserDto(
        String publicId,
        String email,
        String firstName,
        String lastName,
        String phone,
        String status,
        List<String> roles,
        Long businessId,
        String partnerVerificationStatus
) {
    public UserDto(String publicId, String email, String firstName, String lastName, String phone, String status, List<String> roles, Long businessId) {
        this(publicId, email, firstName, lastName, phone, status, roles, businessId, null);
    }
}

