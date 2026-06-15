package br.com.crescer.backend;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class CrescerBackendApplicationTests {

    @Test
    void contextLoads() {
        // Garante que o contexto sobe, o Flyway migra e o mapeamento JPA é válido.
    }
}
