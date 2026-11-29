package com.islandride.partner.onboarding.domain;

import com.islandride.core.domain.BaseEntity;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "dynamic_document_requirements", uniqueConstraints = {
        @UniqueConstraint(name = "uk_dyn_doc_req_pub", columnNames = {"public_id"}),
        @UniqueConstraint(name = "uk_dyn_doc_req_form_code", columnNames = {"form_id", "document_code"})
})
public class DynamicDocumentRequirement extends BaseEntity {

    @Column(name = "public_id", nullable = false, unique = true, length = 36, updatable = false)
    private String publicId = "ddr_" + UUID.randomUUID().toString().replace("-", "").substring(0, 32);

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "form_id", nullable = false)
    private DynamicRegistrationForm form;

    @Column(name = "document_code", nullable = false, length = 60)
    private String documentCode;

    @Column(name = "title", nullable = false, length = 150)
    private String title;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope", nullable = false, length = 30)
    private DocumentScope scope = DocumentScope.BUSINESS;

    @Column(name = "is_mandatory", nullable = false)
    private boolean isMandatory = true;

    @Column(name = "requires_expiry_date", nullable = false)
    private boolean requiresExpiryDate = false;

    @Column(name = "accepted_formats", nullable = false, length = 100)
    private String acceptedFormats = "PDF,JPG,PNG";

    @Column(name = "max_file_size_bytes", nullable = false)
    private long maxSizeBytes = 10485760L; // 10MB default

    @Column(name = "display_order", nullable = false)
    private int displayOrder = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @PrePersist
    protected void onCreate() {
        if (publicId == null) {
            publicId = "ddr_" + UUID.randomUUID().toString().replace("-", "").substring(0, 32);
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

    public DynamicRegistrationForm getForm() {
        return form;
    }

    public void setForm(DynamicRegistrationForm form) {
        this.form = form;
    }

    public String getDocumentCode() {
        return documentCode;
    }

    public void setDocumentCode(String documentCode) {
        this.documentCode = documentCode;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public DocumentScope getScope() {
        return scope;
    }

    public void setScope(DocumentScope scope) {
        this.scope = scope;
    }

    public boolean isMandatory() {
        return isMandatory;
    }

    public void setMandatory(boolean mandatory) {
        isMandatory = mandatory;
    }

    public boolean isRequiresExpiryDate() {
        return requiresExpiryDate;
    }

    public void setRequiresExpiryDate(boolean requiresExpiryDate) {
        this.requiresExpiryDate = requiresExpiryDate;
    }

    public String getAcceptedFormats() {
        return acceptedFormats;
    }

    public void setAcceptedFormats(String acceptedFormats) {
        this.acceptedFormats = acceptedFormats;
    }

    public long getMaxSizeBytes() {
        return maxSizeBytes;
    }

    public void setMaxSizeBytes(long maxSizeBytes) {
        this.maxSizeBytes = maxSizeBytes;
    }

    public long getMaxFileSizeBytes() {
        return maxSizeBytes;
    }

    public void setMaxFileSizeBytes(long maxFileSizeBytes) {
        this.maxSizeBytes = maxFileSizeBytes;
    }

    public void setMaxFileSizeBytes(Long maxFileSizeBytes) {
        this.maxSizeBytes = maxFileSizeBytes != null ? maxFileSizeBytes : 10485760L;
    }

    public int getDisplayOrder() {
        return displayOrder;
    }

    public void setDisplayOrder(int displayOrder) {
        this.displayOrder = displayOrder;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}

