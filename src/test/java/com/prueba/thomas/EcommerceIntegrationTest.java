package com.prueba.thomas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;

/**
 * Flujos completos contra la aplicación real (HTTP simulado con MockMvc, servicios, JPA y H2).
 *
 * <p>Usa una base en memoria propia para no compartir datos con las demás pruebas de contexto
 * completo. Los cambios se confirman de verdad, por eso cada flujo compara el stock antes y después
 * en lugar de depender de valores absolutos.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:e2e;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class EcommerceIntegrationTest {

    private static final String PASSWORD = "clave-segura-1";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void reportsRequireATokenObtainedThroughLogin() throws Exception {
        mockMvc.perform(get("/api/reports/top-products"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        String email = registerUser();
        perform(post("/api/auth/login"), credentials(email, "clave-incorrecta"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Email o contraseña incorrectos"));

        String token = login(email);
        mockMvc.perform(get("/api/reports/top-products").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5));
    }

    @Test
    void createPayAndShipAnOrderKeepsTheStockDeducted() throws Exception {
        int stockBefore = stockOf(2);

        int idOrder = createOrder(1, 2, 2);
        assertThat(stockOf(2)).isEqualTo(stockBefore - 2);

        changeState(idOrder, "PAID").andExpect(status().isOk()).andExpect(jsonPath("$.state").value("PAID"));
        changeState(idOrder, "SHIPPED").andExpect(status().isOk()).andExpect(jsonPath("$.state").value("SHIPPED"));

        mockMvc.perform(get("/api/orders/{id}", idOrder))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("SHIPPED"))
                .andExpect(jsonPath("$.total").value(259800.00)); // 2 x 129900
        assertThat(stockOf(2)).isEqualTo(stockBefore - 2);
    }

    @Test
    void cancellingAnOrderRestoresTheStock() throws Exception {
        int zapatillasBefore = stockOf(4);
        int gorraBefore = stockOf(5);

        String body = """
                { "idUser": 1, "items": [ { "idProduct": 4, "quantity": 1 }, { "idProduct": 5, "quantity": 3 } ] }
                """;
        int idOrder = JsonPath.read(perform(post("/api/orders"), body)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.idOrder");
        assertThat(stockOf(4)).isEqualTo(zapatillasBefore - 1);
        assertThat(stockOf(5)).isEqualTo(gorraBefore - 3);

        changeState(idOrder, "CANCELLED").andExpect(status().isOk()).andExpect(jsonPath("$.state").value("CANCELLED"));

        assertThat(stockOf(4)).isEqualTo(zapatillasBefore);
        assertThat(stockOf(5)).isEqualTo(gorraBefore);
    }

    @Test
    void anOrderWithInsufficientStockIsRejectedWithoutChangingAnything() throws Exception {
        int camisetaBefore = stockOf(1);
        int chaquetaBefore = stockOf(3);
        int ordersBefore = totalOrders();

        String body = """
                { "idUser": 1, "items": [ { "idProduct": 1, "quantity": 1 }, { "idProduct": 3, "quantity": %d } ] }
                """.formatted(chaquetaBefore + 1);
        perform(post("/api/orders"), body)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Insufficient stock"));

        assertThat(stockOf(1)).isEqualTo(camisetaBefore);
        assertThat(stockOf(3)).isEqualTo(chaquetaBefore);
        assertThat(totalOrders()).isEqualTo(ordersBefore);
    }

    @Test
    void aUserWithOrdersCannotBeDeleted() throws Exception {
        mockMvc.perform(delete("/api/users/1"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("El usuario 1 tiene órdenes asociadas y no se puede eliminar"));

        mockMvc.perform(get("/api/users/1")).andExpect(status().isOk());
    }

    @Test
    void aDeletedProductDisappearsFromSearchAndReportUntilItIsReactivated() throws Exception {
        assertThat(searchByName("correa")).containsExactly(9);
        assertThat(activeProductIds()).contains(9);

        mockMvc.perform(delete("/api/products/9")).andExpect(status().isNoContent());

        assertThat(searchByName("correa")).isEmpty();
        assertThat(activeProductIds()).doesNotContain(9);
        mockMvc.perform(get("/api/products/9")).andExpect(jsonPath("$.active").value(false));

        String body = """
                { "name": "Correa de cuero", "description": "Correa de cuero genuino con hebilla metálica",
                  "price": 69900.00, "stock": %d, "active": true }
                """.formatted(stockOf(9));
        perform(put("/api/products/9"), body)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));

        assertThat(searchByName("correa")).containsExactly(9);
        assertThat(activeProductIds()).contains(9);
    }

    @Test
    void changingTheUserOfAnOrderIsRejectedWithoutChangingAnything() throws Exception {
        int idOtherUser = JsonPath.read(perform(post("/api/users"), """
                { "name": "Bruno Díaz", "email": "bruno.diaz@ejemplo.com", "password": "clave-segura-1" }
                """).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.idUser");
        int idOrder = createOrder(1, 8, 1);
        int bermudaAfterCreate = stockOf(8);

        perform(put("/api/orders/{id}", idOrder), """
                { "idUser": %d, "items": [ { "idProduct": 8, "quantity": 3 } ] }
                """.formatted(idOtherUser))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("No se puede cambiar el usuario de la orden " + idOrder));

        mockMvc.perform(get("/api/orders/{id}", idOrder))
                .andExpect(jsonPath("$.idUser").value(1))
                .andExpect(jsonPath("$.details[0].quantity").value(1));
        assertThat(stockOf(8)).isEqualTo(bermudaAfterCreate);
    }

    // ---------------------------------------------------------------- utilidades

    private int createOrder(int idUser, int idProduct, int quantity) throws Exception {
        String body = """
                { "idUser": %d, "items": [ { "idProduct": %d, "quantity": %d } ] }
                """.formatted(idUser, idProduct, quantity);
        String response = perform(post("/api/orders"), body)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.state").value("PENDING"))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.idOrder");
    }

    private ResultActions changeState(int idOrder, String state) throws Exception {
        return perform(patch("/api/orders/{id}/state", idOrder), "{ \"state\": \"" + state + "\" }");
    }

    private ResultActions perform(MockHttpServletRequestBuilder request, String body) throws Exception {
        return mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private int stockOf(int idProduct) throws Exception {
        return JsonPath.read(mockMvc.perform(get("/api/products/{id}", idProduct))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.stock");
    }

    private int totalOrders() throws Exception {
        return JsonPath.read(mockMvc.perform(get("/api/orders"))
                .andReturn().getResponse().getContentAsString(), "$.totalElements");
    }

    private List<Integer> searchByName(String name) throws Exception {
        return JsonPath.read(mockMvc.perform(get("/api/products").param("name", name))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.content[*].idProduct");
    }

    private List<Integer> activeProductIds() throws Exception {
        String token = login(registerUser());
        return JsonPath.read(mockMvc.perform(get("/api/reports/active-products")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$[*].idProduct");
    }

    /** Registra un usuario con email único y contraseña {@link #PASSWORD}; devuelve su email. */
    private String registerUser() throws Exception {
        String email = "reportes-" + UUID.randomUUID() + "@ejemplo.com";
        perform(post("/api/users"), """
                { "name": "Usuario de reportes", "email": "%s", "password": "%s" }
                """.formatted(email, PASSWORD)).andExpect(status().isCreated());
        return email;
    }

    private String login(String email) throws Exception {
        return JsonPath.read(perform(post("/api/auth/login"), credentials(email, PASSWORD))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.accessToken");
    }

    private static String credentials(String email, String password) {
        return "{ \"email\": \"%s\", \"password\": \"%s\" }".formatted(email, password);
    }
}
