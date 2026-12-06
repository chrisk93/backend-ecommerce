package com.prueba.thomas.user.dto;

import com.prueba.thomas.user.User;

public record UserResponse(
        Integer idUser,
        String name,
        String email,
        String phone,
        String address,
        String city) {

    public static UserResponse from(User user) {
        return new UserResponse(
                user.getIdUser(),
                user.getName(),
                user.getEmail(),
                user.getPhone(),
                user.getAddress(),
                user.getCity());
    }
}
