package com.tomato.eval;

import com.tomato.eval.EvalDtos.CreateActorsRequest;
import com.tomato.eval.EvalDtos.CreateActorsResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Test hook for the automated evaluation. The endpoint only exists when EVAL_ENABLED=true. */
@RestController
@RequestMapping("/api/eval")
@ConditionalOnProperty("app.eval.enabled")
@SecurityRequirements // no token needed
public class EvalController {

    private final EvalService evalService;

    public EvalController(EvalService evalService) {
        this.evalService = evalService;
    }

    @PostMapping("/actors")
    public CreateActorsResponse createActors(@Valid @RequestBody CreateActorsRequest request) {
        return evalService.createActors(request);
    }
}
