package ma.kochini.nutrition.off;

import java.net.http.HttpClient;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Thin HTTP client for the two Open Food Facts APIs we use. Failures come back as empty results, never as errors. */
@Component
public class OpenFoodFactsClient {
    private static final Logger log = LoggerFactory.getLogger(OpenFoodFactsClient.class);

    private final RestClient products;
    private final RestClient search;

    @Autowired // the other constructor is for tests; Spring must use this one
    public OpenFoodFactsClient(OffProperties props, RestClient.Builder builder) {
        HttpClient http = HttpClient.newBuilder().connectTimeout(props.timeout()).followRedirects(HttpClient.Redirect.NORMAL).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(props.timeout());
        RestClient.Builder base = builder.clone().requestFactory(factory).defaultHeader(HttpHeaders.USER_AGENT, props.userAgent());
        this.products = base.clone().baseUrl(props.productUrl()).build();
        this.search = base.clone().baseUrl(props.searchUrl()).build();
    }

    /** For tests: clients bound to a mock server. */
    OpenFoodFactsClient(RestClient products, RestClient search) {
        this.products = products;
        this.search = search;
    }

    /** Barcodes of the best matches for a free-text query. */
    public List<String> searchBarcodes(String query, int size) {
        try {
            OffProduct.SearchResponse res = search.get()
                    .uri(u -> u.path("/search").queryParam("q", query).queryParam("page_size", size).queryParam("fields", "code").build())
                    .retrieve().body(OffProduct.SearchResponse.class);
            if (res == null || res.hits() == null) return List.of();
            return res.hits().stream().map(OffProduct.Hit::code).filter(OffMapper::isBarcode).distinct().limit(size).toList();
        } catch (RestClientException e) {
            log.warn("Open Food Facts search failed for '{}': {}", query, e.getMessage());
            return List.of();
        }
    }

    public Optional<OffProduct> product(String barcode) {
        if (!OffMapper.isBarcode(barcode)) return Optional.empty();
        try {
            OffProduct.Envelope env = products.get()
                    .uri(u -> u.path("/api/v2/product/{code}").queryParam("fields", OffProduct.FIELDS).build(barcode))
                    .retrieve().body(OffProduct.Envelope.class);
            if (env == null || env.product() == null || Integer.valueOf(0).equals(env.status())) return Optional.empty();
            return Optional.of(env.product());
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        } catch (RestClientException e) {
            log.warn("Open Food Facts product {} failed: {}", barcode, e.getMessage());
            return Optional.empty();
        }
    }
}
