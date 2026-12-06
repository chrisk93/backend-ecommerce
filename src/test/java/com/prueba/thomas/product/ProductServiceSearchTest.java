package com.prueba.thomas.product;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;

import com.prueba.thomas.common.dto.PageResponse;
import com.prueba.thomas.product.dto.ProductResponse;

@DataJpaTest
@Import(ProductService.class)
class ProductServiceSearchTest {

    @Autowired
    private ProductService service;

    @Test
    void withoutActiveReturnsOnlyActiveProducts() {
        PageResponse<ProductResponse> page = service.search(null, null, null, PageRequest.of(0, 20));

        assertThat(page.totalElements()).isEqualTo(10);
        assertThat(page.content()).allMatch(ProductResponse::active);
    }

    @Test
    void activeFalseReturnsInactiveProducts() {
        PageResponse<ProductResponse> page = service.search(null, null, false, PageRequest.of(0, 20));

        assertThat(page.content()).extracting(ProductResponse::idProduct).containsExactlyInAnyOrder(11, 12);
    }

    @Test
    void searchesByPartialNameIgnoringCase() {
        PageResponse<ProductResponse> page = service.search(null, "CAMIS", null, PageRequest.of(0, 20));

        assertThat(page.content()).extracting(ProductResponse::name).containsExactly("Camiseta básica");
    }

    @Test
    void searchesByIdAndHidesInactiveByDefault() {
        assertThat(service.search(3, null, null, PageRequest.of(0, 20)).content())
                .extracting(ProductResponse::idProduct).containsExactly(3);
        assertThat(service.search(11, null, null, PageRequest.of(0, 20)).content()).isEmpty();
        assertThat(service.search(999, null, null, PageRequest.of(0, 20)).content()).isEmpty();
    }

    @Test
    void combinesIdAndNameWithAnd() {
        assertThat(service.search(2, "jean", null, PageRequest.of(0, 20)).content()).hasSize(1);
        assertThat(service.search(1, "jean", null, PageRequest.of(0, 20)).content()).isEmpty();
    }

    @Test
    void limitsThePageSizeTo100() {
        PageResponse<ProductResponse> page = service.search(null, null, null, PageRequest.of(0, 1000));

        assertThat(page.size()).isEqualTo(100);
    }
}
