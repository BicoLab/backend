package br.com.bicoja.notifications;

import java.util.UUID;

/** Tells a user that something happened. A push implementation can replace the demo one later. */
public interface NotificationSender {

    void send(UUID userId, String title, String body);
}
