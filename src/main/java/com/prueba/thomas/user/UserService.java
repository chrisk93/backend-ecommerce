package com.prueba.thomas.user;

import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.prueba.thomas.common.dto.PageResponse;
import com.prueba.thomas.common.exception.ConflictException;
import com.prueba.thomas.common.exception.ResourceNotFoundException;
import com.prueba.thomas.user.dto.UserRequest;
import com.prueba.thomas.user.dto.UserResponse;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository repository;
    private final PasswordEncoder passwordEncoder;

    public PageResponse<UserResponse> findAll(Pageable pageable) {
        return PageResponse.from(repository.findAll(pageable).map(UserResponse::from));
    }

    public UserResponse findById(Integer id) {
        return UserResponse.from(getUser(id));
    }

    @Transactional
    public UserResponse create(UserRequest request) {
        if (repository.existsByEmail(request.email())) {
            throw emailAlreadyRegistered(request.email());
        }
        User user = new User();
        applyFields(user, request);
        user.setPassword(passwordEncoder.encode(request.password()));
        return UserResponse.from(repository.save(user));
    }

    @Transactional
    public UserResponse update(Integer id, UserRequest request) {
        User user = getUser(id);
        if (request.email() != null && repository.existsByEmailAndIdUserNot(request.email(), id)) {
            throw emailAlreadyRegistered(request.email());
        }
        applyChanges(user, request);
        if (request.password() != null) {
            user.setPassword(passwordEncoder.encode(request.password()));
        }
        return UserResponse.from(user);
    }

    @Transactional
    public void delete(Integer id) {
        User user = getUser(id);
        if (repository.hasOrders(id)) {
            throw new ConflictException("El usuario " + id + " tiene órdenes asociadas y no se puede eliminar");
        }
        repository.delete(user);
    }

    private User getUser(Integer id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("El usuario " + id + " no existe"));
    }

    private static void applyFields(User user, UserRequest request) {
        user.setName(request.name());
        user.setEmail(request.email());
        user.setPhone(request.phone());
        user.setAddress(request.address());
        user.setCity(request.city());
    }

    private static void applyChanges(User user, UserRequest request) {
        if (request.name() != null) {
            user.setName(request.name());
        }
        if (request.email() != null) {
            user.setEmail(request.email());
        }
        if (request.phone() != null) {
            user.setPhone(request.phone());
        }
        if (request.address() != null) {
            user.setAddress(request.address());
        }
        if (request.city() != null) {
            user.setCity(request.city());
        }
    }

    private static ConflictException emailAlreadyRegistered(String email) {
        return new ConflictException("El email " + email + " ya está registrado");
    }
}
