package com.prueba.polizas.service;

import com.prueba.polizas.dto.CrearRiesgoRequest;
import com.prueba.polizas.dto.RiesgoResponse;
import com.prueba.polizas.exception.BusinessException;
import com.prueba.polizas.exception.NotFoundException;
import com.prueba.polizas.model.EstadoPoliza;
import com.prueba.polizas.model.EstadoRiesgo;
import com.prueba.polizas.model.Poliza;
import com.prueba.polizas.model.Riesgo;
import com.prueba.polizas.model.TipoPoliza;
import com.prueba.polizas.repository.PolizaRepository;
import com.prueba.polizas.repository.RiesgoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RiesgoService {

    private static final Logger log = LoggerFactory.getLogger(RiesgoService.class);

    private final PolizaRepository polizaRepository;
    private final RiesgoRepository riesgoRepository;
    private final CoreClient coreClient;

    public RiesgoService(PolizaRepository polizaRepository,
                         RiesgoRepository riesgoRepository,
                         CoreClient coreClient) {
        this.polizaRepository = polizaRepository;
        this.riesgoRepository = riesgoRepository;
        this.coreClient = coreClient;
    }

    /**
     * Agrega un riesgo a una póliza colectiva. Las individuales manejan un
     * único riesgo, por lo que este endpoint las rechaza; así se garantiza
     * también la regla "una póliza individual solo puede tener 1 riesgo".
     */
    @Transactional
    public RiesgoResponse agregar(Long polizaId, CrearRiesgoRequest request) {
        Poliza poliza = polizaRepository.findById(polizaId)
                .orElseThrow(() -> new NotFoundException("No existe la póliza con id " + polizaId));

        if (poliza.getTipo() != TipoPoliza.COLECTIVA) {
            throw new BusinessException(
                    "Solo las pólizas colectivas permiten agregar riesgos (las individuales manejan un único riesgo)");
        }
        if (poliza.getEstado() == EstadoPoliza.CANCELADA) {
            throw new BusinessException("No se pueden agregar riesgos a una póliza cancelada");
        }

        Riesgo riesgo = new Riesgo();
        riesgo.setPoliza(poliza);
        riesgo.setDireccionInmueble(request.direccionInmueble());
        riesgo.setArrendatario(request.arrendatario());
        riesgo.setEstado(EstadoRiesgo.ACTIVO);
        riesgoRepository.save(riesgo);

        log.info("Riesgo agregado a la póliza {} (inmueble: {})",
                poliza.getNumeroPoliza(), request.direccionInmueble());

        coreClient.notificarEvento("ACTUALIZACION", poliza.getId());
        return RiesgoResponse.from(riesgo);
    }

    @Transactional
    public RiesgoResponse cancelar(Long riesgoId) {
        Riesgo riesgo = riesgoRepository.findById(riesgoId)
                .orElseThrow(() -> new NotFoundException("No existe el riesgo con id " + riesgoId));

        if (riesgo.getEstado() == EstadoRiesgo.CANCELADO) {
            throw new BusinessException("El riesgo ya se encuentra cancelado");
        }

        riesgo.setEstado(EstadoRiesgo.CANCELADO);
        riesgoRepository.save(riesgo);

        log.info("Riesgo {} cancelado (póliza {})", riesgo.getId(), riesgo.getPoliza().getNumeroPoliza());

        coreClient.notificarEvento("ACTUALIZACION", riesgo.getPoliza().getId());
        return RiesgoResponse.from(riesgo);
    }
}
