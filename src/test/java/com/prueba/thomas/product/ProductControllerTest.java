package com.prueba.thomas.product;

import static org.assertj.core.api.Assertions.assertThat;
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
import com.prueba.thomas.common.exception.InsufficientStockException;
import com.prueba.thomas.common.exception.ResourceNotFoundException;
import com.prueba.thomas.product.dto.ProductRequest;
import com.prueba.thomas.product.dto.ProductResponse;

@WebMvcTest(ProductController.class)
@Import({ SecurityConfig.class, JwtConfig.class })
class ProductControllerTest {

    private static final ProductResponse CAMISETA = new ProductResponse(1, "Camiseta básica",
            "100% algodón, talla M", new BigDecimal("49900.00"), 20, "https://cdn.ejemplo.com/camiseta.jpg", true);

    private static final String VALID_BODY = """
            {
              "name": "Camiseta básica",
              "description": "100% algodón, talla M",
              "price": 49900.00,
              "stock": 20,
              "imageUrl": "https://cdn.ejemplo.com/camiseta.jpg"
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductService service;

    @Test
    void searchReturns200AndPassesTheCriteria() throws Exception {
        when(service.search(eq(3), eq("camis"), isNull(), any(Pageable.class)))
                .thenReturn(new PageResponse<>(List.of(CAMISETA), 0, 20, 1, 1));

        mockMvc.perform(get("/api/products").param("id", "3").param("name", "camis")
                        .param("sort", "price,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].idProduct").value(1))
                .andExpect(jsonPath("$.content[0].active").value(true))
                .andExpect(jsonPath("$.totalElements").value(1));

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(service).search(eq(3), eq("camis"), isNull(), pageable.capture());
        assertThat(pageable.getValue().getSort().getOrderFor("price").isDescending()).isTrue();
    }

    @Test
    void searchPassesTheActiveFilterWhenSent() throws Exception {
        when(service.search(isNull(), isNull(), eq(false), any(Pageable.class)))
                .thenReturn(new PageResponse<>(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/products").param("active", "false"))
                .andExpect(status().isOk());

        verify(service).search(isNull(), isNull(), eq(false), any(Pageable.class));
    }

    @Test
    void searchReturns400WhenTheIdIsNotNumeric() throws Exception {
        mockMvc.perform(get("/api/products").param("id", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        verifyNoInteractions(service);
    }

    @Test
    void getByIdReturns200() throws Exception {
        when(service.findById(1)).thenReturn(CAMISETA);

        mockMvc.perform(get("/api/products/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Camiseta básica"))
                .andExpect(jsonPath("$.price").value(49900.00))
                .andExpect(jsonPath("$.imageUrl").value("https://cdn.ejemplo.com/camiseta.jpg"));
    }

    @Test
    void getByIdReturns404WhenTheProductDoesNotExist() throws Exception {
        when(service.findById(99)).thenThrow(new ResourceNotFoundException("El producto 99 no existe"));

        mockMvc.perform(get("/api/products/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("El producto 99 no existe"));
    }

    @Test
    void createReturns201WithLocation() throws Exception {
        when(service.create(any(ProductRequest.class))).thenReturn(CAMISETA);

        mockMvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/products/1"))
                .andExpect(jsonPath("$.idProduct").value(1));

        ArgumentCaptor<ProductRequest> request = ArgumentCaptor.forClass(ProductRequest.class);
        verify(service).create(request.capture());
        assertThat(request.getValue().active()).isNull();
        assertThat(request.getValue().price()).isEqualByComparingTo("49900.00");
    }

    @Test
    void createReturns400WhenTheNameIsBlank() throws Exception {
        assertInvalidCreate(VALID_BODY.replace("\"Camiseta básica\"", "\"  \""), "name");
    }

    @Test
    void createReturns400WhenThePriceIsNegative() throws Exception {
        assertInvalidCreate(VALID_BODY.replace("49900.00", "-1.00"), "price");
    }

    @Test
    void createReturns400WhenThePriceHasMoreThanTwoDecimals() throws Exception {
        assertInvalidCreate(VALID_BODY.replace("49900.00", "49900.999"), "price");
    }

    @Test
    void createReturns400WhenTheStockIsNegative() throws Exception {
        assertInvalidCreate(VALID_BODY.replace("\"stock\": 20", "\"stock\": -1"), "stock");
    }

    @Test
    void createReturns400WhenRequiredFieldsAreMissing() throws Exception {
        mockMvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.length()").value(3));
        verifyNoInteractions(service);
    }

    @Test
    void createReturns400WhenTheImageUrlIsInvalid() throws Exception {
        assertInvalidCreate(VALID_BODY.replace("https://cdn.ejemplo.com/camiseta.jpg", "no es una url"), "imageUrl");
    }

    @Test
    void updateReturns200AndCanReactivateTheProduct() throws Exception {
        when(service.update(eq(11), any(ProductRequest.class))).thenReturn(CAMISETA);

        mockMvc.perform(put("/api/products/11").contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY.replace("\"stock\": 20", "\"stock\": 20, \"active\": true")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));

        ArgumentCaptor<ProductRequest> request = ArgumentCaptor.forClass(ProductRequest.class);
        verify(service).update(eq(11), request.capture());
        assertThat(request.getValue().active()).isTrue();
    }

    @Test
    void updateReturns404WhenTheProductDoesNotExist() throws Exception {
        when(service.update(eq(99), any(ProductRequest.class)))
                .thenThrow(new ResourceNotFoundException("El producto 99 no existe"));

        mockMvc.perform(put("/api/products/99").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateReturns400WhenTheBodyIsInvalid() throws Exception {
        mockMvc.perform(put("/api/products/1").contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY.replace("49900.00", "-5")))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void deleteReturns204() throws Exception {
        mockMvc.perform(delete("/api/products/1"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        verify(service).delete(1);
    }

    @Test
    void deleteReturns404WhenTheProductDoesNotExist() throws Exception {
        doThrow(new ResourceNotFoundException("El producto 99 no existe")).when(service).delete(99);

        mockMvc.perform(delete("/api/products/99"))
                .andExpect(status().isNotFound());
    }

    @Test
    void adjustStockReturns200() throws Exception {
        ProductResponse adjusted = new ProductResponse(1, "Camiseta básica", "100% algodón, talla M",
                new BigDecimal("49900.00"), 17, "https://cdn.ejemplo.com/camiseta.jpg", true);
        when(service.adjustStock(1, -3)).thenReturn(adjusted);

        mockMvc.perform(patch("/api/products/1/stock").contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"quantity\": -3 }"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stock").value(17));
    }

    @Test
    void adjustStockReturns409WhenTheStockIsInsufficient() throws Exception {
        when(service.adjustStock(1, -50)).thenThrow(new InsufficientStockException(
                "El producto 1 tiene 20 unidades disponibles y se solicitó retirar 50"));

        mockMvc.perform(patch("/api/products/1/stock").contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"quantity\": -50 }"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Insufficient stock"));
    }

    @Test
    void adjustStockReturns404WhenTheProductDoesNotExist() throws Exception {
        when(service.adjustStock(99, 5)).thenThrow(new ResourceNotFoundException("El producto 99 no existe"));

        mockMvc.perform(patch("/api/products/99/stock").contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"quantity\": 5 }"))
                .andExpect(status().isNotFound());
    }

    @Test
    void adjustStockReturns400WhenTheQuantityIsMissing() throws Exception {
        mockMvc.perform(patch("/api/products/1/stock").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("quantity"));
        verifyNoInteractions(service);
    }

    private void assertInvalidCreate(String body, String field) throws Exception {
        mockMvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value(field));
        verifyNoInteractions(service);
    }
}
