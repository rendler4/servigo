package com.example.servigohex.infrastructure.adapters.out.persistence;

import com.example.servigohex.domain.enums.RequestStatus;
import com.example.servigohex.domain.enums.ServiceMode;
import com.example.servigohex.domain.enums.UserType;
import com.example.servigohex.domain.exceptions.ResourceNotFoundException;
import com.example.servigohex.domain.models.ServiceRequest;
import com.example.servigohex.infrastructure.adapters.out.persistence.entities.ProfileEntity;
import com.example.servigohex.infrastructure.adapters.out.persistence.entities.ServiceCategoryEntity;
import com.example.servigohex.infrastructure.adapters.out.persistence.entities.ServiceEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest(properties = "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect")
class ServiceRequestPersistenceAdapterTest {

    @TestConfiguration
    @EntityScan("com.example.servigohex.infrastructure.adapters.out.persistence.entities")
    @EnableJpaRepositories("com.example.servigohex.infrastructure.adapters.out.persistence.repositories")
    @Import(ServiceRequestPersistenceAdapter.class)
    static class Config {
    }

    private static final LocalDate LUNES = LocalDate.of(2026, 12, 7);

    @Autowired
    private ServiceRequestPersistenceAdapter adapter;

    @Autowired
    private TestEntityManager em;

    private Long clienteId;
    private Long otroClienteId;
    private Long proveedorId;
    private Long servicioId;

    @BeforeEach
    void setUp() {
        clienteId = em.persist(perfil("ana@servigo.co", "Ana Gómez", UserType.CLIENT)).getId();
        otroClienteId = em.persist(perfil("beto@servigo.co", "Beto Ruiz", UserType.CLIENT)).getId();
        ProfileEntity proveedor = em.persist(perfil("luis@servigo.co", "Luis Pérez", UserType.PROVIDER));
        proveedorId = proveedor.getId();
        ServiceCategoryEntity categoria = em.persist(new ServiceCategoryEntity(null, "Plomería", null, true));

        ServiceEntity servicio = new ServiceEntity();
        servicio.setProvider(proveedor);
        servicio.setCategory(categoria);
        servicio.setTitle("Plomería residencial");
        servicio.setDescription("Fugas");
        servicio.setPrice(new BigDecimal("80000"));
        servicio.setServiceMode(ServiceMode.AT_HOME);
        servicio.setLocation("Cali");
        servicio.setLatitude(new BigDecimal("3.451647"));
        servicio.setLongitude(new BigDecimal("-76.531985"));
        servicio.setDurationMinutes(90);
        servicioId = em.persist(servicio).getId();
        em.flush();
    }

    private static ProfileEntity perfil(String email, String nombre, UserType tipo) {
        ProfileEntity p = new ProfileEntity();
        p.setEmail(email);
        p.setPasswordHash("hash");
        p.setFullName(nombre);
        p.setUserType(tipo);
        return p;
    }

    private ServiceRequest guardar(Long cliente, LocalDate fecha, String hora, RequestStatus estado) {
        return adapter.save(ServiceRequest.builder()
                .serviceId(servicioId).clientId(cliente).providerId(proveedorId)
                .requestedDate(fecha).requestedTime(LocalTime.parse(hora)).durationMinutes(90)
                .message("Fuga").status(estado)
                .build());
    }

    @Test
    void save_nueva_devuelveNombresDeServicioClienteYProveedor() {
        ServiceRequest guardada = guardar(clienteId, LUNES, "09:00", RequestStatus.PENDING);
        em.clear();

        ServiceRequest leida = adapter.findById(guardada.getId()).orElseThrow();

        assertThat(leida.getServiceTitle()).isEqualTo("Plomería residencial");
        assertThat(leida.getClientName()).isEqualTo("Ana Gómez");
        assertThat(leida.getProviderName()).isEqualTo("Luis Pérez");
        assertThat(leida.getStatus()).isEqualTo(RequestStatus.PENDING);
        assertThat(leida.getCreatedAt()).isNotNull();
    }

    @Test
    void save_existente_actualizaEstadoYFechaDeCompletado() {
        ServiceRequest guardada = guardar(clienteId, LUNES, "09:00", RequestStatus.ACCEPTED);
        guardada.setStatus(RequestStatus.COMPLETED);
        guardada.setCompletedAt(LocalDateTime.of(2026, 12, 7, 10, 30));

        adapter.save(guardada);
        em.clear();

        ServiceRequest leida = adapter.findById(guardada.getId()).orElseThrow();
        assertThat(leida.getStatus()).isEqualTo(RequestStatus.COMPLETED);
        assertThat(leida.getCompletedAt()).isEqualTo(LocalDateTime.of(2026, 12, 7, 10, 30));
    }

    @Test
    void save_conIdInexistente_lanzaResourceNotFound() {
        ServiceRequest fantasma = ServiceRequest.builder().id(9999L).serviceId(servicioId)
                .clientId(clienteId).providerId(proveedorId).build();

        assertThatThrownBy(() -> adapter.save(fantasma)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void findByClientYProvider_filtranPorParticipanteYEstadoYOrdenanDeLaMasReciente() {
        guardar(clienteId, LUNES, "09:00", RequestStatus.PENDING);
        guardar(clienteId, LUNES.plusDays(7), "14:00", RequestStatus.ACCEPTED);
        guardar(otroClienteId, LUNES, "14:00", RequestStatus.PENDING);
        em.flush();

        assertThat(adapter.findByClient(clienteId, null)).extracting(ServiceRequest::getRequestedDate)
                .containsExactly(LUNES.plusDays(7), LUNES);
        assertThat(adapter.findByClient(clienteId, RequestStatus.PENDING)).hasSize(1);
        assertThat(adapter.findByProvider(proveedorId, null)).hasSize(3);
        assertThat(adapter.findByProvider(proveedorId, RequestStatus.PENDING))
                .extracting(ServiceRequest::getClientName).containsExactlyInAnyOrder("Ana Gómez", "Beto Ruiz");
    }

    @Test
    void findOccupyingProviderAgenda_soloAceptadasYCompletadasDeEsaFecha() {
        guardar(clienteId, LUNES, "08:00", RequestStatus.ACCEPTED);
        guardar(clienteId, LUNES, "10:00", RequestStatus.COMPLETED);
        guardar(otroClienteId, LUNES, "14:00", RequestStatus.PENDING);
        guardar(otroClienteId, LUNES, "15:00", RequestStatus.REJECTED);
        guardar(clienteId, LUNES.plusDays(1), "08:00", RequestStatus.ACCEPTED);
        em.flush();

        List<ServiceRequest> ocupan = adapter.findOccupyingProviderAgenda(proveedorId, LUNES);

        assertThat(ocupan).extracting(ServiceRequest::getRequestedTime)
                .containsExactlyInAnyOrder(LocalTime.of(8, 0), LocalTime.of(10, 0));
    }

    @Test
    void lockProviderAgenda_bloqueaElPerfilOLanzaSiNoExiste() {
        assertThatCode(() -> adapter.lockProviderAgenda(proveedorId)).doesNotThrowAnyException();
        assertThatThrownBy(() -> adapter.lockProviderAgenda(9999L)).isInstanceOf(ResourceNotFoundException.class);
    }
}
