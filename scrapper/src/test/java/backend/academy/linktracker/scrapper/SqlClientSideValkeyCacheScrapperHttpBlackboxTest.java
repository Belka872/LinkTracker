package backend.academy.linktracker.scrapper;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

@SpringBootTest(
        classes = {ScrapperApplication.class, TestcontainersConfiguration.class, PersistenceTestConfiguration.class},
        webEnvironment = SpringBootTest.WebEnvironment.MOCK,
        properties = {"app.persistence.access-type=SQL"})
@AutoConfigureMockMvc
class SqlClientSideValkeyCacheScrapperHttpBlackboxTest extends AbstractClientSideValkeyCacheScrapperHttpBlackboxTest {}
