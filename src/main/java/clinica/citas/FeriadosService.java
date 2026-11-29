package clinica.citas;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Consulta feriados nacionales de Nicaragua desde la API pública Nager.Date.
 */
public class FeriadosService {

    private static final String URL_BASE = "https://date.nager.at/api/v3/PublicHolidays/%d/NI";
    private static final Duration TIMEOUT = Duration.ofSeconds(5);
    private static final Pattern PATRON_FERIADO = Pattern.compile(
            "\\{[^}]*\"date\"\\s*:\\s*\"(\\d{4}-\\d{2}-\\d{2})\"[^}]*\"localName\"\\s*:\\s*\"([^\"]+)\""
    );

    private final HttpClient httpClient;
    private final Map<Integer, Map<LocalDate, String>> cachePorAnio = new ConcurrentHashMap<>();

    public FeriadosService() {
        this(HttpClient.newBuilder().connectTimeout(TIMEOUT).build());
    }

    FeriadosService(HttpClient httpClient) {
        this.httpClient = httpClient;
    }

    /**
     * Devuelve el nombre del feriado si la fecha corresponde a un feriado nacional en Nicaragua.
     */
    public Optional<String> buscarFeriado(LocalDate fecha) {
        if (fecha == null) {
            return Optional.empty();
        }
        Map<LocalDate, String> feriadosAnio = cachePorAnio.get(fecha.getYear());
        if (feriadosAnio == null) {
            feriadosAnio = consultarFeriadosDelAnio(fecha.getYear());
            if (feriadosAnio == null) {
                return Optional.empty();
            }
            cachePorAnio.put(fecha.getYear(), feriadosAnio);
        }
        return Optional.ofNullable(feriadosAnio.get(fecha));
    }

    private Map<LocalDate, String> consultarFeriadosDelAnio(int anio) {
        try {
            URI uri = URI.create(String.format(URL_BASE, anio));
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .timeout(TIMEOUT)
                    .header("Accept", "application/json")
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                return null;
            }
            return parsearFeriados(response.body());
        } catch (IOException ex) {
            return null;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return null;
        }
    }

    /**
     * Extrae un mapa fecha -> nombre local desde el arreglo JSON de Nager.Date.
     */
    public static Map<LocalDate, String> parsearFeriados(String json) {
        if (json == null || json.isBlank()) {
            return Collections.emptyMap();
        }
        Map<LocalDate, String> resultado = new HashMap<>();
        Matcher matcher = PATRON_FERIADO.matcher(json);
        while (matcher.find()) {
            LocalDate fecha = LocalDate.parse(matcher.group(1));
            String nombre = decodificarBasico(matcher.group(2));
            resultado.put(fecha, nombre);
        }
        return resultado;
    }

    private static String decodificarBasico(String texto) {
        return texto.replace("\\/", "/").replace("\\\"", "\"");
    }
}
