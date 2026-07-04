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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RiesgoServiceTest {

    @Mock
    private PolizaRepository polizaRepository;

    @Mock
    private RiesgoRepository riesgoRepository;

    @Mock
    private CoreClient coreClient;

    private RiesgoService service;

    @BeforeEach
    void setUp() {
        service = new RiesgoService(polizaRepository, riesgoRepository, coreClient);
    }

    @Test
    void agregarRiesgoAPolizaColectivaLoCreaActivo() {
        Poliza colectiva = poliza(TipoPoliza.COLECTIVA, EstadoPoliza.ACTIVA);
        when(polizaRepository.findById(2L)).thenReturn(Optional.of(colectiva));

        RiesgoResponse response = service.agregar(2L,
                new CrearRiesgoRequest("Calle 100 # 8A-55, Bogotá", "Camilo Duarte"));

        assertEquals(EstadoRiesgo.ACTIVO, response.estado());
        assertEquals(2L, response.polizaId());
        verify(riesgoRepository).save(any(Riesgo.class));
        verify(coreClient).notificarEvento("ACTUALIZACION", 2L);
    }

    @Test
    void agregarRiesgoAPolizaIndividualEsRechazado() {
        Poliza individual = poliza(TipoPoliza.INDIVIDUAL, EstadoPoliza.ACTIVA);
        when(polizaRepository.findById(1L)).thenReturn(Optional.of(individual));

        assertThrows(BusinessException.class,
                () -> service.agregar(1L, new CrearRiesgoRequest("Calle 1 # 2-3", "Luis Rojas")));
        verify(riesgoRepository, never()).save(any());
        verifyNoInteractions(coreClient);
    }

    @Test
    void agregarRiesgoAPolizaCanceladaEsRechazado() {
        Poliza cancelada = poliza(TipoPoliza.COLECTIVA, EstadoPoliza.CANCELADA);
        when(polizaRepository.findById(3L)).thenReturn(Optional.of(cancelada));

        assertThrows(BusinessException.class,
                () -> service.agregar(3L, new CrearRiesgoRequest("Calle 1 # 2-3", "Luis Rojas")));
    }

    @Test
    void agregarRiesgoAPolizaInexistenteRetornaNotFound() {
        when(polizaRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class,
                () -> service.agregar(99L, new CrearRiesgoRequest("Calle 1 # 2-3", "Luis Rojas")));
    }

    @Test
    void cancelarRiesgoActivoLoDejaCancelado() {
        Poliza colectiva = poliza(TipoPoliza.COLECTIVA, EstadoPoliza.ACTIVA);
        Riesgo riesgo = new Riesgo();
        riesgo.setId(7L);
        riesgo.setPoliza(colectiva);
        riesgo.setDireccionInmueble("Carrera 15 # 80-45, Bogotá");
        riesgo.setArrendatario("Carlos Ruiz");
        riesgo.setEstado(EstadoRiesgo.ACTIVO);
        when(riesgoRepository.findById(7L)).thenReturn(Optional.of(riesgo));

        RiesgoResponse response = service.cancelar(7L);

        assertEquals(EstadoRiesgo.CANCELADO, response.estado());
        verify(coreClient).notificarEvento("ACTUALIZACION", 2L);
    }

    @Test
    void cancelarRiesgoYaCanceladoEsRechazado() {
        Poliza colectiva = poliza(TipoPoliza.COLECTIVA, EstadoPoliza.ACTIVA);
        Riesgo riesgo = new Riesgo();
        riesgo.setPoliza(colectiva);
        riesgo.setEstado(EstadoRiesgo.CANCELADO);
        when(riesgoRepository.findById(5L)).thenReturn(Optional.of(riesgo));

        assertThrows(BusinessException.class, () -> service.cancelar(5L));
        verifyNoInteractions(coreClient);
    }

    private Poliza poliza(TipoPoliza tipo, EstadoPoliza estado) {
        Poliza poliza = new Poliza();
        poliza.setId(2L);
        poliza.setNumeroPoliza("POL-002");
        poliza.setTipo(tipo);
        poliza.setEstado(estado);
        poliza.setTomador("Inmobiliaria Los Andes");
        poliza.setFechaInicio(LocalDate.of(2026, 1, 15));
        poliza.setFechaFin(LocalDate.of(2027, 1, 15));
        poliza.setVigenciaMeses(12);
        poliza.setCanonMensual(new BigDecimal("4500000.00"));
        poliza.setPrima(new BigDecimal("54000000.00"));
        return poliza;
    }
}
