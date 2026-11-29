package clinica.citas;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FeriadosServiceTest {

    @Test
    void extraeFeriadosDesdeJsonDeNagerDate() {
        String json = """
                [
                  {"date":"2026-12-08","localName":"Inmaculada Concepción de María","name":"Immaculate Conception"},
                  {"date":"2026-12-25","localName":"Navidad","name":"Christmas Day"}
                ]
                """;

        Map<LocalDate, String> feriados = FeriadosService.parsearFeriados(json);
        assertEquals(2, feriados.size());
        assertEquals("Inmaculada Concepción de María", feriados.get(LocalDate.of(2026, 12, 8)));
        assertEquals("Navidad", feriados.get(LocalDate.of(2026, 12, 25)));
    }

    @Test
    void devuelveMapaVacioConJsonVacioOInvalido() {
        assertTrue(FeriadosService.parsearFeriados("").isEmpty());
        assertTrue(FeriadosService.parsearFeriados("[]").isEmpty());
    }
}
