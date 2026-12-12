package com.prueba.thomas.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDateTime;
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
import com.prueba.thomas.common.exception.BusinessRuleException;
import com.prueba.thomas.common.exception.ConflictException;
import com.prueba.thomas.common.exception.InsufficientStockException;
import com.prueba.thomas.common.exception.ResourceNotFoundException;
import com.prueba.thomas.order.dto.OrderDetailResponse;
import com.prueba.thomas.order.dto.OrderRequest;
import com.prueba.thomas.order.dto.OrderResponse;

@WebMvcTest(OrderController.class)
@Import({ SecurityConfig.class, JwtConfig.class })
class OrderControllerTest {

    private static final OrderResponse ORDER = new OrderResponse(16, 1, "Ana Pérez",
            LocalDateTime.of(2026, 12, 5, 10, 30), OrderState.PENDING, new BigDecimal("149700.00"),
            List.of(new OrderDetailResponse(35, 3, "Camiseta básica", 2, new BigDecimal("49900.00"),
                    new BigDecimal("99800.00"))));

    private static final String VALID_BODY = """
            {
              "idUser": 1,
              "items": [
                { "idProduct": 3, "quantity": 2 },
                { "idProduct": 7, "quantity": 1 }
              ]
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OrderService service;

    // ---------------------------------------------------------------- consultar y listar

    @Test
    void listReturns200AndPassesTheFilters() throws Exception {
        when(service.findAll(eq(1), eq(OrderState.PENDING), any(Pageable.class)))
                .thenReturn(new PageResponse<>(List.of(ORDER), 0, 20, 1, 1));

        mockMvc.perform(get("/api/orders").param("idUser", "1").param("state", "PENDING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].idOrder").value(16))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void listWithoutFiltersPassesNulls() throws Exception {
        when(service.findAll(isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageResponse<>(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/orders")).andExpect(status().isOk());

        verify(service).findAll(isNull(), isNull(), any(Pageable.class));
    }

    @Test
    void listReturns400WhenTheStateFilterIsInvalid() throws Exception {
        mockMvc.perform(get("/api/orders").param("state", "FOO"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void getByIdReturns200WithAllOrderFields() throws Exception {
        when(service.findById(16)).thenReturn(ORDER);

        mockMvc.perform(get("/api/orders/16"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idOrder").value(16))
                .andExpect(jsonPath("$.idUser").value(1))
                .andExpect(jsonPath("$.userName").value("Ana Pérez"))
                .andExpect(jsonPath("$.dateOrder").value("2026-12-05T10:30:00"))
                .andExpect(jsonPath("$.state").value("PENDING"))
                .andExpect(jsonPath("$.total").value(149700.00))
                .andExpect(jsonPath("$.details[0].idDetail").value(35))
                .andExpect(jsonPath("$.details[0].productName").value("Camiseta básica"))
                .andExpect(jsonPath("$.details[0].unitPrice").value(49900.00))
                .andExpect(jsonPath("$.details[0].subtotal").value(99800.00));
    }

    @Test
    void getByIdReturns404WhenTheOrderDoesNotExist() throws Exception {
        when(service.findById(99)).thenThrow(new ResourceNotFoundException("La orden 99 no existe"));

        mockMvc.perform(get("/api/orders/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("La orden 99 no existe"));
    }

    // ---------------------------------------------------------------- crear

    @Test
    void createReturns201WithLocation() throws Exception {
        when(service.create(any(OrderRequest.class))).thenReturn(ORDER);

        mockMvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/orders/16"))
                .andExpect(jsonPath("$.state").value("PENDING"));

        ArgumentCaptor<OrderRequest> request = ArgumentCaptor.forClass(OrderRequest.class);
        verify(service).create(request.capture());
        assertThat(request.getValue().idUser()).isEqualTo(1);
        assertThat(request.getValue().items()).hasSize(2);
    }

    @Test
    void createReturns400WhenTheItemsAreEmpty() throws Exception {
        assertInvalidCreate("{ \"idUser\": 1, \"items\": [] }", "items");
    }

    @Test
    void createReturns400WhenTheItemsAreMissing() throws Exception {
        assertInvalidCreate("{ \"idUser\": 1 }", "items");
    }

    @Test
    void createReturns400WhenAQuantityIsZeroOrNegative() throws Exception {
        assertInvalidCreate(VALID_BODY.replace("\"quantity\": 2", "\"quantity\": 0"), "items[0].quantity");
        assertInvalidCreate(VALID_BODY.replace("\"quantity\": 1", "\"quantity\": -1"), "items[1].quantity");
    }

    @Test
    void createReturns400WhenAProductIdIsMissing() throws Exception {
        assertInvalidCreate("{ \"idUser\": 1, \"items\": [ { \"quantity\": 2 } ] }", "items[0].idProduct");
    }

    @Test
    void createReturns400WhenTheUserIsMissing() throws Exception {
        assertInvalidCreate(VALID_BODY.replace("\"idUser\": 1,", ""), "idUser");
    }

    @Test
    void createReturns404WhenTheUserOrAProductDoesNotExist() throws Exception {
        when(service.create(any(OrderRequest.class))).thenThrow(new ResourceNotFoundException("El producto 7 no existe"));

        mockMvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isNotFound());
    }

    @Test
    void createReturns409WhenAProductIsInactive() throws Exception {
        when(service.create(any(OrderRequest.class))).thenThrow(new ConflictException("El producto 7 no está activo"));

        mockMvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Conflict"));
    }

    @Test
    void createReturns409WhenTheStockIsInsufficient() throws Exception {
        when(service.create(any(OrderRequest.class))).thenThrow(
                new InsufficientStockException("El producto 3 tiene 1 unidades disponibles y se solicitaron 2"));

        mockMvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Insufficient stock"));
    }

    // ---------------------------------------------------------------- actualizar

    @Test
    void updateReturns200() throws Exception {
        when(service.update(eq(16), any(OrderRequest.class))).thenReturn(ORDER);

        mockMvc.perform(put("/api/orders/16").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idOrder").value(16));
    }

    @Test
    void updateReturns400WhenTheUserIsChanged() throws Exception {
        when(service.update(eq(16), any(OrderRequest.class)))
                .thenThrow(new BusinessRuleException("No se puede cambiar el usuario de la orden 16"));

        mockMvc.perform(put("/api/orders/16").contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY.replace("\"idUser\": 1", "\"idUser\": 2")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("No se puede cambiar el usuario de la orden 16"));
    }

    @Test
    void updateReturns400WhenTheBodyIsInvalid() throws Exception {
        mockMvc.perform(put("/api/orders/16").contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"idUser\": 1, \"items\": [] }"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void updateReturns404WhenTheOrderDoesNotExist() throws Exception {
        when(service.update(eq(99), any(OrderRequest.class)))
                .thenThrow(new ResourceNotFoundException("La orden 99 no existe"));

        mockMvc.perform(put("/api/orders/99").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateReturns409WhenTheOrderIsNotPending() throws Exception {
        when(service.update(eq(16), any(OrderRequest.class))).thenThrow(new ConflictException(
                "Solo se pueden modificar órdenes en estado PENDING; la orden 16 está en PAID"));

        mockMvc.perform(put("/api/orders/16").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isConflict());
    }

    // ---------------------------------------------------------------- cambiar estado

    @Test
    void changeStateReturns200() throws Exception {
        OrderResponse paid = new OrderResponse(16, 1, "Ana Pérez", ORDER.dateOrder(), OrderState.PAID,
                ORDER.total(), ORDER.details());
        when(service.changeState(16, OrderState.PAID)).thenReturn(paid);

        mockMvc.perform(patch("/api/orders/16/state").contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"state\": \"PAID\" }"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("PAID"));
    }

    @Test
    void changeStateReturns400WhenTheStateIsInvalid() throws Exception {
        mockMvc.perform(patch("/api/orders/16/state").contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"state\": \"FOO\" }"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        verifyNoInteractions(service);
    }

    @Test
    void changeStateReturns400WhenTheStateIsMissing() throws Exception {
        mockMvc.perform(patch("/api/orders/16/state").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("state")));
        verifyNoInteractions(service);
    }

    @Test
    void changeStateReturns409WhenTheTransitionIsNotAllowed() throws Exception {
        when(service.changeState(16, OrderState.CANCELLED))
                .thenThrow(new ConflictException("No se puede pasar la orden 16 de SHIPPED a CANCELLED"));

        mockMvc.perform(patch("/api/orders/16/state").contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"state\": \"CANCELLED\" }"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("No se puede pasar la orden 16 de SHIPPED a CANCELLED"));
    }

    @Test
    void changeStateReturns404WhenTheOrderDoesNotExist() throws Exception {
        when(service.changeState(99, OrderState.PAID)).thenThrow(new ResourceNotFoundException("La orden 99 no existe"));

        mockMvc.perform(patch("/api/orders/99/state").contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"state\": \"PAID\" }"))
                .andExpect(status().isNotFound());
    }

    // ---------------------------------------------------------------- eliminar

    @Test
    void deleteReturns204() throws Exception {
        mockMvc.perform(delete("/api/orders/16"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        verify(service).delete(16);
    }

    @Test
    void deleteReturns404WhenTheOrderDoesNotExist() throws Exception {
        doThrow(new ResourceNotFoundException("La orden 99 no existe")).when(service).delete(99);

        mockMvc.perform(delete("/api/orders/99")).andExpect(status().isNotFound());
    }

    @Test
    void deleteReturns409WhenTheOrderIsPaidOrShipped() throws Exception {
        doThrow(new ConflictException(
                "Solo se pueden eliminar órdenes en estado PENDING o CANCELLED; la orden 16 está en PAID"))
                .when(service).delete(16);

        mockMvc.perform(delete("/api/orders/16")).andExpect(status().isConflict());
    }

    private void assertInvalidCreate(String body, String field) throws Exception {
        mockMvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem(field)));
        verifyNoInteractions(service);
    }
}
