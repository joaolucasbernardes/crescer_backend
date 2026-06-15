package br.com.crescer.backend.common.web;

import java.time.Instant;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoint mínimo de verificação de vida da API. Não expõe nada sensível;
 * serve para smoke test e checagem de roteamento da versão v1.
 */
@RestController
@RequestMapping("/api/v1")
public class HealthPingController {

    @GetMapping("/ping")
    public Map<String, Object> ping() {
        return Map.of(
                "service", "crescer-backend",
                "status", "ok",
                "time", Instant.now().toString());
    }
}
