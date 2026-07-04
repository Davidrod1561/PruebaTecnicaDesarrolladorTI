package com.prueba.polizas.service;

import com.prueba.polizas.dto.CrearPolizaRequest;
import com.prueba.polizas.dto.PolizaResponse;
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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
public class PolizaService {

    private static final Logger log = LoggerFactory.getLogger(PolizaService.class);
    private static final BigDecimal CIEN = new BigDecimal("100");

    private final PolizaRepository polizaRepository;
    private final RiesgoRepository riesgoRepository;
    private final CoreClient coreClient;
    private final BigDecimal ipcPorDefecto;

    public PolizaService(PolizaRepository polizaRepository,
                         RiesgoRepository riesgoRepository,
                         CoreClient coreClient,
                         @Value("${app.ipc-por-defecto}") BigDecimal ipcPorDefecto) {
        this.polizaRepository = polizaRepository;
        this.riesgoRepository = riesgoRepository;
        this.coreClient = coreClient;
        this.ipcPorDefecto = ipcPorDefecto;
    }

    /**
     * Crea una póliza en estado ACTIVA. La prima se calcula (canon x meses de
     * vigencia) y las individuales nacen con su único riesgo, cuyo
     * arrendatario es el propio tomador.
     */
    @Transactional
    public PolizaResponse crear(CrearPolizaRequest request) {
        boolean esIndividual = request.tipo() == TipoPoliza.INDIVIDUAL;
        String direccion = request.direccionInmueble() != null ? request.direccionInmueble().trim() : "";
        if (esIndividual && direccion.isEmpty()) {
            throw new BusinessException(
                    "Una póliza individual requiere la dirección del inmueble de su único riesgo");
        }

        Poliza poliza = new Poliza();
        poliza.setTipo(request.tipo());
        poliza.setEstado(EstadoPoliza.ACTIVA);
        poliza.setTomador(request.tomador().trim());
        poliza.setFechaInicio(request.fechaInicio());
        poliza.setFechaFin(request.fechaInicio().plusMonths(request.vigenciaMeses()));
        poliza.setVigenciaMeses(request.vigenciaMeses());
        poliza.setCanonMensual(request.canonMensual().setScale(2, RoundingMode.HALF_UP));
        poliza.setPrima(poliza.getCanonMensual()
                .multiply(BigDecimal.valueOf(request.vigenciaMeses()))
                .setScale(2, RoundingMode.HALF_UP));
        // el número definitivo se deriva del id, que solo existe tras el INSERT:
        // se inserta con un temporal único y se corrige en la misma transacción
        poliza.setNumeroPoliza(numeroTemporal());

        if (esIndividual) {
            Riesgo riesgo = new Riesgo();
            riesgo.setPoliza(poliza);
            riesgo.setDireccionInmueble(direccion);
            riesgo.setArrendatario(poliza.getTomador());
            riesgo.setEstado(EstadoRiesgo.ACTIVO);
            poliza.getRiesgos().add(riesgo);
        }

        polizaRepository.save(poliza);
        poliza.setNumeroPoliza(String.format("POL-%03d", poliza.getId()));

        log.info("Póliza {} creada ({}, tomador: {})",
                poliza.getNumeroPoliza(), poliza.getTipo(), poliza.getTomador());

        coreClient.notificarEvento("CREACION", poliza.getId());
        return PolizaResponse.from(poliza);
    }

    private String numeroTemporal() {
        return "P-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }

    @Transactional(readOnly = true)
    public List<PolizaResponse> listar(TipoPoliza tipo, EstadoPoliza estado) {
        return polizaRepository.buscarPorTipoYEstado(tipo, estado).stream()
                .map(PolizaResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RiesgoResponse> listarRiesgos(Long polizaId) {
        Poliza poliza = obtenerPoliza(polizaId);
        return riesgoRepository.findByPolizaIdOrderById(poliza.getId()).stream()
                .map(RiesgoResponse::from)
                .toList();
    }

    /**
     * Renueva la póliza: incrementa canon y prima en el IPC indicado (o el
     * configurado por defecto), extiende la vigencia por el mismo periodo
     * inicial y deja la póliza en estado RENOVADA.
     */
    @Transactional
    public PolizaResponse renovar(Long id, BigDecimal ipcPorcentaje) {
        Poliza poliza = obtenerPoliza(id);
        if (poliza.getEstado() == EstadoPoliza.CANCELADA) {
            throw new BusinessException("No se puede renovar una póliza cancelada");
        }

        BigDecimal ipc = ipcPorcentaje != null ? ipcPorcentaje : ipcPorDefecto;
        BigDecimal factor = BigDecimal.ONE.add(ipc.divide(CIEN));

        poliza.setCanonMensual(poliza.getCanonMensual().multiply(factor).setScale(2, RoundingMode.HALF_UP));
        poliza.setPrima(poliza.getPrima().multiply(factor).setScale(2, RoundingMode.HALF_UP));

        LocalDate finVigenciaAnterior = poliza.getFechaFin();
        poliza.setFechaInicio(finVigenciaAnterior);
        poliza.setFechaFin(finVigenciaAnterior.plusMonths(poliza.getVigenciaMeses()));
        poliza.setEstado(EstadoPoliza.RENOVADA);

        polizaRepository.save(poliza);
        log.info("Póliza {} renovada aplicando IPC {}%", poliza.getNumeroPoliza(), ipc);

        coreClient.notificarEvento("RENOVACION", poliza.getId());
        return PolizaResponse.from(poliza);
    }

    /**
     * Cancela la póliza y, por regla de negocio, todos sus riesgos.
     */
    @Transactional
    public PolizaResponse cancelar(Long id) {
        Poliza poliza = obtenerPoliza(id);
        if (poliza.getEstado() == EstadoPoliza.CANCELADA) {
            throw new BusinessException("La póliza ya se encuentra cancelada");
        }

        poliza.setEstado(EstadoPoliza.CANCELADA);
        poliza.getRiesgos().forEach(riesgo -> riesgo.setEstado(EstadoRiesgo.CANCELADO));

        polizaRepository.save(poliza);
        log.info("Póliza {} cancelada junto con sus {} riesgos",
                poliza.getNumeroPoliza(), poliza.getRiesgos().size());

        coreClient.notificarEvento("CANCELACION", poliza.getId());
        return PolizaResponse.from(poliza);
    }

    private Poliza obtenerPoliza(Long id) {
        return polizaRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("No existe la póliza con id " + id));
    }
}
