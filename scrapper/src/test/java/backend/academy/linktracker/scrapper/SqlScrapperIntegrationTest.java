package backend.academy.linktracker.scrapper;

import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(
        classes = {ScrapperApplication.class, TestcontainersConfiguration.class, PersistenceTestConfiguration.class},
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {"app.persistence.access-type=SQL"})
class SqlScrapperIntegrationTest extends AbstractScrapperIntegrationTest {
    @Override
    protected String expectedRepositoryPrefix() {
        return "Sql";
    }
}
