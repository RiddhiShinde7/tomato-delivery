package com.tomato.support;

import com.tomato.auth.CurrentUser;
import com.tomato.support.SupportDtos.AskRequest;
import com.tomato.support.SupportDtos.AskResponse;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SupportController {

    private final SupportService supportService;

    public SupportController(SupportService supportService) {
        this.supportService = supportService;
    }

    /** Answers questions such as "where is my order?" and "why is it late?". */
    @PostMapping("/api/support/ask")
    public AskResponse ask(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AskRequest request) {
        return supportService.ask(CurrentUser.from(jwt), request);
    }
}
