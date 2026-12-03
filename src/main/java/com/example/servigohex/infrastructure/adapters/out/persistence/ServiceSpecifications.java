package com.example.servigohex.infrastructure.adapters.out.persistence;

import com.example.servigohex.domain.enums.ServiceMode;
import com.example.servigohex.domain.models.ServiceSearchCriteria;
import com.example.servigohex.infrastructure.adapters.out.persistence.entities.ServiceEntity;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Traduce los filtros del catálogo (RF04) a una consulta JPA dinámica:
 * solo se agregan las condiciones de los filtros que vienen informados.
 */
final class ServiceSpecifications {

    private static final char ESCAPE = '\\';

    private ServiceSpecifications() {
    }

    static Specification<ServiceEntity> activosQueCumplen(ServiceSearchCriteria c) {
        return (root, query, cb) -> {
            List<Predicate> condiciones = new ArrayList<>();
            condiciones.add(cb.isTrue(root.get("active")));

            if (c.getText() != null) {
                String patron = contiene(c.getText());
                condiciones.add(cb.or(
                        cb.like(cb.lower(root.get("title")), patron, ESCAPE),
                        cb.like(cb.lower(root.get("description")), patron, ESCAPE)));
            }
            if (c.getCategoryId() != null) {
                condiciones.add(cb.equal(root.get("category").get("id"), c.getCategoryId()));
            }
            if (c.getMode() != null) {
                // BOTH atiende en persona y a domicilio, así que aparece en ambos filtros.
                condiciones.add(root.get("serviceMode").in(c.getMode(), ServiceMode.BOTH));
            }
            if (c.getMinPrice() != null) {
                condiciones.add(cb.greaterThanOrEqualTo(root.get("price"), c.getMinPrice()));
            }
            if (c.getMaxPrice() != null) {
                condiciones.add(cb.lessThanOrEqualTo(root.get("price"), c.getMaxPrice()));
            }
            if (c.getCity() != null) {
                condiciones.add(cb.like(cb.lower(root.get("location")), contiene(c.getCity()), ESCAPE));
            }
            return cb.and(condiciones.toArray(Predicate[]::new));
        };
    }

    // Escapa los comodines de LIKE para que '%' o '_' escritos por el usuario se busquen literalmente.
    private static String contiene(String texto) {
        String escapado = texto.toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escapado + "%";
    }
}
