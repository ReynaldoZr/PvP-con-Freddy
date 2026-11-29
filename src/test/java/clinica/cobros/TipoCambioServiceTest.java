package clinica.cobros;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TipoCambioServiceTest {

    @Test
    void extraeTasaNioDesdeJsonValido() {
        String json = """
                {
                  "result": "success",
                  "base_code": "USD",
                  "rates": {
                    "USD": 1,
                    "NIO": 36.6245,
                    "EUR": 0.92
                  }
                }
                """;

        Optional<BigDecimal> tasa = TipoCambioService.parsearTasaNio(json);
        assertTrue(tasa.isPresent());
        assertEquals(new BigDecimal("36.6245"), tasa.get());
    }

    @Test
    void rechazaJsonSinTasaNioOVacio() {
        assertTrue(TipoCambioService.parsearTasaNio("").isEmpty());
        assertTrue(TipoCambioService.parsearTasaNio("{\"rates\":{\"EUR\":0.92}}").isEmpty());
    }
}
