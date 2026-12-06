package com.prueba.thomas.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import com.prueba.thomas.common.dto.PageResponse;
import com.prueba.thomas.common.exception.InsufficientStockException;
import com.prueba.thomas.common.exception.ResourceNotFoundException;
import com.prueba.thomas.product.dto.ProductRequest;
import com.prueba.thomas.product.dto.ProductResponse;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository repository;

    @InjectMocks
    private ProductService service;

    @Test
    void createWithoutActiveCreatesAnActiveProduct() {
        when(repository.save(any(Product.class))).thenAnswer(invocation -> withId(invocation.getArgument(0), 13));

        ProductResponse response = service.create(request(null));

        ArgumentCaptor<Product> saved = ArgumentCaptor.forClass(Product.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().isActive()).isTrue();
        assertThat(saved.getValue().getName()).isEqualTo("Camiseta básica");
        assertThat(saved.getValue().getPrice()).isEqualByComparingTo("49900.00");
        assertThat(saved.getValue().getStock()).isEqualTo(20);
        assertThat(response.idProduct()).isEqualTo(13);
        assertThat(response.active()).isTrue();
    }

    @Test
    void createRespectsAnExplicitInactiveState() {
        when(repository.save(any(Product.class))).thenAnswer(invocation -> withId(invocation.getArgument(0), 13));

        ProductResponse response = service.create(request(false));

        assertThat(response.active()).isFalse();
    }

    @Test
    void findByIdReturnsTheProduct() {
        when(repository.findById(1)).thenReturn(Optional.of(storedProduct(true, 40)));

        assertThat(service.findById(1).name()).isEqualTo("Camiseta básica");
    }

    @Test
    void findByIdFailsWhenTheProductDoesNotExist() {
        when(repository.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findById(99))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    void updateChangesTheFieldsAndKeepsActiveWhenItIsNotSent() {
        Product product = storedProduct(false, 40);
        when(repository.findById(1)).thenReturn(Optional.of(product));

        ProductResponse response = service.update(1, new ProductRequest(
                "Camiseta premium", "Nueva descripción", new BigDecimal("59900.00"), 15,
                "https://cdn.ejemplo.com/products/premium.jpg", null));

        assertThat(product.getName()).isEqualTo("Camiseta premium");
        assertThat(product.getDescription()).isEqualTo("Nueva descripción");
        assertThat(product.getPrice()).isEqualByComparingTo("59900.00");
        assertThat(product.getStock()).isEqualTo(15);
        assertThat(product.getImageUrl()).isEqualTo("https://cdn.ejemplo.com/products/premium.jpg");
        assertThat(product.isActive()).isFalse();
        assertThat(response.active()).isFalse();
    }

    @Test
    void updateWithActiveTrueReactivatesTheProduct() {
        Product product = storedProduct(false, 40);
        when(repository.findById(1)).thenReturn(Optional.of(product));

        service.update(1, request(true));

        assertThat(product.isActive()).isTrue();
    }

    @Test
    void updateWithActiveFalseDeactivatesTheProduct() {
        Product product = storedProduct(true, 40);
        when(repository.findById(1)).thenReturn(Optional.of(product));

        service.update(1, request(false));

        assertThat(product.isActive()).isFalse();
    }

    @Test
    void updateFailsWhenTheProductDoesNotExist() {
        when(repository.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(99, request(null))).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deleteOnlyDeactivatesTheProduct() {
        Product product = storedProduct(true, 40);
        when(repository.findById(1)).thenReturn(Optional.of(product));

        service.delete(1);

        assertThat(product.isActive()).isFalse();
        verify(repository, never()).delete(any(Product.class));
        verify(repository, never()).deleteById(any());
    }

    @Test
    void deleteFailsWhenTheProductDoesNotExist() {
        when(repository.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(99)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void adjustStockAddsAPositiveQuantity() {
        Product product = storedProduct(true, 40);
        when(repository.findAllByIdProductIn(List.of(1))).thenReturn(List.of(product));

        ProductResponse response = service.adjustStock(1, 5);

        assertThat(product.getStock()).isEqualTo(45);
        assertThat(response.stock()).isEqualTo(45);
    }

    @Test
    void adjustStockSubtractsANegativeQuantity() {
        Product product = storedProduct(true, 40);
        when(repository.findAllByIdProductIn(List.of(1))).thenReturn(List.of(product));

        service.adjustStock(1, -3);

        assertThat(product.getStock()).isEqualTo(37);
    }

    @Test
    void adjustStockAllowsReachingZero() {
        Product product = storedProduct(true, 3);
        when(repository.findAllByIdProductIn(List.of(1))).thenReturn(List.of(product));

        service.adjustStock(1, -3);

        assertThat(product.getStock()).isZero();
    }

    @Test
    void adjustStockRejectsLeavingTheStockNegative() {
        Product product = storedProduct(true, 1);
        when(repository.findAllByIdProductIn(List.of(1))).thenReturn(List.of(product));

        assertThatThrownBy(() -> service.adjustStock(1, -2))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessage("El producto 1 tiene 1 unidades disponibles y se solicitó retirar 2");
        assertThat(product.getStock()).isEqualTo(1);
    }

    @Test
    void adjustStockFailsWhenTheProductDoesNotExist() {
        when(repository.findAllByIdProductIn(List.of(99))).thenReturn(List.of());

        assertThatThrownBy(() -> service.adjustStock(99, 5)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @SuppressWarnings("unchecked")
    void searchMapsTheResultPage() {
        Pageable pageable = PageRequest.of(0, 20);
        when(repository.findAll(any(Specification.class), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(storedProduct(true, 40)), pageable, 1));

        PageResponse<ProductResponse> page = service.search(null, "camis", null, pageable);

        assertThat(page.content()).extracting(ProductResponse::name).containsExactly("Camiseta básica");
        assertThat(page.totalElements()).isEqualTo(1);
    }

    @Test
    @SuppressWarnings("unchecked")
    void searchLimitsThePageSizeTo100AndKeepsPageAndSort() {
        Pageable requested = PageRequest.of(2, 500, Sort.by("price"));
        when(repository.findAll(any(Specification.class), any(Pageable.class)))
                .thenAnswer(invocation -> new PageImpl<Product>(List.of(), invocation.getArgument(1), 0));

        service.search(null, null, null, requested);

        ArgumentCaptor<Pageable> used = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findAll(any(Specification.class), used.capture());
        assertThat(used.getValue().getPageSize()).isEqualTo(100);
        assertThat(used.getValue().getPageNumber()).isEqualTo(2);
        assertThat(used.getValue().getSort()).isEqualTo(Sort.by("price"));
    }

    private static ProductRequest request(Boolean active) {
        return new ProductRequest("Camiseta básica", "100% algodón, talla M", new BigDecimal("49900.00"), 20,
                "https://cdn.ejemplo.com/camiseta.jpg", active);
    }

    private static Product storedProduct(boolean active, int stock) {
        Product product = new Product();
        product.setIdProduct(1);
        product.setName("Camiseta básica");
        product.setDescription("100% algodón, talla M");
        product.setPrice(new BigDecimal("49900.00"));
        product.setStock(stock);
        product.setImageUrl("https://cdn.ejemplo.com/camiseta.jpg");
        product.setActive(active);
        return product;
    }

    private static Product withId(Product product, int id) {
        product.setIdProduct(id);
        return product;
    }
}
