package clinica.cobros;

import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperReport;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReporteCobrosServiceTest {

    @Test
    void compilaDisenoJrxmlYGeneraPdfContraPostgresql() throws Exception {
        JasperReport report = ReporteCobrosService.obtenerReporteCompilado();
        assertNotNull(report);

        ReporteCobrosService service = new ReporteCobrosService();
        JasperPrint jasperPrint = service.llenarReporte(LocalDate.now());
        assertNotNull(jasperPrint);
        assertTrue(!jasperPrint.getPages().isEmpty());

        Path pdf = service.exportarPdfTemporal(jasperPrint, LocalDate.now());
        try {
            assertTrue(Files.exists(pdf));
            assertTrue(Files.size(pdf) > 0);
        } finally {
            Files.deleteIfExists(pdf);
        }
    }

    @Test
    void rechazaFechaNula() {
        ReporteCobrosService service = new ReporteCobrosService();
        assertThrows(NullPointerException.class, () -> service.generarPdfTemporal(null));
    }
}
