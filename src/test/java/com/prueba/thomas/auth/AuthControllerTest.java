package com.prueba.thomas.auth;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.prueba.thomas.auth.dto.LoginRequest;
import com.prueba.thomas.auth.dto.TokenResponse;
import com.prueba.thomas.common.config.JwtConfig;
import com.prueba.thomas.common.config.SecurityConfig;
import com.prueba.thomas.common.exception.InvalidCredentialsException;

@WebMvcTest(AuthController.class)
@Import({ SecurityConfig.class, JwtConfig.class })
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService service;

    @Test
    void loginReturnsTheTokenWithoutRequiringAuthentication() throws Exception {
        when(service.login(new LoginRequest("ana.perez@ejemplo.com", "S3gura!2026")))
                .thenReturn(new TokenResponse("jwt-firmado", "Bearer", 3600));

        login("{\"email\": \"ana.perez@ejemplo.com\", \"password\": \"S3gura!2026\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("jwt-firmado"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(3600));
    }

    @Test
    void loginReturns401WhenTheCredentialsAreInvalid() throws Exception {
        when(service.login(any())).thenThrow(new InvalidCredentialsException("Email o contraseña incorrectos"));

        login("{\"email\": \"ana.perez@ejemplo.com\", \"password\": \"otra-clave\"}")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("Unauthorized"))
                .andExpect(jsonPath("$.detail").value("Email o contraseña incorrectos"))
                .andExpect(jsonPath("$.instance").value("/api/auth/login"));
    }

    @Test
    void loginReturns400WhenTheFieldsAreInvalid() throws Exception {
        login("{\"email\": \"no-es-un-email\", \"password\": \"\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation failed"))
                .andExpect(jsonPath("$.errors[*].field", containsInAnyOrder("email", "password")));
        verifyNoInteractions(service);
    }

    private ResultActions login(String body) throws Exception {
        return mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
