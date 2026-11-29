package clinica.expediente;

import net.sf.jasperreports.engine.JasperReport;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RecetaServiceTest {

    @Test
    void compilaRecetaJrxmlYGeneraPdfContraPostgresql() throws Exception {
        JasperReport report = RecetaService.obtenerReporteCompilado();
        assertNotNull(report);

        RecetaService service = new RecetaService();
        Path pdf = service.generarPdfTemporal(1);
        try {
            assertTrue(Files.exists(pdf));
            assertTrue(Files.size(pdf) > 0);
        } finally {
            Files.deleteIfExists(pdf);
        }
    }

    @Test
    void rechazaCitaInvalida() {
        RecetaService service = new RecetaService();
        assertThrows(IllegalArgumentException.class, () -> service.generarPdfTemporal(0));
    }
}
