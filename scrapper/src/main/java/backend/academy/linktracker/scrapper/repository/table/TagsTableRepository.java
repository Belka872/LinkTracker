package backend.academy.linktracker.scrapper.repository.table;

import backend.academy.linktracker.scrapper.repository.table.model.TagRow;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TagsTableRepository {

    Optional<Long> findIdByName(String name);

    Optional<TagRow> findById(long id);

    List<TagRow> findAllByIds(Collection<Long> ids);

    long upsertAndReturnId(String name);

    void deleteUnused();
}
