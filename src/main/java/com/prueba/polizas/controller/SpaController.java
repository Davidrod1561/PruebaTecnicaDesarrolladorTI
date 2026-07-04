package com.prueba.polizas.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Reenvía las rutas del front Angular al index.html para que la SPA
 * funcione también al recargar el navegador (deep links).
 */
@Controller
public class SpaController {

    @GetMapping({"/login", "/panel"})
    public String index() {
        return "forward:/index.html";
    }
}
