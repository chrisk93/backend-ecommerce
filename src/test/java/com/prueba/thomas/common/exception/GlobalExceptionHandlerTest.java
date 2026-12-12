package com.prueba.thomas.common.exception;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.prueba.thomas.common.config.JwtConfig;
import com.prueba.thomas.common.config.SecurityConfig;

@WebMvcTest(controllers = ThrowingTestController.class)
@Import({ ThrowingTestController.class, SecurityConfig.class, JwtConfig.class })
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void resourceNotFoundReturns404() throws Exception {
        assertProblem(mockMvc.perform(get("/test/not-found")),
                404, "Resource not found", "Producto 99 no existe", "/test/not-found");
    }

    @Test
    void businessRuleReturns400() throws Exception {
        assertProblem(mockMvc.perform(get("/test/business-rule")),
                400, "Business rule violation", "La orden debe tener al menos un ítem", "/test/business-rule");
    }

    @Test
    void conflictReturns409() throws Exception {
        assertProblem(mockMvc.perform(get("/test/conflict")),
                409, "Conflict", "El email ya está registrado", "/test/conflict");
    }

    @Test
    void invalidCredentialsReturns401() throws Exception {
        assertProblem(mockMvc.perform(get("/test/invalid-credentials")),
                401, "Unauthorized", "Email o contraseña incorrectos", "/test/invalid-credentials");
    }

    @Test
    void insufficientStockReturns409() throws Exception {
        assertProblem(mockMvc.perform(get("/test/insufficient-stock")),
                409, "Insufficient stock", "El producto 3 tiene 1 unidad disponible y se solicitaron 2",
                "/test/insufficient-stock");
    }

    @Test
    void dataIntegrityViolationReturns409WithoutExposingSql() throws Exception {
        assertProblem(mockMvc.perform(get("/test/data-integrity")),
                409, "Data integrity violation", "La operación viola una restricción de integridad de los datos",
                "/test/data-integrity")
                .andExpect(content().string(not(containsString("CONSTRAINT_SECRET"))));
    }

    @Test
    void unexpectedExceptionReturns500WithoutExposingDetails() throws Exception {
        assertProblem(mockMvc.perform(get("/test/unexpected")),
                500, "Internal server error", "Ocurrió un error inesperado", "/test/unexpected")
                .andExpect(content().string(not(containsString("internal-secret"))))
                .andExpect(content().string(not(containsString("ThrowingTestController"))))
                .andExpect(jsonPath("$.trace").doesNotExist());
    }

    @Test
    void invalidBodyReturns400WithErrorsPerField() throws Exception {
        ResultActions result = mockMvc.perform(post("/test/validation")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\": \"\", \"stock\": -1}"));

        assertProblem(result, 400, "Validation failed", "La solicitud tiene campos inválidos", "/test/validation")
                .andExpect(jsonPath("$.errors.length()").value(2))
                .andExpect(jsonPath("$.errors[*].field", containsInAnyOrder("name", "stock")))
                .andExpect(jsonPath("$.errors[*].message").isNotEmpty());
    }

    @Test
    void invalidParameterTypeReturns400() throws Exception {
        mockMvc.perform(get("/test/type-mismatch").param("id", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").exists())
                .andExpect(jsonPath("$.detail").exists())
                .andExpect(jsonPath("$.instance").value("/test/type-mismatch"));
    }

    @Test
    void malformedJsonReturns400InsteadOf500() throws Exception {
        mockMvc.perform(post("/test/validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ not json"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400));
    }

    private ResultActions assertProblem(ResultActions result, int status, String title, String detail,
            String instance) throws Exception {
        return result
                .andExpect(status().is(status))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("about:blank"))
                .andExpect(jsonPath("$.title").value(title))
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.detail").value(detail))
                .andExpect(jsonPath("$.instance").value(instance));
    }
}
