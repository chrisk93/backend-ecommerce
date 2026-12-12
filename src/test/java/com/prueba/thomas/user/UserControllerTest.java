package com.prueba.thomas.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.prueba.thomas.common.config.JwtConfig;
import com.prueba.thomas.common.config.SecurityConfig;
import com.prueba.thomas.common.dto.PageResponse;
import com.prueba.thomas.common.exception.ConflictException;
import com.prueba.thomas.common.exception.ResourceNotFoundException;
import com.prueba.thomas.user.dto.UserRequest;
import com.prueba.thomas.user.dto.UserResponse;

@WebMvcTest(UserController.class)
@Import({ SecurityConfig.class, JwtConfig.class })
class UserControllerTest {

    private static final UserResponse ANA = new UserResponse(
            1, "Ana Pérez", "ana.perez@ejemplo.com", "+57 300 123 4567", "Calle 10 # 20-30, apto 501", "Bogotá");

    private static final String VALID_BODY = """
            {
              "name": "Ana Pérez",
              "email": "ana.perez@ejemplo.com",
              "password": "S3gura!2026",
              "phone": "+57 300 123 4567",
              "address": "Calle 10 # 20-30, apto 501",
              "city": "Bogotá"
            }
            """;

    private static final String BODY_WITHOUT_PASSWORD = """
            { "name": "Ana Pérez", "email": "ana.perez@ejemplo.com", "city": "Bogotá" }
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService service;

    @Test
    void listReturns200WithAPage() throws Exception {
        when(service.findAll(any(Pageable.class))).thenReturn(new PageResponse<>(List.of(ANA), 1, 5, 6, 2));

        mockMvc.perform(get("/api/users").param("page", "1").param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].idUser").value(1))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(5))
                .andExpect(jsonPath("$.totalElements").value(6))
                .andExpect(jsonPath("$.totalPages").value(2));

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(service).findAll(pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isEqualTo(1);
        assertThat(pageable.getValue().getPageSize()).isEqualTo(5);
    }

    @Test
    void getByIdReturns200WithoutPassword() throws Exception {
        when(service.findById(1)).thenReturn(ANA);

        mockMvc.perform(get("/api/users/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idUser").value(1))
                .andExpect(jsonPath("$.name").value("Ana Pérez"))
                .andExpect(jsonPath("$.email").value("ana.perez@ejemplo.com"))
                .andExpect(jsonPath("$.city").value("Bogotá"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void getByIdReturns404WhenTheUserDoesNotExist() throws Exception {
        when(service.findById(99)).thenThrow(new ResourceNotFoundException("El usuario 99 no existe"));

        mockMvc.perform(get("/api/users/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("El usuario 99 no existe"));
    }

    @Test
    void getByIdReturns400WhenTheIdIsNotNumeric() throws Exception {
        mockMvc.perform(get("/api/users/abc"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void createReturns201WithLocationAndWithoutPassword() throws Exception {
        when(service.create(any(UserRequest.class))).thenReturn(ANA);

        mockMvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/users/1"))
                .andExpect(jsonPath("$.idUser").value(1))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(content().string(not(containsString("S3gura!2026"))));
    }

    @Test
    void createReturns409WhenTheEmailIsAlreadyRegistered() throws Exception {
        when(service.create(any(UserRequest.class)))
                .thenThrow(new ConflictException("El email ana.perez@ejemplo.com ya está registrado"));

        mockMvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Conflict"));
    }

    @Test
    void createReturns400WhenRequiredFieldsAreBlank() throws Exception {
        mockMvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"name\": \"\", \"email\": \"\", \"password\": \"\" }"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("name")))
                .andExpect(jsonPath("$.errors[*].field", hasItem("email")))
                .andExpect(jsonPath("$.errors[*].field", hasItem("password")));
        verifyNoInteractions(service);
    }

    @Test
    void createReturns400WhenTheEmailIsMalformed() throws Exception {
        mockMvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY.replace("ana.perez@ejemplo.com", "no-es-un-email")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("email"));
        verifyNoInteractions(service);
    }

    @Test
    void createReturns400WhenThePasswordIsShorterThan8Characters() throws Exception {
        mockMvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY.replace("S3gura!2026", "corta1")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("password"));
        verifyNoInteractions(service);
    }

    @Test
    void createReturns400WhenThePasswordIsMissing() throws Exception {
        mockMvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON).content(BODY_WITHOUT_PASSWORD))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("password"));
        verifyNoInteractions(service);
    }

    @Test
    void updateReturns200WithoutRequiringThePassword() throws Exception {
        when(service.update(eq(1), any(UserRequest.class))).thenReturn(ANA);

        mockMvc.perform(put("/api/users/1").contentType(MediaType.APPLICATION_JSON).content(BODY_WITHOUT_PASSWORD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idUser").value(1))
                .andExpect(jsonPath("$.password").doesNotExist());

        ArgumentCaptor<UserRequest> request = ArgumentCaptor.forClass(UserRequest.class);
        verify(service).update(eq(1), request.capture());
        assertThat(request.getValue().password()).isNull();
    }

    @Test
    void updateReturns200WhenOnlyOneFieldIsSent() throws Exception {
        when(service.update(eq(1), any(UserRequest.class))).thenReturn(ANA);

        mockMvc.perform(put("/api/users/1").contentType(MediaType.APPLICATION_JSON).content("{ \"city\": \"Cali\" }"))
                .andExpect(status().isOk());

        ArgumentCaptor<UserRequest> request = ArgumentCaptor.forClass(UserRequest.class);
        verify(service).update(eq(1), request.capture());
        assertThat(request.getValue().city()).isEqualTo("Cali");
        assertThat(request.getValue().name()).isNull();
        assertThat(request.getValue().email()).isNull();
        assertThat(request.getValue().password()).isNull();
    }

    @Test
    void updateReturns200WithAnEmptyBody() throws Exception {
        when(service.update(eq(1), any(UserRequest.class))).thenReturn(ANA);

        mockMvc.perform(put("/api/users/1").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk());
    }

    @Test
    void updateReturns400WhenASentNameOrEmailIsBlank() throws Exception {
        mockMvc.perform(put("/api/users/1").contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"name\": \"  \", \"email\": \"\" }"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("name")))
                .andExpect(jsonPath("$.errors[*].field", hasItem("email")));
        verifyNoInteractions(service);
    }

    @Test
    void updateReturns400WhenASentEmailIsMalformed() throws Exception {
        mockMvc.perform(put("/api/users/1").contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"email\": \"no-es-un-email\" }"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("email"));
        verifyNoInteractions(service);
    }

    @Test
    void updateReturns400WhenASentPasswordIsTooShort() throws Exception {
        mockMvc.perform(put("/api/users/1").contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY.replace("S3gura!2026", "corta1")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("password"));
        verifyNoInteractions(service);
    }

    @Test
    void updateReturns404WhenTheUserDoesNotExist() throws Exception {
        when(service.update(eq(99), any(UserRequest.class)))
                .thenThrow(new ResourceNotFoundException("El usuario 99 no existe"));

        mockMvc.perform(put("/api/users/99").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateReturns409WhenTheEmailBelongsToAnotherUser() throws Exception {
        when(service.update(eq(1), any(UserRequest.class)))
                .thenThrow(new ConflictException("El email ana.perez@ejemplo.com ya está registrado"));

        mockMvc.perform(put("/api/users/1").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isConflict());
    }

    @Test
    void deleteReturns204() throws Exception {
        mockMvc.perform(delete("/api/users/1"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        verify(service).delete(1);
    }

    @Test
    void deleteReturns404WhenTheUserDoesNotExist() throws Exception {
        doThrow(new ResourceNotFoundException("El usuario 99 no existe")).when(service).delete(99);

        mockMvc.perform(delete("/api/users/99"))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteReturns409WhenTheUserHasOrders() throws Exception {
        doThrow(new ConflictException("El usuario 1 tiene órdenes asociadas y no se puede eliminar"))
                .when(service).delete(1);

        mockMvc.perform(delete("/api/users/1"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("El usuario 1 tiene órdenes asociadas y no se puede eliminar"));
    }
}
