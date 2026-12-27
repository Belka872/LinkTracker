package backend.academy.linktracker.scrapper.repository.table;

import backend.academy.linktracker.scrapper.repository.table.model.LinkRow;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface LinksTableRepository {

    Optional<Long> findIdByUrl(URI url);

    Optional<LinkRow> findById(long id);

    List<LinkRow> findAll();

    long upsertAndReturnId(URI url, Instant lastUpdatedAt);

    void deleteUnused();
}
