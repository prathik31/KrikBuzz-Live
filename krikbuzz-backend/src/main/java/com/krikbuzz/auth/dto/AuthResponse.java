package com.krikbuzz.auth.dto;

import com.krikbuzz.auth.entity.Role;

public record AuthResponse(String token, String name, String email, Role role) {
}
