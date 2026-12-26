package br.com.bicoja.jobs;

/** An open job and how far it is from the professional. */
public record NearbyJob(
        Job job,

        double distanceKm) {
}
