package clinica.expediente;

import clinica.database.JPAUtil;
import jakarta.persistence.EntityManager;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperExportManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperReport;
import org.hibernate.Session;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * Compila y exporta a PDF la receta médica con diagnóstico e indicaciones del paciente.
 */
public class RecetaService {

    private static final String RUTA_JRXML = "/reportes/receta_indicaciones.jrxml";
    private static final String RUTA_LOGO = "/clinica/clinicare-logo-completo.png";

    private static volatile JasperReport reporteCompilado;

    /**
     * Compila el diseño .jrxml de receta médica desde el classpath (con caché en memoria).
     */
    public static JasperReport obtenerReporteCompilado() {
        if (reporteCompilado != null) {
            return reporteCompilado;
        }
        synchronized (RecetaService.class) {
            if (reporteCompilado == null) {
                try (InputStream jrxmlStream = RecetaService.class.getResourceAsStream(RUTA_JRXML)) {
                    if (jrxmlStream == null) {
                        throw new IllegalStateException("No se encontró el diseño de receta: " + RUTA_JRXML);
                    }
                    reporteCompilado = JasperCompileManager.compileReport(jrxmlStream);
                } catch (IOException | JRException ex) {
                    throw new IllegalStateException("No se pudo compilar la receta JasperReports: " + ex.getMessage(), ex);
                }
            }
            return reporteCompilado;
        }
    }

    /**
     * Genera el PDF de receta/indicaciones para la cita indicada en un archivo temporal.
     */
    public Path generarPdfTemporal(int citaId) {
        if (citaId <= 0) {
            throw new IllegalArgumentException("El ID de la cita debe ser mayor que cero.");
        }
        try {
            Path destino = Files.createTempFile("receta_cita_" + citaId + "_", ".pdf");
            generarPdf(citaId, destino);
            return destino;
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo crear el archivo temporal de la receta: " + ex.getMessage(), ex);
        }
    }

    /**
     * Llena la receta con los datos de la consulta en PostgreSQL y la exporta a PDF.
     */
    public void generarPdf(int citaId, Path destino) {
        if (citaId <= 0) {
            throw new IllegalArgumentException("El ID de la cita debe ser mayor que cero.");
        }
        if (destino == null) {
            throw new IllegalArgumentException("La ruta de destino es obligatoria.");
        }

        JasperReport jasperReport = obtenerReporteCompilado();

        try (EntityManager em = JPAUtil.getEntityManager()) {
            Session session = em.unwrap(Session.class);
            session.doWork(connection -> {
                try (InputStream logoStream = RecetaService.class.getResourceAsStream(RUTA_LOGO)) {
                    Map<String, Object> parametros = new HashMap<>();
                    parametros.put("citaId", citaId);
                    if (logoStream != null) {
                        parametros.put("logo", logoStream);
                    }
                    JasperPrint jasperPrint = JasperFillManager.fillReport(jasperReport, parametros, connection);
                    JasperExportManager.exportReportToPdfFile(jasperPrint, destino.toAbsolutePath().toString());
                } catch (IOException | JRException ex) {
                    throw new IllegalStateException("No se pudo generar el PDF de la receta: " + ex.getMessage(), ex);
                }
            });
        }
    }
}
