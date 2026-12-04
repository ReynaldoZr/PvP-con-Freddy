package clinica.cobros;

import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.stage.Window;
import net.sf.jasperreports.engine.JasperPrint;

import java.awt.Desktop;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Path;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Optional;

/** Recepción abre esta pantalla pasando el ID de la cita seleccionada. */
public class CobrosController {
    @FXML private Button btnRegistrarCobro;
    @FXML private Button btnGenerarReporte;
    @FXML private TextField txtConcepto;
    @FXML private TextField txtImporte;
    @FXML private DatePicker dpFecha;
    @FXML private TableView<CobroDiarioItem> tablaCobros;
    @FXML private TableColumn<CobroDiarioItem, Object> colFechaHora;
    @FXML private TableColumn<CobroDiarioItem, String> colConcepto;
    @FXML private TableColumn<CobroDiarioItem, BigDecimal> colImporte;
    @FXML private Label lblTotal;
    @FXML private Label lblTotalUsd;
    @FXML private Label lblEstado;

    private CobrosService cobrosService;
    private final ReporteCobrosService reporteCobrosService = new ReporteCobrosService();
    private final TipoCambioService tipoCambioService = new TipoCambioService();
    private int citaId;
    private BigDecimal totalActual = BigDecimal.ZERO;
    private BigDecimal tasaCambioUsd;
    private boolean consultaTasaIniciada;
    private final NumberFormat formatoMoneda = NumberFormat.getCurrencyInstance(new Locale("es", "NI"));
    private final NumberFormat formatoUsd = NumberFormat.getCurrencyInstance(Locale.US);

    @FXML
    private void initialize() {
        colFechaHora.setCellValueFactory(new PropertyValueFactory<>("registradoEn"));
        colConcepto.setCellValueFactory(new PropertyValueFactory<>("concepto"));
        colImporte.setCellValueFactory(new PropertyValueFactory<>("importe"));
        dpFecha.setValue(LocalDate.now());
    }

    /** Llamar tras cargar el FXML con el ID de la cita seleccionada. */
    public void configurar(int citaId) {
        this.cobrosService = new CobrosService();
        this.citaId = citaId;
        // Sin cita seleccionada solo se habilita la consulta diaria y el reporte PDF.
        btnRegistrarCobro.setDisable(citaId <= 0);
        txtConcepto.setDisable(citaId <= 0);
        txtImporte.setDisable(citaId <= 0);
        cargarCobrosDelDia();
        if (citaId <= 0) mostrarEstado("Seleccione una cita en la agenda para registrar un cobro.");
    }

    @FXML
    private void registrarCobro() {
        if (cobrosService == null) {
            mostrarEstado("No se configuró la conexión de cobros.");
            return;
        }
        try {
            BigDecimal importe = new BigDecimal(txtImporte.getText().trim());
            cobrosService.registrarCobroDeCita(citaId, txtConcepto.getText(), importe);
            txtConcepto.clear();
            txtImporte.clear();
            dpFecha.setValue(LocalDate.now());
            mostrarEstado("Cobro registrado correctamente.");
            cargarCobrosDelDia();
        } catch (NumberFormatException ex) {
            mostrarEstado("Escriba un importe válido. Ejemplo: 350.00");
        } catch (RuntimeException ex) {
            mostrarEstado(ex.getMessage() == null ? "No se pudo registrar el cobro." : ex.getMessage());
        }
    }

    @FXML
    private void cargarCobrosDelDia() {
        if (cobrosService == null) return;
        LocalDate fecha = dpFecha.getValue() == null ? LocalDate.now() : dpFecha.getValue();
        try {
            var filas = cobrosService.listarCobrosDelDia(fecha);
            tablaCobros.setItems(FXCollections.observableArrayList(filas));
            BigDecimal total = filas.stream().map(CobroDiarioItem::getImporte)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            this.totalActual = total;
            lblTotal.setText("Total: " + formatoMoneda.format(total));
            actualizarEquivalenteUsd();
        } catch (RuntimeException ex) {
            mostrarEstado("No se pudieron cargar los cobros: " + ex.getMessage());
        }
    }

    @FXML
    private void generarReportePdf() {
        LocalDate fecha = dpFecha.getValue() == null ? LocalDate.now() : dpFecha.getValue();
        if (btnGenerarReporte != null) {
            btnGenerarReporte.setDisable(true);
        }
        mostrarEstado("Cargando vista previa del reporte para " + fecha + "...");

        Task<JasperPrint> tareaPreview = new Task<>() {
            @Override
            protected JasperPrint call() {
                return reporteCobrosService.llenarReporte(fecha);
            }
        };
        tareaPreview.setOnSucceeded(e -> {
            if (btnGenerarReporte != null) {
                btnGenerarReporte.setDisable(false);
            }
            JasperPrint jasperPrint = tareaPreview.getValue();
            Window owner = btnGenerarReporte != null && btnGenerarReporte.getScene() != null
                    ? btnGenerarReporte.getScene().getWindow()
                    : null;
            mostrarEstado("Vista previa lista para " + fecha + ".");
            ReportePreviewDialog.mostrar(
                    owner,
                    "Vista previa — Cobros del día (" + fecha + ")",
                    jasperPrint,
                    () -> exportarYAbrirPdf(jasperPrint, fecha)
            );
        });
        tareaPreview.setOnFailed(e -> {
            if (btnGenerarReporte != null) {
                btnGenerarReporte.setDisable(false);
            }
            Throwable error = tareaPreview.getException();
            String detalle = error != null && error.getMessage() != null
                    ? error.getMessage()
                    : "No se pudo cargar la vista previa del reporte.";
            mostrarEstado(detalle);
        });

        Thread hilo = new Thread(tareaPreview, "clinica-jasper-preview");
        hilo.setDaemon(true);
        hilo.start();
    }

    private void exportarYAbrirPdf(JasperPrint jasperPrint, LocalDate fecha) {
        if (btnGenerarReporte != null) {
            btnGenerarReporte.setDisable(true);
        }
        mostrarEstado("Generando reporte PDF de cobros para " + fecha + "...");

        Task<Path> tarea = new Task<>() {
            @Override
            protected Path call() {
                return reporteCobrosService.exportarPdfTemporal(jasperPrint, fecha);
            }
        };
        tarea.setOnSucceeded(e -> {
            if (btnGenerarReporte != null) {
                btnGenerarReporte.setDisable(false);
            }
            abrirPdfEnSistema(tarea.getValue());
        });
        tarea.setOnFailed(e -> {
            if (btnGenerarReporte != null) {
                btnGenerarReporte.setDisable(false);
            }
            Throwable error = tarea.getException();
            String detalle = error != null && error.getMessage() != null
                    ? error.getMessage()
                    : "No se pudo generar el reporte PDF.";
            mostrarEstado(detalle);
        });

        Thread hilo = new Thread(tarea, "clinica-jasper-pdf");
        hilo.setDaemon(true);
        hilo.start();
    }

    private void abrirPdfEnSistema(Path pdf) {
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
            try {
                Desktop.getDesktop().open(pdf.toFile());
                mostrarEstado("Reporte PDF generado: " + pdf.toAbsolutePath());
                return;
            } catch (IOException ex) {
                mostrarEstado("PDF generado en: " + pdf.toAbsolutePath() + " (no se pudo abrir automáticamente).");
                return;
            }
        }
        mostrarEstado("PDF generado en: " + pdf.toAbsolutePath());
    }

    private void actualizarEquivalenteUsd() {
        if (lblTotalUsd == null) return;
        if (tasaCambioUsd != null) {
            BigDecimal equivalente = totalActual.divide(tasaCambioUsd, 2, RoundingMode.HALF_UP);
            lblTotalUsd.setText(String.format(Locale.US,
                    "Equivalente API: ≈ %s USD (1 USD = C$ %.2f)",
                    formatoUsd.format(equivalente), tasaCambioUsd));
            return;
        }
        if (consultaTasaIniciada) return;
        consultaTasaIniciada = true;
        lblTotalUsd.setText("Equivalente API: consultando tipo de cambio...");

        Task<Optional<BigDecimal>> tarea = new Task<>() {
            @Override
            protected Optional<BigDecimal> call() {
                return tipoCambioService.obtenerTasaUsdANio();
            }
        };
        tarea.setOnSucceeded(e -> {
            Optional<BigDecimal> resultado = tarea.getValue();
            if (resultado.isPresent()) {
                tasaCambioUsd = resultado.get();
                actualizarEquivalenteUsd();
            } else {
                lblTotalUsd.setText("Equivalente USD no disponible (sin conexión a API)");
            }
        });
        tarea.setOnFailed(e -> lblTotalUsd.setText("Equivalente USD no disponible (sin conexión a API)"));

        Thread hilo = new Thread(tarea, "clinica-api-tipo-cambio");
        hilo.setDaemon(true);
        hilo.start();
    }
    private void mostrarEstado(String mensaje) {
        if (lblEstado != null) lblEstado.setText(mensaje);
    }
}
