package backend.academy.linktracker.scrapper.repository.orm.entity;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "chat_tags")
@Getter
@Setter
@NoArgsConstructor
public class ChatTagEntity {
    @EmbeddedId
    private ChatTagId id;
}
