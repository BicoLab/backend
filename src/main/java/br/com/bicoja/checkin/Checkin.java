package br.com.bicoja.checkin;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** One attempt of the professional to show they arrived at the job. */
@Entity
@Table(name = "checkins")
public class Checkin {

    @Id
    private UUID id;

    private UUID jobId;
    private Double lat;
    private Double lng;
    private Integer distanceMeters;

    @Enumerated(EnumType.STRING)
    private CheckinMethod method;

    private String photoFileKey;

    @Enumerated(EnumType.STRING)
    private PhotoStatus photoStatus;

    private Instant createdAt;

    protected Checkin() {
    }

    private Checkin(UUID jobId, Double lat, Double lng, Double distanceMeters, CheckinMethod method,
                    Instant createdAt) {
        this.id = UUID.randomUUID();
        this.jobId = jobId;
        this.lat = lat;
        this.lng = lng;
        this.distanceMeters = distanceMeters == null ? null : (int) Math.round(distanceMeters);
        this.method = method;
        this.createdAt = createdAt;
    }

    /** An arrival the GPS was enough to accept. */
    static Checkin byGps(UUID jobId, Double lat, Double lng, Double distanceMeters, Instant createdAt) {
        return new Checkin(jobId, lat, lng, distanceMeters, CheckinMethod.GPS, createdAt);
    }

    /** An arrival that waits for the client to look at the photo. The position is null without GPS. */
    static Checkin byPhoto(UUID jobId, Double lat, Double lng, Double distanceMeters, String photoFileKey,
                           Instant createdAt) {
        Checkin checkin = new Checkin(jobId, lat, lng, distanceMeters, CheckinMethod.PHOTO, createdAt);
        checkin.photoFileKey = photoFileKey;
        checkin.photoStatus = PhotoStatus.PENDING;

        return checkin;
    }

    public UUID getId() { return id; }
    public UUID getJobId() { return jobId; }
    public Double getLat() { return lat; }
    public Double getLng() { return lng; }
    public Integer getDistanceMeters() { return distanceMeters; }
    public CheckinMethod getMethod() { return method; }
    public String getPhotoFileKey() { return photoFileKey; }
    public PhotoStatus getPhotoStatus() { return photoStatus; }
    public Instant getCreatedAt() { return createdAt; }

    boolean photoPending() {
        return photoStatus == PhotoStatus.PENDING;
    }

    void acceptPhoto() {
        photoStatus = PhotoStatus.ACCEPTED;
    }

    void rejectPhoto() {
        photoStatus = PhotoStatus.REJECTED;
    }
}
