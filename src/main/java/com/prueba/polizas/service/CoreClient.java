package com.prueba.polizas.service;

import com.prueba.polizas.dto.CoreEventoRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Cliente hacia el "servicio agnóstico de edición" (capa media en WebLogic)
 * que mantiene actualizado el CORE de seguros. En esta prueba apunta al mock
 * local POST /core-mock/evento.
 *
 * La notificación es best-effort: si el CORE no responde, la operación local
 * no se revierte y solo queda el registro en logs. En producción esto se
 * reemplazaría por un outbox con reintentos para garantizar la entrega.
 */
@Component
public class CoreClient {

    private static final Logger log = LoggerFactory.getLogger(CoreClient.class);

    private final RestClient restClient;
    private final String coreUrl;

    public CoreClient(RestClient.Builder restClientBuilder,
                      @Value("${app.core-url}") String coreUrl) {
        this.restClient = restClientBuilder.build();
        this.coreUrl = coreUrl;
    }

    public void notificarEvento(String evento, Long polizaId) {
        try {
            restClient.post()
                    .uri(coreUrl)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new CoreEventoRequest(evento, polizaId))
                    .retrieve()
                    .toBodilessEntity();
            log.info("Evento '{}' de la póliza {} notificado al CORE", evento, polizaId);
        } catch (RestClientException e) {
            log.warn("No fue posible notificar al CORE el evento '{}' de la póliza {}: {}",
                    evento, polizaId, e.getMessage());
        }
    }
}
