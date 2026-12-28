package br.com.bicoja.jobs;

import br.com.bicoja.jobs.dto.CreateJobRequest;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** A service someone needs done, from the posting to the payment. */
@Entity
@Table(name = "jobs")
public class Job {

    @Id
    private UUID id;

    private String code;
    private UUID clientId;

    @ManyToOne
    @JoinColumn(name = "category_slug")
    private Category category;

    private String title;
    private String description;

    @JdbcTypeCode(SqlTypes.ARRAY)
    private List<String> tasks;

    private Instant startsAt;
    private Instant deadlineAt;
    private String addressText;
    private String neighborhood;
    private double lat;
    private double lng;
    private BigDecimal price;

    @Enumerated(EnumType.STRING)
    private JobStatus status;

    private UUID hiredProfessionalId;
    private Instant createdAt;
    private Instant hiredAt;
    private Instant checkedInAt;
    private Instant finishedAt;
    private Instant completedAt;
    private Instant canceledAt;

    protected Job() {
    }

    /** A new, open job. */
    Job(String code, UUID clientId, Category category, CreateJobRequest request, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.code = code;
        this.clientId = clientId;
        this.category = category;
        this.title = request.title().trim();
        this.description = request.description().trim();
        this.tasks = request.tasks().stream().map(String::trim).toList();
        this.startsAt = request.startsAt();
        this.deadlineAt = request.deadlineAt();
        this.addressText = request.addressText().trim();
        this.neighborhood = request.neighborhood().trim();
        this.lat = request.lat();
        this.lng = request.lng();
        this.price = request.price().setScale(2, RoundingMode.UNNECESSARY);
        this.status = JobStatus.OPEN;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public String getCode() { return code; }
    public UUID getClientId() { return clientId; }
    public Category getCategory() { return category; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public List<String> getTasks() { return tasks; }
    public Instant getStartsAt() { return startsAt; }
    public Instant getDeadlineAt() { return deadlineAt; }
    public String getAddressText() { return addressText; }
    public String getNeighborhood() { return neighborhood; }
    public double getLat() { return lat; }
    public double getLng() { return lng; }
    public BigDecimal getPrice() { return price; }
    public JobStatus getStatus() { return status; }
    public UUID getHiredProfessionalId() { return hiredProfessionalId; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getHiredAt() { return hiredAt; }
    public Instant getCheckedInAt() { return checkedInAt; }
    public Instant getFinishedAt() { return finishedAt; }
    public Instant getCompletedAt() { return completedAt; }
    public Instant getCanceledAt() { return canceledAt; }

    public JobRole roleOf(UUID userId) {
        if (userId.equals(clientId)) {
            return JobRole.CLIENT;
        }

        return userId.equals(hiredProfessionalId) ? JobRole.PROFESSIONAL : JobRole.VIEWER;
    }

    /** Whether this professional was hired and paid for, so the two sides may exchange contacts. */
    public boolean contactUnlockedFor(UUID professionalId) {
        return professionalId.equals(hiredProfessionalId) && status.contactUnlocked();
    }

    /** Assigns the professional whose hiring was paid for. */
    void hire(UUID professionalId, Instant at) {
        hiredProfessionalId = professionalId;
        moveTo(JobStatus.HIRED, at);
    }

    /** Changes the status and records when it happened. */
    void moveTo(JobStatus to, Instant at) {
        status = to;
        switch (to) {
            case HIRED -> hiredAt = at;
            case IN_PROGRESS -> checkedInAt = at;
            case AWAITING_CONFIRMATION -> finishedAt = at;
            case COMPLETED -> completedAt = at;
            case CANCELED -> canceledAt = at;
            case OPEN, DISPUTED -> {
            }
        }
    }
}
