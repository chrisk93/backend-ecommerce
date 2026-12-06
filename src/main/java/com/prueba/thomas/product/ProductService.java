package com.prueba.thomas.product;

import static com.prueba.thomas.product.ProductSpecifications.hasId;
import static com.prueba.thomas.product.ProductSpecifications.isActive;
import static com.prueba.thomas.product.ProductSpecifications.nameContains;

import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.prueba.thomas.common.dto.PageResponse;
import com.prueba.thomas.common.exception.InsufficientStockException;
import com.prueba.thomas.common.exception.ResourceNotFoundException;
import com.prueba.thomas.product.dto.ProductRequest;
import com.prueba.thomas.product.dto.ProductResponse;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductService {

    static final int MAX_PAGE_SIZE = 100;

    private final ProductRepository repository;

    /**
     * Busca productos por id y/o nombre parcial. Si {@code active} no se indica, solo se
     * devuelven productos activos. El tamaño de página se limita a {@value #MAX_PAGE_SIZE}.
     */
    public PageResponse<ProductResponse> search(Integer id, String name, Boolean active, Pageable pageable) {
        boolean onlyActive = active == null || active;
        Specification<Product> criteria = Specification.allOf(hasId(id), nameContains(name), isActive(onlyActive));
        return PageResponse.from(repository.findAll(criteria, limitPageSize(pageable)).map(ProductResponse::from));
    }

    public ProductResponse findById(Integer id) {
        return ProductResponse.from(getProduct(id));
    }

    @Transactional
    public ProductResponse create(ProductRequest request) {
        Product product = new Product();
        applyFields(product, request);
        product.setActive(request.active() == null || request.active());
        return ProductResponse.from(repository.save(product));
    }

    @Transactional
    public ProductResponse update(Integer id, ProductRequest request) {
        Product product = getProduct(id);
        applyFields(product, request);
        if (request.active() != null) {
            product.setActive(request.active());
        }
        return ProductResponse.from(product);
    }

    @Transactional
    public void delete(Integer id) {
        getProduct(id).setActive(false);
    }

    @Transactional
    public ProductResponse adjustStock(Integer id, int quantity) {
        Product product = repository.findAllByIdProductIn(List.of(id)).stream()
                .findFirst()
                .orElseThrow(() -> notFound(id));
        int newStock = product.getStock() + quantity;
        if (newStock < 0) {
            throw new InsufficientStockException("El producto " + id + " tiene " + product.getStock()
                    + " unidades disponibles y se solicitó retirar " + Math.abs(quantity));
        }
        product.setStock(newStock);
        return ProductResponse.from(product);
    }

    private Product getProduct(Integer id) {
        return repository.findById(id).orElseThrow(() -> notFound(id));
    }

    private static ResourceNotFoundException notFound(Integer id) {
        return new ResourceNotFoundException("El producto " + id + " no existe");
    }

    private static Pageable limitPageSize(Pageable pageable) {
        if (pageable.isPaged() && pageable.getPageSize() > MAX_PAGE_SIZE) {
            return PageRequest.of(pageable.getPageNumber(), MAX_PAGE_SIZE, pageable.getSort());
        }
        return pageable;
    }

    private static void applyFields(Product product, ProductRequest request) {
        product.setName(request.name());
        product.setDescription(request.description());
        product.setPrice(request.price());
        product.setStock(request.stock());
        product.setImageUrl(request.imageUrl());
    }
}
