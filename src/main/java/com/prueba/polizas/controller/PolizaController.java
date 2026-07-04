package com.prueba.polizas.controller;

import com.prueba.polizas.dto.CrearPolizaRequest;
import com.prueba.polizas.dto.CrearRiesgoRequest;
import com.prueba.polizas.dto.PolizaResponse;
import com.prueba.polizas.dto.RenovarRequest;
import com.prueba.polizas.dto.RiesgoResponse;
import com.prueba.polizas.model.EstadoPoliza;
import com.prueba.polizas.model.TipoPoliza;
import com.prueba.polizas.service.PolizaService;
import com.prueba.polizas.service.RiesgoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/polizas")
public class PolizaController {

    private final PolizaService polizaService;
    private final RiesgoService riesgoService;

    public PolizaController(PolizaService polizaService, RiesgoService riesgoService) {
        this.polizaService = polizaService;
        this.riesgoService = riesgoService;
    }

    @GetMapping
    public List<PolizaResponse> listar(@RequestParam(required = false) TipoPoliza tipo,
                                       @RequestParam(required = false) EstadoPoliza estado) {
        return polizaService.listar(tipo, estado);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PolizaResponse crear(@Valid @RequestBody CrearPolizaRequest request) {
        return polizaService.crear(request);
    }

    @GetMapping("/{id}/riesgos")
    public List<RiesgoResponse> listarRiesgos(@PathVariable Long id) {
        return polizaService.listarRiesgos(id);
    }

    @PostMapping("/{id}/renovar")
    public PolizaResponse renovar(@PathVariable Long id,
                                  @Valid @RequestBody(required = false) RenovarRequest request) {
        return polizaService.renovar(id, request != null ? request.ipcPorcentaje() : null);
    }

    @PostMapping("/{id}/cancelar")
    public PolizaResponse cancelar(@PathVariable Long id) {
        return polizaService.cancelar(id);
    }

    @PostMapping("/{id}/riesgos")
    @ResponseStatus(HttpStatus.CREATED)
    public RiesgoResponse agregarRiesgo(@PathVariable Long id,
                                        @Valid @RequestBody CrearRiesgoRequest request) {
        return riesgoService.agregar(id, request);
    }
}
