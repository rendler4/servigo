package com.example.servigohex.infrastructure.adapters.out.persistence;

import com.example.servigohex.domain.enums.ServiceMode;
import com.example.servigohex.domain.enums.UserType;
import com.example.servigohex.domain.exceptions.ResourceNotFoundException;
import com.example.servigohex.domain.models.PageResult;
import com.example.servigohex.domain.models.ServiceOffering;
import com.example.servigohex.domain.models.ServicePlan;
import com.example.servigohex.domain.models.ServiceSchedule;
import com.example.servigohex.domain.models.ServiceSearchCriteria;
import com.example.servigohex.infrastructure.adapters.out.persistence.entities.ProfileEntity;
import com.example.servigohex.infrastructure.adapters.out.persistence.entities.ServiceCategoryEntity;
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
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Prueba el adaptador contra Hibernate real sobre H2 en memoria: filtros dinámicos
 * del catálogo, filtro por caja del mapa y sincronización de planes/horarios.
 */
@DataJpaTest(properties = "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect")
class ServiceOfferingPersistenceAdapterTest {

    @TestConfiguration
    @EntityScan("com.example.servigohex.infrastructure.adapters.out.persistence.entities")
    @EnableJpaRepositories("com.example.servigohex.infrastructure.adapters.out.persistence.repositories")
    @Import(ServiceOfferingPersistenceAdapter.class)
    static class Config {
    }

    @Autowired
    private ServiceOfferingPersistenceAdapter adapter;

    @Autowired
    private TestEntityManager em;

    private Long proveedorId;
    private Long plomeriaId;
    private Long limpiezaId;

    @BeforeEach
    void setUp() {
        ProfileEntity proveedor = new ProfileEntity();
        proveedor.setEmail("luis@servigo.co");
        proveedor.setPasswordHash("hash");
        proveedor.setFullName("Luis Pérez");
        proveedor.setUserType(UserType.PROVIDER);
        proveedorId = em.persist(proveedor).getId();
        plomeriaId = em.persist(new ServiceCategoryEntity(null, "Plomería", null, true)).getId();
        limpiezaId = em.persist(new ServiceCategoryEntity(null, "Limpieza", null, true)).getId();
        em.flush();
    }

    private ServiceOffering servicio(String titulo, Long categoriaId, ServiceMode modo, String precio,
                                     String ubicacion, double lat, double lng, boolean activo) {
        return ServiceOffering.builder()
                .providerId(proveedorId).categoryId(categoriaId)
                .title(titulo).description("Descripción de " + titulo)
                .price(new BigDecimal(precio)).serviceMode(modo).location(ubicacion)
                .latitude(BigDecimal.valueOf(lat)).longitude(BigDecimal.valueOf(lng))
                .durationMinutes(60).active(activo)
                .plans(new ArrayList<>()).schedules(new ArrayList<>())
                .build();
    }

    private static ServicePlan plan(String nombre, String precio) {
        return ServicePlan.builder().name(nombre).price(new BigDecimal(precio)).build();
    }

    private static ServiceSchedule horario(int dia, int desde, int hasta) {
        return ServiceSchedule.builder().dayOfWeek(dia)
                .startTime(LocalTime.of(desde, 0)).endTime(LocalTime.of(hasta, 0)).build();
    }

    private ServiceOffering recargar(Long id) {
        em.clear();
        return adapter.findById(id).orElseThrow();
    }

    @Test
    void save_nuevo_persisteConPlanesHorariosYNombresDeProveedorYCategoria() {
        ServiceOffering nuevo = servicio("Plomería residencial", plomeriaId, ServiceMode.AT_HOME, "80000",
                "Cali", 3.451647, -76.531985, true);
        nuevo.setPlans(new ArrayList<>(List.of(plan("Premium", "150000"), plan("Básico", "80000"))));
        nuevo.setSchedules(new ArrayList<>(List.of(horario(2, 8, 12), horario(1, 8, 17))));

        ServiceOffering guardado = adapter.save(nuevo);
        ServiceOffering leido = recargar(guardado.getId());

        assertThat(leido.getProviderName()).isEqualTo("Luis Pérez");
        assertThat(leido.getCategoryName()).isEqualTo("Plomería");
        assertThat(leido.getLatitude()).isEqualByComparingTo("3.451647");
        assertThat(leido.getCreatedAt()).isNotNull();
        assertThat(leido.getPlans()).extracting(ServicePlan::getName).containsExactly("Básico", "Premium");
        assertThat(leido.getSchedules()).extracting(ServiceSchedule::getDayOfWeek).containsExactly(1, 2);
    }

    @Test
    void save_existente_conservaPlanesPorNombreSinChocarConLaRestriccionUnica() {
        ServiceOffering inicial = servicio("Plomería", plomeriaId, ServiceMode.AT_HOME, "80000", "Cali", 3.45, -76.53, true);
        inicial.setPlans(new ArrayList<>(List.of(plan("Básico", "80000"), plan("Premium", "150000"))));
        inicial.setSchedules(new ArrayList<>(List.of(horario(1, 8, 17))));
        ServiceOffering guardado = adapter.save(inicial);
        em.flush();
        Long idBasico = recargar(guardado.getId()).getPlans().get(0).getId();

        ServiceOffering cambios = recargar(guardado.getId());
        cambios.setTitle("Plomería y gas");
        cambios.setCategoryId(limpiezaId);
        cambios.setPlans(new ArrayList<>(List.of(plan("BÁSICO", "90000"), plan("Express", "50000"))));
        cambios.setSchedules(new ArrayList<>(List.of(horario(3, 9, 13), horario(4, 9, 13))));
        adapter.save(cambios);
        em.flush();

        ServiceOffering leido = recargar(guardado.getId());
        assertThat(leido.getTitle()).isEqualTo("Plomería y gas");
        assertThat(leido.getCategoryName()).isEqualTo("Limpieza");
        assertThat(leido.getPlans()).extracting(ServicePlan::getName).containsExactly("Express", "BÁSICO");
        ServicePlan basico = leido.getPlans().stream().filter(p -> p.getName().equals("BÁSICO")).findFirst().orElseThrow();
        assertThat(basico.getId()).isEqualTo(idBasico);
        assertThat(basico.getPrice()).isEqualByComparingTo("90000");
        assertThat(leido.getSchedules()).extracting(ServiceSchedule::getDayOfWeek).containsExactly(3, 4);
    }

    @Test
    void save_conIdInexistente_lanzaResourceNotFound() {
        ServiceOffering fantasma = servicio("X", plomeriaId, ServiceMode.BOTH, "1000", "Cali", 3.4, -76.5, true);
        fantasma.setId(9999L);

        assertThatThrownBy(() -> adapter.save(fantasma)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void save_conCategoriaInexistente_lanzaResourceNotFound() {
        ServiceOffering sinCategoria = servicio("X", 9999L, ServiceMode.BOTH, "1000", "Cali", 3.4, -76.5, true);

        assertThatThrownBy(() -> adapter.save(sinCategoria)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void findById_inexistente_devuelveVacio() {
        assertThat(adapter.findById(9999L)).isEmpty();
    }

    @Test
    void searchActive_aplicaCadaFiltroYExcluyeInactivos() {
        adapter.save(servicio("Fugas en el baño", plomeriaId, ServiceMode.AT_HOME, "80000", "Cali, Valle", 3.45, -76.53, true));
        adapter.save(servicio("Destape de cañerías", plomeriaId, ServiceMode.BOTH, "60000", "Palmira", 3.53, -76.30, true));
        adapter.save(servicio("Limpieza profunda", limpiezaId, ServiceMode.IN_PERSON, "120000", "Cali, Valle", 3.44, -76.52, true));
        adapter.save(servicio("Fugas de gas", plomeriaId, ServiceMode.AT_HOME, "70000", "Cali", 3.45, -76.53, false));
        em.flush();

        assertThat(titulos(ServiceSearchCriteria.builder().size(10).build()))
                .containsExactlyInAnyOrder("Fugas en el baño", "Destape de cañerías", "Limpieza profunda");
        assertThat(titulos(ServiceSearchCriteria.builder().text("FUGAS").size(10).build()))
                .containsExactly("Fugas en el baño");
        assertThat(titulos(ServiceSearchCriteria.builder().text("descripción de limpieza").size(10).build()))
                .containsExactly("Limpieza profunda");
        assertThat(titulos(ServiceSearchCriteria.builder().categoryId(limpiezaId).size(10).build()))
                .containsExactly("Limpieza profunda");
        assertThat(titulos(ServiceSearchCriteria.builder().mode(ServiceMode.IN_PERSON).size(10).build()))
                .containsExactlyInAnyOrder("Destape de cañerías", "Limpieza profunda");
        assertThat(titulos(ServiceSearchCriteria.builder()
                .minPrice(new BigDecimal("65000")).maxPrice(new BigDecimal("100000")).size(10).build()))
                .containsExactly("Fugas en el baño");
        assertThat(titulos(ServiceSearchCriteria.builder().city("cali").size(10).build()))
                .containsExactlyInAnyOrder("Fugas en el baño", "Limpieza profunda");
    }

    @Test
    void searchActive_comodinesEscritosPorElUsuarioSeBuscanLiteralmente() {
        adapter.save(servicio("Descuento 100% garantizado", plomeriaId, ServiceMode.BOTH, "1000", "Cali", 3.4, -76.5, true));
        adapter.save(servicio("Descuento 1000 pesos", plomeriaId, ServiceMode.BOTH, "1000", "Cali", 3.4, -76.5, true));
        em.flush();

        assertThat(titulos(ServiceSearchCriteria.builder().text("100%").size(10).build()))
                .containsExactly("Descuento 100% garantizado");
    }

    @Test
    void searchActive_paginaLosResultados() {
        for (int i = 1; i <= 5; i++) {
            adapter.save(servicio("Servicio " + i, plomeriaId, ServiceMode.BOTH, "1000", "Cali", 3.4, -76.5, true));
        }
        em.flush();

        PageResult<ServiceOffering> segunda = adapter.searchActive(ServiceSearchCriteria.builder().page(1).size(2).build());

        assertThat(segunda.content()).hasSize(2);
        assertThat(segunda.page()).isEqualTo(1);
        assertThat(segunda.totalElements()).isEqualTo(5);
        assertThat(segunda.totalPages()).isEqualTo(3);
    }

    @Test
    void findActiveWithin_devuelveSoloActivosDentroDeLaCaja() {
        adapter.save(servicio("Dentro", plomeriaId, ServiceMode.BOTH, "1000", "Cali", 3.45, -76.53, true));
        adapter.save(servicio("Fuera", plomeriaId, ServiceMode.BOTH, "1000", "Bogotá", 4.71, -74.07, true));
        adapter.save(servicio("Dentro pero inactivo", plomeriaId, ServiceMode.BOTH, "1000", "Cali", 3.46, -76.52, false));
        em.flush();

        List<ServiceOffering> result = adapter.findActiveWithin(new BigDecimal("3.40"), new BigDecimal("3.50"),
                new BigDecimal("-76.60"), new BigDecimal("-76.50"));

        assertThat(result).extracting(ServiceOffering::getTitle).containsExactly("Dentro");
    }

    private List<String> titulos(ServiceSearchCriteria criterios) {
        return adapter.searchActive(criterios).content().stream().map(ServiceOffering::getTitle).toList();
    }
}
