package backend.academy.linktracker.scrapper.service;

import backend.academy.linktracker.scrapper.dto.LinkUpdate;
import jakarta.validation.constraints.NotNull;

public interface NotificationSender {

    void sendLinkUpdate(@NotNull LinkUpdate update);
}
