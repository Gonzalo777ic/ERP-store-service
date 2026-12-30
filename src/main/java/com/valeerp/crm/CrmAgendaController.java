package com.valeerp.crm;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/crm")
public class CrmAgendaController {

    private final CrmAgendaService agendaService;

    public CrmAgendaController(CrmAgendaService agendaService) {
        this.agendaService = agendaService;
    }

    @GetMapping("/activities/agenda")
    public ActivityAgendaResponse agenda(@RequestParam(required = false) String zone) {
        return agendaService.agenda(zone);
    }
}
