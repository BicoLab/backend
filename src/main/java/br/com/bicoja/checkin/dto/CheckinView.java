package br.com.bicoja.checkin.dto;

import br.com.bicoja.checkin.Checkin;
import br.com.bicoja.checkin.CheckinMethod;
import br.com.bicoja.checkin.PhotoStatus;

import java.time.Instant;

/** The check-in as the two sides see it in the job. */
public record CheckinView(
        CheckinMethod method,

        /** Null without GPS. */
        Integer distanceMeters,

        /** Null when the GPS was enough. */
        String photoKey,

        PhotoStatus photoStatus,

        Instant at) {

    public static CheckinView from(Checkin checkin) {
        return new CheckinView(checkin.getMethod(), checkin.getDistanceMeters(), checkin.getPhotoFileKey(),
                checkin.getPhotoStatus(), checkin.getCreatedAt());
    }
}
