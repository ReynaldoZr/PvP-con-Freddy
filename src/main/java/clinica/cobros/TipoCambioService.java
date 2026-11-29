package clinica.cobros;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Consulta la tasa de cambio USD -> NIO desde una API REST pública en JSON.
 */
public class TipoCambioService {

    private static final URI ENDPOINT_USD = URI.create("https://open.er-api.com/v6/latest/USD");
    private static final Duration TIMEOUT = Duration.ofSeconds(5);
    private static final Pattern PATRON_NIO = Pattern.compile(
            "\"rates\"\\s*:\\s*\\{[^}]*\"NIO\"\\s*:\\s*([0-9]+(?:\\.[0-9]+)?)"
    );

    private final HttpClient httpClient;
    private volatile BigDecimal tasaCacheada;

    public TipoCambioService() {
        this(HttpClient.newBuilder().connectTimeout(TIMEOUT).build());
    }

    TipoCambioService(HttpClient httpClient) {
        this.httpClient = httpClient;
    }

    /**
     * Obtiene la tasa actual USD -> NIO (con caché en memoria por sesión).
     */
    public Optional<BigDecimal> obtenerTasaUsdANio() {
        if (tasaCacheada != null) {
            return Optional.of(tasaCacheada);
        }
        try {
            HttpRequest request = HttpRequest.newBuilder(ENDPOINT_USD)
                    .timeout(TIMEOUT)
                    .header("Accept", "application/json")
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                return Optional.empty();
            }
            Optional<BigDecimal> tasa = parsearTasaNio(response.body());
            tasa.ifPresent(valor -> tasaCacheada = valor);
            return tasa;
        } catch (IOException ex) {
            return Optional.empty();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        }
    }

    /**
     * Extrae la tasa NIO desde el JSON devuelto por open.er-api.com.
     */
    public static Optional<BigDecimal> parsearTasaNio(String json) {
        if (json == null || json.isBlank()) {
            return Optional.empty();
        }
        Matcher matcher = PATRON_NIO.matcher(json);
        if (!matcher.find()) {
            return Optional.empty();
        }
        try {
            BigDecimal tasa = new BigDecimal(matcher.group(1));
            return tasa.compareTo(BigDecimal.ZERO) > 0 ? Optional.of(tasa) : Optional.empty();
        } catch (NumberFormatException ex) {
            return Optional.empty();
        }
    }
}
