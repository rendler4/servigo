package com.example.servigohex.infrastructure.adapters.out.persistence.repositories;

import com.example.servigohex.domain.enums.RequestStatus;
import com.example.servigohex.infrastructure.adapters.out.persistence.entities.ServiceRequestEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

@Repository
public interface ServiceRequestJpaRepository extends JpaRepository<ServiceRequestEntity, Long> {

    List<ServiceRequestEntity> findByClient_IdOrderByRequestedDateDescRequestedTimeDesc(Long clientId);

    List<ServiceRequestEntity> findByClient_IdAndStatusOrderByRequestedDateDescRequestedTimeDesc(Long clientId, RequestStatus status);

    List<ServiceRequestEntity> findByProvider_IdOrderByRequestedDateDescRequestedTimeDesc(Long providerId);

    List<ServiceRequestEntity> findByProvider_IdAndStatusOrderByRequestedDateDescRequestedTimeDesc(Long providerId, RequestStatus status);

    List<ServiceRequestEntity> findByProvider_IdAndRequestedDateAndStatusIn(Long providerId, LocalDate date,
                                                                           Collection<RequestStatus> statuses);
}
