package backend.academy.linktracker.scrapper.repository.orm;

import backend.academy.linktracker.scrapper.repository.orm.entity.LinkEntity;
import backend.academy.linktracker.scrapper.repository.orm.jpa.LinkEntityRepository;
import backend.academy.linktracker.scrapper.repository.table.LinksTableRepository;
import backend.academy.linktracker.scrapper.repository.table.model.LinkRow;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

@Repository
@ConditionalOnProperty(prefix = "app.persistence", name = "access-type", havingValue = "ORM")
@RequiredArgsConstructor
public class OrmLinksTableRepository implements LinksTableRepository {
    private final LinkEntityRepository linkEntityRepository;

    @Override
    public Optional<Long> findIdByUrl(URI url) {
        return linkEntityRepository.findByUrl(url.toString()).map(LinkEntity::getId);
    }

    @Override
    public Optional<LinkRow> findById(long id) {
        return linkEntityRepository
                .findById(id)
                .map(e -> new LinkRow(e.getId(), URI.create(e.getUrl()), e.getLastUpdatedAt()));
    }

    @Override
    public List<LinkRow> findAll() {
        return linkEntityRepository.findAll().stream()
                .map(e -> new LinkRow(e.getId(), URI.create(e.getUrl()), e.getLastUpdatedAt()))
                .toList();
    }

    @Override
    public long upsertAndReturnId(URI url, Instant lastUpdatedAt) {
        Long linkId = linkEntityRepository.upsertAndReturnId(url.toString(), lastUpdatedAt);
        if (linkId == null) {
            throw new IllegalStateException("Link identifier was not returned for " + url);
        }
        return linkId;
    }

    @Override
    public void deleteUnused() {
        linkEntityRepository.deleteAllUnused();
    }
}
