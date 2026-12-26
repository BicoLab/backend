package br.com.bicoja.jobs;

import java.util.UUID;

/** Row of the nearby search. */
public interface JobDistance {

    UUID getId();

    double getDistanceKm();
}
