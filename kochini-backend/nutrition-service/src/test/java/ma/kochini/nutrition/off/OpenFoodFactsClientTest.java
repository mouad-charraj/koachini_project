package ma.kochini.nutrition.off;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class OpenFoodFactsClientTest {

    /** Regression: with two constructors Spring needs @Autowired on the right one, or the service does not start. */
    @Test
    void springCanCreateTheClient() {
        new org.springframework.boot.test.context.runner.ApplicationContextRunner()
                .withBean(OffProperties.class, () -> new OffProperties(true, "https://w", "https://s", "ua", java.time.Duration.ofSeconds(1),
                        true, 6, false, 0, java.util.List.of(), 1, java.time.Duration.ZERO))
                .withBean(RestClient.Builder.class, RestClient::builder)
                .withBean(OpenFoodFactsClient.class)
                .run(ctx -> assertThat(ctx).hasNotFailed().hasSingleBean(OpenFoodFactsClient.class));
    }

    private static final String UA = "KochiniTest/1.0";

    private RestClient.Builder builder(String base) {
        return RestClient.builder().baseUrl(base).defaultHeader("User-Agent", UA);
    }

    @Test
    void searchReturnsOnlyValidBarcodes() {
        RestClient.Builder b = builder("https://search.test");
        MockRestServiceServer server = MockRestServiceServer.bindTo(b).build();
        server.expect(requestTo(org.hamcrest.Matchers.startsWith("https://search.test/search")))
                .andExpect(queryParam("q", "greek%20yogurt"))
                .andExpect(header("User-Agent", UA))
                .andRespond(withSuccess("""
                        {"hits":[{"code":"9310653103609"},{"code":"bad"},{"code":"9310653103609"},{"code":"3017624010701"}]}""",
                        MediaType.APPLICATION_JSON));
        OpenFoodFactsClient client = new OpenFoodFactsClient(RestClient.create(), b.build());

        assertThat(client.searchBarcodes("greek yogurt", 10)).containsExactly("9310653103609", "3017624010701");
        server.verify();
    }

    @Test
    void searchFailureIsAnEmptyResult() {
        RestClient.Builder b = builder("https://search.test");
        MockRestServiceServer server = MockRestServiceServer.bindTo(b).build();
        server.expect(requestTo(org.hamcrest.Matchers.startsWith("https://search.test/search"))).andRespond(withServerError());
        OpenFoodFactsClient client = new OpenFoodFactsClient(RestClient.create(), b.build());
        assertThat(client.searchBarcodes("oats", 5)).isEmpty();
    }

    @Test
    void productIsReadAndMissingProductIsEmpty() {
        RestClient.Builder b = builder("https://world.test");
        MockRestServiceServer server = MockRestServiceServer.bindTo(b).build();
        server.expect(requestTo(org.hamcrest.Matchers.startsWith("https://world.test/api/v2/product/3017624010701")))
                .andRespond(withSuccess("""
                        {"status":1,"product":{"code":"3017624010701","product_name":"Spread","nutriments":{"energy-kcal_100g":539}}}""",
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo(org.hamcrest.Matchers.startsWith("https://world.test/api/v2/product/00000000")))
                .andRespond(withStatus(HttpStatus.NOT_FOUND).contentType(MediaType.APPLICATION_JSON).body("{\"status\":0}"));
        OpenFoodFactsClient client = new OpenFoodFactsClient(b.build(), RestClient.create());

        assertThat(client.product("3017624010701")).get().extracting(OffProduct::productName).isEqualTo("Spread");
        assertThat(client.product("00000000")).isEmpty();
        assertThat(client.product("not-a-code")).isEmpty(); // never sent
        server.verify();
    }
}
