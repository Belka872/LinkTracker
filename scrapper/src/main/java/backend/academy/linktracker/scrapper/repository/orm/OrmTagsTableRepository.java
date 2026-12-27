package backend.academy.linktracker.scrapper.repository.orm;

import backend.academy.linktracker.scrapper.repository.orm.entity.TagEntity;
import backend.academy.linktracker.scrapper.repository.orm.jpa.TagEntityRepository;
import backend.academy.linktracker.scrapper.repository.table.TagsTableRepository;
import backend.academy.linktracker.scrapper.repository.table.model.TagRow;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

@Repository
@ConditionalOnProperty(prefix = "app.persistence", name = "access-type", havingValue = "ORM")
@RequiredArgsConstructor
public class OrmTagsTableRepository implements TagsTableRepository {
    private final TagEntityRepository tagEntityRepository;

    @Override
    public Optional<Long> findIdByName(String name) {
        return tagEntityRepository.findByName(name).map(TagEntity::getId);
    }

    @Override
    public Optional<TagRow> findById(long id) {
        return tagEntityRepository.findById(id).map(e -> new TagRow(e.getId(), e.getName()));
    }

    @Override
    public List<TagRow> findAllByIds(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return tagEntityRepository.findAllById(ids).stream()
                .map(e -> new TagRow(e.getId(), e.getName()))
                .toList();
    }

    @Override
    public long upsertAndReturnId(String name) {
        Long tagId = tagEntityRepository.upsertAndReturnId(name);
        if (tagId == null) {
            throw new IllegalStateException("Tag identifier was not returned for " + name);
        }
        return tagId;
    }

    @Override
    public void deleteUnused() {
        tagEntityRepository.deleteAllUnused();
    }
}
