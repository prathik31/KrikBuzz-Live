package com.krikbuzz.auth.controller;

import com.krikbuzz.auth.dto.WebSocketTicketResponse;
import com.krikbuzz.auth.service.WebSocketTicketService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class WebSocketTicketController {
    private final WebSocketTicketService ticketService;

    public WebSocketTicketController(WebSocketTicketService ticketService) {
        this.ticketService = ticketService;
    }

    @PostMapping("/ws-ticket")
    public WebSocketTicketResponse issueTicket(Authentication authentication) {
        return ticketService.issue(authentication);
    }
}
