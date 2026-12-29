package br.com.bicoja.checkin.dto;

import br.com.bicoja.checkin.Checkin;
import br.com.bicoja.checkin.CheckinMethod;
import br.com.bicoja.checkin.PhotoStatus;

import java.time.Instant;

/** The answer to a check-in. */
public record CheckinResponse(
        CheckinMethod method,

        /** Null without GPS. */
        Integer distanceMeters,

        /** Null when the GPS was enough. */
        PhotoStatus photoStatus,

        Instant at) {

    public static CheckinResponse from(Checkin checkin) {
        return new CheckinResponse(checkin.getMethod(), checkin.getDistanceMeters(), checkin.getPhotoStatus(),
                checkin.getCreatedAt());
    }
}
