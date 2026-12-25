package br.com.bicoja.users;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "users")
public class User {

    @Id
    private UUID id;

    @Column(name = "is_admin")
    private boolean admin;

    private String name;
    private String cpf;
    private LocalDate birthDate;
    private String phone;
    private String email;
    private String passwordHash;

    @Embedded
    private Address address;

    @Enumerated(EnumType.STRING)
    private UserStatus status;

    private String rejectionReason;
    private Instant createdAt;
    private String linkedinUser;
    private String instagramUser;

    protected User() {
    }

    /** A new, non-admin user who still has to send documents. */
    public User(String name, String cpf, LocalDate birthDate, String phone, String email,
                String passwordHash, Address address, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.name = name;
        this.cpf = cpf;
        this.birthDate = birthDate;
        this.phone = phone;
        this.email = email;
        this.passwordHash = passwordHash;
        this.address = address;
        this.status = UserStatus.PENDING_DOCUMENTS;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public boolean isAdmin() { return admin; }
    public String getName() { return name; }
    public String getCpf() { return cpf; }
    public LocalDate getBirthDate() { return birthDate; }
    public String getPhone() { return phone; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public Address getAddress() { return address; }
    public UserStatus getStatus() { return status; }
    public String getRejectionReason() { return rejectionReason; }
    public Instant getCreatedAt() { return createdAt; }
    public String getLinkedinUser() { return linkedinUser; }
    public String getInstagramUser() { return instagramUser; }

    /** Only the user names, already validated; null means not linked. */
    void linkSocial(String linkedinUser, String instagramUser) {
        this.linkedinUser = linkedinUser;
        this.instagramUser = instagramUser;
    }

    /** Documents complete: the account can use the app while the team reviews it (automatic approval). */
    void documentsSent() {
        if (status == UserStatus.PENDING_DOCUMENTS || status == UserStatus.REJECTED) {
            status = UserStatus.PENDING_REVIEW;
            rejectionReason = null;
        }
    }

    /** The team checked the documents. */
    void approve() {
        status = UserStatus.APPROVED;
        rejectionReason = null;
    }

    /** The team sent the sign-up back; the user must resend the documents. */
    void reject(String reason) {
        status = UserStatus.REJECTED;
        rejectionReason = reason;
    }
}
