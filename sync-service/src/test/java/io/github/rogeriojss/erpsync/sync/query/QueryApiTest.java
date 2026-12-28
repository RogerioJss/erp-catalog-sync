package io.github.rogeriojss.erpsync.sync.query;

import static io.github.rogeriojss.erpsync.sync.Books.NOON;
import static io.github.rogeriojss.erpsync.sync.Books.book;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.rogeriojss.erpsync.sync.IntegrationTest;
import io.github.rogeriojss.erpsync.sync.catalog.BookWriter;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

class QueryApiTest extends IntegrationTest {

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private BookWriter writer;

    @BeforeEach
    void saveBooks() {
        writer.saveNewerVersions(
                List.of(book("BK-1", "10.00", NOON), book("BK-2", "20.00", NOON), book("BK-3", "30.00", NOON)));
    }

    @Test
    void findsABookByItsCode() {
        MvcTestResult response = get("/api/books/BK-2");

        assertThat(response).hasStatusOk();
        assertThat(response).bodyJson().extractingPath("$.price").isEqualTo(20.0);
        assertThat(response).bodyJson().extractingPath("$.sourceUpdatedAt").isEqualTo(NOON.toString());
    }

    @Test
    void answersNotFoundForAnUnknownCode() {
        assertThat(get("/api/books/BK-9"))
                .hasStatus(404)
                .hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void searchesByPartOfTheTitleInNumberedPages() {
        MvcTestResult response = get("/api/books?title=MAPA&page=1&size=2");

        assertThat(response).bodyJson().extractingPath("$.items[*].sku").asArray().containsExactly("BK-3");
        assertThat(response).bodyJson().extractingPath("$.totalItems").isEqualTo(3);
        assertThat(response).bodyJson().extractingPath("$.totalPages").isEqualTo(2);
    }

    @Test
    void hidesInactiveBooksFromTheSearchButNotFromTheDirectAccess() {
        jdbc.sql("UPDATE book SET active = FALSE WHERE sku = 'BK-1'").update();

        assertThat(get("/api/books")).bodyJson().extractingPath("$.totalItems").isEqualTo(2);
        assertThat(get("/api/books/BK-1")).bodyJson().extractingPath("$.active").isEqualTo(false);
    }

    @ParameterizedTest
    @ValueSource(strings = {"page=-1", "size=0", "size=101"})
    void rejectsInvalidPages(String query) {
        assertThat(get("/api/books?" + query)).hasStatus(400);
    }

    @Test
    void showsTheLatestRunsAndReconciliationsFirst() {
        jdbc.sql("INSERT INTO sync_run (status) VALUES ('FAILED'), ('COMPLETED')").update();
        jdbc.sql("INSERT INTO reconciliation (status) VALUES ('BLOCKED'), ('COMPLETED')").update();

        assertThat(get("/api/sync-runs"))
                .bodyJson().extractingPath("$[*].status").asArray().containsExactly("COMPLETED", "FAILED");
        assertThat(get("/api/reconciliations"))
                .bodyJson().extractingPath("$[*].status").asArray().containsExactly("COMPLETED", "BLOCKED");
    }

    private MvcTestResult get(String uri) {
        return mvc.get().uri(uri).exchange();
    }
}
