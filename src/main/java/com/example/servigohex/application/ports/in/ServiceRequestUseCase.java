package com.example.servigohex.application.ports.in;

import com.example.servigohex.domain.enums.RequestStatus;
import com.example.servigohex.domain.models.ServiceRequest;

import java.util.List;

public interface ServiceRequestUseCase {

    // RF09: el cliente autenticado agenda una cita en un servicio activo, dentro del horario real del proveedor.
    ServiceRequest agendar(String clientEmail, ServiceRequest solicitud);

    // RF10: el cliente ve las solicitudes que hizo y el proveedor las que recibió; status es opcional.
    List<ServiceRequest> misSolicitudes(String email, RequestStatus status);

    // RF11: el proveedor de la solicitud la acepta, la rechaza o la completa.
    ServiceRequest cambiarEstado(Long id, String providerEmail, RequestStatus nuevoEstado);
}
