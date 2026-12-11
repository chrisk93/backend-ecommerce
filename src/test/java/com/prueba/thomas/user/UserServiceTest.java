package com.prueba.thomas.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;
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
import org.springframework.security.crypto.password.PasswordEncoder;

import com.prueba.thomas.common.dto.PageResponse;
import com.prueba.thomas.common.exception.ConflictException;
import com.prueba.thomas.common.exception.ResourceNotFoundException;
import com.prueba.thomas.user.dto.UserRequest;
import com.prueba.thomas.user.dto.UserResponse;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    private static final String STORED_HASH = "$2a$10$storedhashstoredhashstoredhashstoredhashstoredhashst";

    @Mock
    private UserRepository repository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserService service;

    @Test
    void createEncodesThePasswordAndSavesTheUser() {
        UserRequest request = request("ana@ejemplo.com", "S3gura!2026");
        when(repository.existsByEmail("ana@ejemplo.com")).thenReturn(false);
        when(passwordEncoder.encode("S3gura!2026")).thenReturn("encoded-hash");
        when(repository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setIdUser(2);
            return user;
        });

        UserResponse response = service.create(request);

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getPassword()).isEqualTo("encoded-hash");
        assertThat(saved.getValue().getName()).isEqualTo("Ana Pérez");
        assertThat(saved.getValue().getCity()).isEqualTo("Bogotá");
        assertThat(response.idUser()).isEqualTo(2);
        assertThat(response.email()).isEqualTo("ana@ejemplo.com");
    }

    @Test
    void createRejectsADuplicateEmail() {
        when(repository.existsByEmail("ana@ejemplo.com")).thenReturn(true);

        assertThatThrownBy(() -> service.create(request("ana@ejemplo.com", "S3gura!2026")))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("ana@ejemplo.com");
        verify(repository, never()).save(any());
        verify(passwordEncoder, never()).encode(anyString());
    }

    @Test
    void findByIdReturnsTheUser() {
        when(repository.findById(1)).thenReturn(Optional.of(storedUser()));

        UserResponse response = service.findById(1);

        assertThat(response.idUser()).isEqualTo(1);
        assertThat(response.name()).isEqualTo("Ana Pérez");
    }

    @Test
    void findByIdFailsWhenTheUserDoesNotExist() {
        when(repository.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findById(99))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    void findAllReturnsAPageOfResponses() {
        Pageable pageable = PageRequest.of(0, 20);
        when(repository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(storedUser()), pageable, 1));

        PageResponse<UserResponse> page = service.findAll(pageable);

        assertThat(page.content()).extracting(UserResponse::email).containsExactly("ana.perez@ejemplo.com");
        assertThat(page.totalElements()).isEqualTo(1);
    }

    @Test
    void updateChangesTheFieldsAndKeepsThePasswordWhenItIsNotSent() {
        User user = storedUser();
        when(repository.findById(1)).thenReturn(Optional.of(user));
        when(repository.existsByEmailAndIdUserNot("nuevo@ejemplo.com", 1)).thenReturn(false);

        UserResponse response = service.update(1, new UserRequest(
                "Ana María Pérez", "nuevo@ejemplo.com", null, "+57 311 999 8888", "Calle 1 # 2-3", "Cali"));

        assertThat(user.getName()).isEqualTo("Ana María Pérez");
        assertThat(user.getEmail()).isEqualTo("nuevo@ejemplo.com");
        assertThat(user.getPhone()).isEqualTo("+57 311 999 8888");
        assertThat(user.getAddress()).isEqualTo("Calle 1 # 2-3");
        assertThat(user.getCity()).isEqualTo("Cali");
        assertThat(user.getPassword()).isEqualTo(STORED_HASH);
        assertThat(response.name()).isEqualTo("Ana María Pérez");
        verify(passwordEncoder, never()).encode(anyString());
    }

    @Test
    void updateOnlyChangesTheFieldsThatAreSent() {
        User user = storedUser();
        when(repository.findById(1)).thenReturn(Optional.of(user));

        UserResponse response = service.update(1, new UserRequest(null, null, null, null, null, "Medellín"));

        assertThat(user.getCity()).isEqualTo("Medellín");
        assertThat(user.getName()).isEqualTo("Ana Pérez");
        assertThat(user.getEmail()).isEqualTo("ana.perez@ejemplo.com");
        assertThat(user.getPhone()).isEqualTo("+57 300 123 4567");
        assertThat(user.getAddress()).isEqualTo("Calle 10 # 20-30, apto 501");
        assertThat(user.getPassword()).isEqualTo(STORED_HASH);
        assertThat(response.city()).isEqualTo("Medellín");
        verify(repository, never()).existsByEmailAndIdUserNot(anyString(), any());
        verify(passwordEncoder, never()).encode(anyString());
    }

    @Test
    void updateOnlyChangesThePasswordWhenItIsTheOnlyFieldSent() {
        User user = storedUser();
        when(repository.findById(1)).thenReturn(Optional.of(user));
        when(passwordEncoder.encode("Nueva!Clave1")).thenReturn("new-hash");

        service.update(1, new UserRequest(null, null, "Nueva!Clave1", null, null, null));

        assertThat(user.getPassword()).isEqualTo("new-hash");
        assertThat(user.getName()).isEqualTo("Ana Pérez");
        assertThat(user.getEmail()).isEqualTo("ana.perez@ejemplo.com");
        assertThat(user.getCity()).isEqualTo("Bogotá");
    }

    @Test
    void updateReEncodesThePasswordWhenItIsSent() {
        User user = storedUser();
        when(repository.findById(1)).thenReturn(Optional.of(user));
        when(repository.existsByEmailAndIdUserNot("ana.perez@ejemplo.com", 1)).thenReturn(false);
        when(passwordEncoder.encode("Nueva!Clave1")).thenReturn("new-hash");

        service.update(1, request("ana.perez@ejemplo.com", "Nueva!Clave1"));

        assertThat(user.getPassword()).isEqualTo("new-hash");
    }

    @Test
    void updateRejectsAnEmailUsedByAnotherUser() {
        User user = storedUser();
        when(repository.findById(1)).thenReturn(Optional.of(user));
        when(repository.existsByEmailAndIdUserNot("otro@ejemplo.com", 1)).thenReturn(true);

        assertThatThrownBy(() -> service.update(1, request("otro@ejemplo.com", null)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("otro@ejemplo.com");
        assertThat(user.getEmail()).isEqualTo("ana.perez@ejemplo.com");
    }

    @Test
    void updateFailsWhenTheUserDoesNotExist() {
        when(repository.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(99, request("ana@ejemplo.com", null)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deleteRemovesAUserWithoutOrders() {
        User user = storedUser();
        when(repository.findById(1)).thenReturn(Optional.of(user));
        when(repository.hasOrders(1)).thenReturn(false);

        service.delete(1);

        verify(repository).delete(user);
    }

    @Test
    void deleteRejectsAUserWithOrders() {
        when(repository.findById(1)).thenReturn(Optional.of(storedUser()));
        when(repository.hasOrders(1)).thenReturn(true);

        assertThatThrownBy(() -> service.delete(1))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("órdenes");
        verify(repository, never()).delete(any(User.class));
    }

    @Test
    void deleteFailsWhenTheUserDoesNotExist() {
        when(repository.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(99)).isInstanceOf(ResourceNotFoundException.class);
        verify(repository, never()).delete(any(User.class));
    }

    @Test
    void userResponseDoesNotExposeThePassword() {
        List<String> fields = Arrays.stream(UserResponse.class.getRecordComponents())
                .map(RecordComponent::getName)
                .toList();

        assertThat(fields).doesNotContain("password")
                .containsExactly("idUser", "name", "email", "phone", "address", "city");
    }

    private static UserRequest request(String email, String password) {
        return new UserRequest("Ana Pérez", email, password, "+57 300 123 4567",
                "Calle 10 # 20-30, apto 501", "Bogotá");
    }

    private static User storedUser() {
        User user = new User();
        user.setIdUser(1);
        user.setName("Ana Pérez");
        user.setEmail("ana.perez@ejemplo.com");
        user.setPassword(STORED_HASH);
        user.setPhone("+57 300 123 4567");
        user.setAddress("Calle 10 # 20-30, apto 501");
        user.setCity("Bogotá");
        return user;
    }
}
