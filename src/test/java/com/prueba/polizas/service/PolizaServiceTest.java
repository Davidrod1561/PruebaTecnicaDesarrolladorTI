package com.prueba.polizas.service;

import com.prueba.polizas.dto.CrearPolizaRequest;
import com.prueba.polizas.dto.PolizaResponse;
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
import org.mockito.ArgumentCaptor;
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
class PolizaServiceTest {

    private static final BigDecimal IPC_POR_DEFECTO = new BigDecimal("5.2");

    @Mock
    private PolizaRepository polizaRepository;

    @Mock
    private RiesgoRepository riesgoRepository;

    @Mock
    private CoreClient coreClient;

    private PolizaService service;

    @BeforeEach
    void setUp() {
        service = new PolizaService(polizaRepository, riesgoRepository, coreClient, IPC_POR_DEFECTO);
    }

    @Test
    void crearPolizaIndividualCreaSuRiesgoYCalculaLaPrima() {
        when(polizaRepository.save(any(Poliza.class))).thenAnswer(invocation -> {
            Poliza guardada = invocation.getArgument(0);
            guardada.setId(100L);
            return guardada;
        });
        CrearPolizaRequest request = new CrearPolizaRequest(TipoPoliza.INDIVIDUAL, "Laura Peña",
                LocalDate.of(2026, 8, 1), 12, new BigDecimal("1500000"), "Calle 50 # 10-20, Bogotá");

        PolizaResponse response = service.crear(request);

        assertEquals("POL-100", response.numeroPoliza());
        assertEquals(EstadoPoliza.ACTIVA, response.estado());
        assertEquals(new BigDecimal("18000000.00"), response.prima());
        assertEquals(LocalDate.of(2027, 8, 1), response.fechaFin());
        assertEquals(1, response.cantidadRiesgos());

        ArgumentCaptor<Poliza> captor = ArgumentCaptor.forClass(Poliza.class);
        verify(polizaRepository).save(captor.capture());
        Riesgo riesgo = captor.getValue().getRiesgos().get(0);
        assertEquals("Laura Peña", riesgo.getArrendatario());
        assertEquals(EstadoRiesgo.ACTIVO, riesgo.getEstado());

        verify(coreClient).notificarEvento("CREACION", 100L);
    }

    @Test
    void crearPolizaIndividualSinDireccionDeInmuebleFalla() {
        CrearPolizaRequest request = new CrearPolizaRequest(TipoPoliza.INDIVIDUAL, "Laura Peña",
                LocalDate.of(2026, 8, 1), 12, new BigDecimal("1500000"), "   ");

        assertThrows(BusinessException.class, () -> service.crear(request));
        verify(polizaRepository, never()).save(any());
        verifyNoInteractions(coreClient);
    }

    @Test
    void crearPolizaColectivaNaceSinRiesgos() {
        when(polizaRepository.save(any(Poliza.class))).thenAnswer(invocation -> {
            Poliza guardada = invocation.getArgument(0);
            guardada.setId(101L);
            return guardada;
        });
        CrearPolizaRequest request = new CrearPolizaRequest(TipoPoliza.COLECTIVA, "Inmobiliaria Nueva",
                LocalDate.of(2026, 9, 1), 6, new BigDecimal("3000000"), null);

        PolizaResponse response = service.crear(request);

        assertEquals(0, response.cantidadRiesgos());
        assertEquals(new BigDecimal("18000000.00"), response.prima());
        verify(coreClient).notificarEvento("CREACION", 101L);
    }

    @Test
    void renovarAplicaIpcExtiendeVigenciaYCambiaEstado() {
        Poliza poliza = polizaIndividualActiva();
        when(polizaRepository.findById(1L)).thenReturn(Optional.of(poliza));

        PolizaResponse response = service.renovar(1L, new BigDecimal("10"));

        assertEquals(new BigDecimal("1100000.00"), response.canonMensual());
        assertEquals(new BigDecimal("13200000.00"), response.prima());
        assertEquals(EstadoPoliza.RENOVADA, response.estado());
        assertEquals(LocalDate.of(2027, 3, 1), response.fechaInicio());
        assertEquals(LocalDate.of(2028, 3, 1), response.fechaFin());
        verify(coreClient).notificarEvento("RENOVACION", 1L);
    }

    @Test
    void renovarSinIpcExplicitoUsaElValorPorDefecto() {
        Poliza poliza = polizaIndividualActiva();
        when(polizaRepository.findById(1L)).thenReturn(Optional.of(poliza));

        PolizaResponse response = service.renovar(1L, null);

        assertEquals(new BigDecimal("1052000.00"), response.canonMensual());
        assertEquals(new BigDecimal("12624000.00"), response.prima());
    }

    @Test
    void noSePuedeRenovarUnaPolizaCancelada() {
        Poliza poliza = polizaIndividualActiva();
        poliza.setEstado(EstadoPoliza.CANCELADA);
        when(polizaRepository.findById(1L)).thenReturn(Optional.of(poliza));

        assertThrows(BusinessException.class, () -> service.renovar(1L, null));
        verify(polizaRepository, never()).save(any());
        verifyNoInteractions(coreClient);
    }

    @Test
    void renovarPolizaInexistenteRetornaNotFound() {
        when(polizaRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.renovar(99L, null));
    }

    @Test
    void cancelarPolizaCancelaTodosSusRiesgos() {
        Poliza poliza = polizaColectivaConDosRiesgos();
        when(polizaRepository.findById(2L)).thenReturn(Optional.of(poliza));

        PolizaResponse response = service.cancelar(2L);

        assertEquals(EstadoPoliza.CANCELADA, response.estado());
        poliza.getRiesgos().forEach(riesgo -> assertEquals(EstadoRiesgo.CANCELADO, riesgo.getEstado()));
        verify(coreClient).notificarEvento("CANCELACION", 2L);
    }

    @Test
    void noSePuedeCancelarUnaPolizaYaCancelada() {
        Poliza poliza = polizaIndividualActiva();
        poliza.setEstado(EstadoPoliza.CANCELADA);
        when(polizaRepository.findById(1L)).thenReturn(Optional.of(poliza));

        assertThrows(BusinessException.class, () -> service.cancelar(1L));
        verifyNoInteractions(coreClient);
    }

    private Poliza polizaIndividualActiva() {
        Poliza poliza = new Poliza();
        poliza.setId(1L);
        poliza.setNumeroPoliza("POL-001");
        poliza.setTipo(TipoPoliza.INDIVIDUAL);
        poliza.setEstado(EstadoPoliza.ACTIVA);
        poliza.setTomador("Juan Pérez");
        poliza.setFechaInicio(LocalDate.of(2026, 3, 1));
        poliza.setFechaFin(LocalDate.of(2027, 3, 1));
        poliza.setVigenciaMeses(12);
        poliza.setCanonMensual(new BigDecimal("1000000.00"));
        poliza.setPrima(new BigDecimal("12000000.00"));
        poliza.getRiesgos().add(riesgoActivo(poliza));
        return poliza;
    }

    private Poliza polizaColectivaConDosRiesgos() {
        Poliza poliza = new Poliza();
        poliza.setId(2L);
        poliza.setNumeroPoliza("POL-002");
        poliza.setTipo(TipoPoliza.COLECTIVA);
        poliza.setEstado(EstadoPoliza.ACTIVA);
        poliza.setTomador("Inmobiliaria Los Andes");
        poliza.setFechaInicio(LocalDate.of(2026, 1, 15));
        poliza.setFechaFin(LocalDate.of(2027, 1, 15));
        poliza.setVigenciaMeses(12);
        poliza.setCanonMensual(new BigDecimal("4500000.00"));
        poliza.setPrima(new BigDecimal("54000000.00"));
        poliza.getRiesgos().add(riesgoActivo(poliza));
        poliza.getRiesgos().add(riesgoActivo(poliza));
        return poliza;
    }

    private Riesgo riesgoActivo(Poliza poliza) {
        Riesgo riesgo = new Riesgo();
        riesgo.setPoliza(poliza);
        riesgo.setDireccionInmueble("Calle 10 # 5-23, Bogotá");
        riesgo.setArrendatario("Juan Pérez");
        riesgo.setEstado(EstadoRiesgo.ACTIVO);
        return riesgo;
    }
}
