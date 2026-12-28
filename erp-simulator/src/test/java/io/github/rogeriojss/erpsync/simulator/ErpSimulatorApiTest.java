package io.github.rogeriojss.erpsync.simulator;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

@SpringBootTest(properties = {"simulator.catalog-size=30", "simulator.change-interval=1h"})
@AutoConfigureMockMvc
class ErpSimulatorApiTest {

    @Autowired
    private MockMvcTester mvc;

    @BeforeEach
    void clearFaults() {
        assertThat(mvc.delete().uri("/admin/faults")).hasStatus(204);
    }

    @Test
    void returnsAPageAndTheCursorToTheNextOne() {
        MvcTestResult response = get("/api/books?size=20");

        assertThat(response).hasStatusOk();
        assertThat(response).bodyJson().extractingPath("$.items.length()").isEqualTo(20);
        assertThat(response).bodyJson().extractingPath("$.nextCursor").asString().isNotBlank();
    }

    @Test
    void returnsNoCursorOnTheLastPage() {
        assertThat(get("/api/books?size=30")).bodyJson().extractingPath("$.nextCursor").isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"cursor=invalid", "size=0", "size=1001", "updatedSince=yesterday"})
    void rejectsInvalidParameters(String query) {
        assertThat(get("/api/books?" + query))
                .hasStatus(400)
                .hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void failsOnlyTheConfiguredNumberOfRequests() {
        configureFaults("""
                {"failNextRequests": 2}
                """);

        assertThat(get("/api/books")).hasStatus(500);
        assertThat(get("/api/books")).hasStatus(500);
        assertThat(get("/api/books")).hasStatusOk();
    }

    @Test
    void delaysTheAnswer() {
        configureFaults("""
                {"delayMillis": 300}
                """);

        long start = System.nanoTime();
        assertThat(get("/api/books?size=1")).hasStatusOk();

        assertThat(Duration.ofNanos(System.nanoTime() - start)).isGreaterThanOrEqualTo(Duration.ofMillis(300));
    }

    @Test
    void omitsTheConfiguredBooks() {
        configureFaults("""
                {"omittedSkus": ["BK-000001"]}
                """);

        assertThat(get("/api/books?size=30")).bodyJson().extractingPath("$.items.length()").isEqualTo(29);
    }

    @Test
    void sendsTheConfiguredBooksWithoutPrice() {
        configureFaults("""
                {"pricelessSkus": ["BK-000001"]}
                """);

        MvcTestResult response = get("/api/books?size=2");

        assertThat(response).bodyJson().extractingPath("$.items[0].price").isNull();
        assertThat(response).bodyJson().extractingPath("$.items[1].price").isNotNull();
    }

    @Test
    void rejectsInvalidFaultSettings() {
        assertThat(putFaults("""
                {"delayMillis": -1}
                """)).hasStatus(400);
    }

    @Test
    void changesBooksOnDemand() {
        assertThat(mvc.post().uri("/admin/changes?amount=5"))
                .hasStatusOk()
                .bodyJson().extractingPath("$.length()").isEqualTo(5);
    }

    private MvcTestResult get(String uri) {
        return mvc.get().uri(uri).exchange();
    }

    private void configureFaults(String json) {
        assertThat(putFaults(json)).hasStatusOk();
    }

    private MvcTestResult putFaults(String json) {
        return mvc.put().uri("/admin/faults").contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }
}
