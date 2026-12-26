package br.com.bicoja.notifications;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Demo implementation: only writes the notification to the log. */
@Component
public class LogNotificationSender implements NotificationSender {

    private static final Logger log = LoggerFactory.getLogger(LogNotificationSender.class);

    @Override
    public void send(UUID userId, String title, String body) {
        log.info("Notification to {}: {} | {}", userId, title, body);
    }
}
