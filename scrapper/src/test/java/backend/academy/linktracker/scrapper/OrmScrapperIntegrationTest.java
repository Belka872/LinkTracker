package backend.academy.linktracker.scrapper;

import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(
        classes = {ScrapperApplication.class, TestcontainersConfiguration.class, PersistenceTestConfiguration.class},
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {"app.persistence.access-type=ORM"})
class OrmScrapperIntegrationTest extends AbstractScrapperIntegrationTest {
    @Override
    protected String expectedRepositoryPrefix() {
        return "Orm";
    }
}
