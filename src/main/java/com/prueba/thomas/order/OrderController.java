package com.prueba.thomas.order;

import java.net.URI;

import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.prueba.thomas.common.dto.PageResponse;
import com.prueba.thomas.order.dto.OrderRequest;
import com.prueba.thomas.order.dto.OrderResponse;
import com.prueba.thomas.order.dto.StateRequest;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService service;

    @GetMapping
    public PageResponse<OrderResponse> findAll(
            @RequestParam(required = false) Integer idUser,
            @RequestParam(required = false) OrderState state,
            Pageable pageable) {
        return service.findAll(idUser, state, pageable);
    }

    @GetMapping("/{id}")
    public OrderResponse findById(@PathVariable Integer id) {
        return service.findById(id);
    }

    @PostMapping
    public ResponseEntity<OrderResponse> create(@Valid @RequestBody OrderRequest request) {
        OrderResponse created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.idOrder())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    public OrderResponse update(@PathVariable Integer id, @Valid @RequestBody OrderRequest request) {
        return service.update(id, request);
    }

    @PatchMapping("/{id}/state")
    public OrderResponse changeState(@PathVariable Integer id, @Valid @RequestBody StateRequest request) {
        return service.changeState(id, request.state());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Integer id) {
        service.delete(id);
    }
}
