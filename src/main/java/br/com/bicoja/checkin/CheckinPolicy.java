package br.com.bicoja.checkin;

import org.springframework.stereotype.Component;

/** Decides whether the GPS alone proves that the professional is at the job. */
@Component
public class CheckinPolicy {

    private static final double AUTO_ACCEPT_METERS = 100;
    private static final double MAX_METERS = 300;
    private static final double MAX_ACCURACY_METERS = 100;

    /** Both values are null without GPS. An imprecise position never accepts nor refuses by itself. */
    public CheckinDecision decide(Double distanceMeters, Double accuracyMeters) {
        if (distanceMeters == null || accuracyMeters == null || accuracyMeters > MAX_ACCURACY_METERS) {
            return CheckinDecision.PHOTO_REQUIRED;
        }
        if (distanceMeters <= AUTO_ACCEPT_METERS) {
            return CheckinDecision.AUTO_ACCEPT;
        }

        return distanceMeters <= MAX_METERS ? CheckinDecision.PHOTO_REQUIRED : CheckinDecision.REFUSED;
    }
}
