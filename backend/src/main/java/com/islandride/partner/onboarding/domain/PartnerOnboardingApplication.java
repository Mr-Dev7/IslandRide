package com.islandride.partner.onboarding.domain;

import com.islandride.core.domain.BaseEntity;
import com.islandride.identityaccess.domain.User;
import com.islandride.partner.domain.Business;
import com.islandride.partner.domain.ServiceType;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "partner_onboarding_applications", uniqueConstraints = {
        @UniqueConstraint(name = "uk_ptnr_app_pub", columnNames = {"public_id"}),
        @UniqueConstraint(name = "uk_ptnr_app_ref", columnNames = {"application_reference"})
})
public class PartnerOnboardingApplication extends BaseEntity {

    @Column(name = "public_id", nullable = false, unique = true, length = 36, updatable = false)
    private String publicId = "app_" + UUID.randomUUID().toString().replace("-", "").substring(0, 32);

    @Column(name = "application_reference", nullable = false, unique = true, length = 50)
    private String applicationReference;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "applicant_user_id", nullable = false)
    private User applicantUser;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "business_id")
    private Business business;

    @Enumerated(EnumType.STRING)
    @Column(name = "service_type", nullable = false, length = 30)
    private ServiceType serviceType;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "form_version_id", nullable = false)
    private DynamicRegistrationForm formVersion;

    @Column(name = "form_version_number", nullable = false)
    private int formVersionNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private OnboardingApplicationStatus status = OnboardingApplicationStatus.SUBMITTED;

    @Column(name = "submitted_fields_json", columnDefinition = "LONGTEXT")
    private String submittedFieldsJson;

    @Column(name = "rejection_reason", columnDefinition = "TEXT")
    private String rejectionReason;

    @Column(name = "reviewer_notes", columnDefinition = "TEXT")
    private String reviewerNotes;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by_user_id")
    private User reviewedByUser;

    @OneToMany(mappedBy = "application", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PartnerOnboardingDocument> documents = new ArrayList<>();

    @Column(name = "submitted_at", nullable = false)
    private Instant submittedAt = Instant.now();

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @PrePersist
    protected void onCreate() {
        if (publicId == null) {
            publicId = "app_" + UUID.randomUUID().toString().replace("-", "").substring(0, 32);
        }
        if (submittedAt == null) {
            submittedAt = Instant.now();
        }
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        if (updatedAt == null) {
            updatedAt = Instant.now();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public String getPublicId() {
        return publicId;
    }

    public void setPublicId(String publicId) {
        this.publicId = publicId;
    }

    public String getApplicationReference() {
        return applicationReference;
    }

    public void setApplicationReference(String applicationReference) {
        this.applicationReference = applicationReference;
    }

    public User getApplicantUser() {
        return applicantUser;
    }

    public void setApplicantUser(User applicantUser) {
        this.applicantUser = applicantUser;
    }

    public Business getBusiness() {
        return business;
    }

    public void setBusiness(Business business) {
        this.business = business;
    }

    public ServiceType getServiceType() {
        return serviceType;
    }

    public void setServiceType(ServiceType serviceType) {
        this.serviceType = serviceType;
    }

    public DynamicRegistrationForm getFormVersion() {
        return formVersion;
    }

    public void setFormVersion(DynamicRegistrationForm formVersion) {
        this.formVersion = formVersion;
        if (formVersion != null) {
            this.formVersionNumber = formVersion.getVersion();
        }
    }

    public int getFormVersionNumber() {
        return formVersionNumber;
    }

    public void setFormVersionNumber(int formVersionNumber) {
        this.formVersionNumber = formVersionNumber;
    }

    public OnboardingApplicationStatus getStatus() {
        return status;
    }

    public void setStatus(OnboardingApplicationStatus status) {
        this.status = status;
    }

    public String getSubmittedFieldsJson() {
        return submittedFieldsJson;
    }

    public void setSubmittedFieldsJson(String submittedFieldsJson) {
        this.submittedFieldsJson = submittedFieldsJson;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    public void setRejectionReason(String rejectionReason) {
        this.rejectionReason = rejectionReason;
    }

    public String getReviewerNotes() {
        return reviewerNotes;
    }

    public void setReviewerNotes(String reviewerNotes) {
        this.reviewerNotes = reviewerNotes;
    }

    public User getReviewedByUser() {
        return reviewedByUser;
    }

    public void setReviewedByUser(User reviewedByUser) {
        this.reviewedByUser = reviewedByUser;
    }

    public List<PartnerOnboardingDocument> getDocuments() {
        return documents;
    }

    public void setDocuments(List<PartnerOnboardingDocument> documents) {
        this.documents = documents;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public void setSubmittedAt(Instant submittedAt) {
        this.submittedAt = submittedAt;
    }

    public Instant getReviewedAt() {
        return reviewedAt;
    }

    public void setReviewedAt(Instant reviewedAt) {
        this.reviewedAt = reviewedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}

