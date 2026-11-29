package com.islandride.partner.onboarding.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.islandride.administration.service.AuditLogService;
import com.islandride.core.exception.ResourceNotFoundException;
import com.islandride.identityaccess.domain.User;
import com.islandride.partner.domain.ServiceType;
import com.islandride.partner.onboarding.domain.DynamicDocumentRequirement;
import com.islandride.partner.onboarding.domain.DynamicFormField;
import com.islandride.partner.onboarding.domain.DynamicRegistrationForm;
import com.islandride.partner.onboarding.dto.OnboardingDtos.*;
import com.islandride.partner.onboarding.repository.DynamicDocumentRequirementRepository;
import com.islandride.partner.onboarding.repository.DynamicFormFieldRepository;
import com.islandride.partner.onboarding.repository.DynamicRegistrationFormRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
public class DynamicFormBuilderService {

    private static final Logger log = LoggerFactory.getLogger(DynamicFormBuilderService.class);

    private final DynamicRegistrationFormRepository formRepository;
    private final DynamicFormFieldRepository fieldRepository;
    private final DynamicDocumentRequirementRepository documentRequirementRepository;
    private final AuditLogService auditLogService;
    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    public DynamicFormBuilderService(DynamicRegistrationFormRepository formRepository,
                                     DynamicFormFieldRepository fieldRepository,
                                     DynamicDocumentRequirementRepository documentRequirementRepository,
                                     AuditLogService auditLogService) {
        this.formRepository = formRepository;
        this.fieldRepository = fieldRepository;
        this.documentRequirementRepository = documentRequirementRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<DynamicRegistrationFormDto> listAllForms() {
        return formRepository.findAllByOrderByServiceTypeAscVersionDesc().stream()
                .map(this::toFormDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public DynamicRegistrationFormDto getFormByPublicId(String publicId) {
        DynamicRegistrationForm form = formRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("Registration form not found: " + publicId));
        return toFormDto(form);
    }

    @Transactional(readOnly = true)
    public DynamicRegistrationFormDto getPublishedFormByService(ServiceType serviceType) {
        DynamicRegistrationForm form = formRepository.findFirstByServiceTypeAndIsPublishedTrueOrderByVersionDesc(serviceType)
                .orElseThrow(() -> new ResourceNotFoundException("No published form found for service: " + serviceType));
        return toFormDto(form);
    }

    @Transactional
    public DynamicRegistrationFormDto createFormDraft(CreateFormDraftRequest request, User adminUser) {
        int nextVersion = formRepository.findMaxVersionByServiceType(request.serviceType()) + 1;
        DynamicRegistrationForm form = new DynamicRegistrationForm();
        form.setServiceType(request.serviceType());
        form.setTitle(request.title().trim());
        form.setDescription(request.description() != null ? request.description().trim() : null);
        form.setVersion(nextVersion);
        form.setPublished(false);

        DynamicRegistrationForm saved = formRepository.save(form);
        log.info("Created dynamic form draft {} for service {} version {}", saved.getPublicId(), saved.getServiceType(), saved.getVersion());

        auditLogService.record(
                adminUser != null ? adminUser.getId() : null,
                "CREATE_FORM_DRAFT",
                "DynamicRegistrationForm",
                saved.getPublicId(),
                null,
                Map.of("serviceType", saved.getServiceType().name(), "version", saved.getVersion(), "title", saved.getTitle())
        );

        return toFormDto(saved);
    }

    @Transactional
    public DynamicFormFieldDto addFormField(String formPublicId, CreateFormFieldRequest request, User adminUser) {
        DynamicRegistrationForm form = formRepository.findByPublicId(formPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Form not found: " + formPublicId));

        if (fieldRepository.findByFormIdAndFieldKey(form.getId(), request.fieldKey().trim()).isPresent()) {
            throw new IllegalArgumentException("Field key already exists on this form: " + request.fieldKey());
        }

        DynamicFormField field = new DynamicFormField();
        field.setForm(form);
        field.setFieldKey(request.fieldKey().trim());
        field.setLabel(request.label().trim());
        field.setFieldType(request.fieldType());
        field.setSection(request.section());
        field.setMandatory(request.isMandatory());
        field.setDisplayOrder(request.displayOrder());
        field.setPlaceholder(request.placeholder());
        field.setHelpText(request.helpText());
        field.setValidationRegex(request.validationRegex());
        field.setOptionsJson(serializeOptions(request.options()));

        DynamicFormField saved = fieldRepository.save(field);
        form.getFields().add(saved);

        auditLogService.record(
                adminUser != null ? adminUser.getId() : null,
                "ADD_FORM_FIELD",
                "DynamicFormField",
                saved.getPublicId(),
                null,
                Map.of("formPublicId", formPublicId, "fieldKey", saved.getFieldKey(), "label", saved.getLabel())
        );

        return toFieldDto(saved);
    }

    @Transactional
    public DynamicFormFieldDto updateFormField(String formPublicId, String fieldPublicId, CreateFormFieldRequest request, User adminUser) {
        DynamicFormField field = fieldRepository.findByPublicId(fieldPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Form field not found: " + fieldPublicId));

        if (!field.getForm().getPublicId().equals(formPublicId)) {
            throw new IllegalArgumentException("Field does not belong to specified form");
        }

        field.setLabel(request.label().trim());
        field.setFieldType(request.fieldType());
        field.setSection(request.section());
        field.setMandatory(request.isMandatory());
        field.setDisplayOrder(request.displayOrder());
        field.setPlaceholder(request.placeholder());
        field.setHelpText(request.helpText());
        field.setValidationRegex(request.validationRegex());
        field.setOptionsJson(serializeOptions(request.options()));

        DynamicFormField saved = fieldRepository.save(field);
        return toFieldDto(saved);
    }

    @Transactional
    public void deleteFormField(String formPublicId, String fieldPublicId, User adminUser) {
        DynamicFormField field = fieldRepository.findByPublicId(fieldPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Form field not found: " + fieldPublicId));

        if (!field.getForm().getPublicId().equals(formPublicId)) {
            throw new IllegalArgumentException("Field does not belong to specified form");
        }

        field.getForm().getFields().remove(field);
        fieldRepository.delete(field);

        auditLogService.record(
                adminUser != null ? adminUser.getId() : null,
                "DELETE_FORM_FIELD",
                "DynamicFormField",
                fieldPublicId,
                Map.of("fieldKey", field.getFieldKey()),
                null
        );
    }

    @Transactional
    public DynamicDocumentRequirementDto addDocumentRequirement(String formPublicId, CreateDocumentRequirementRequest request, User adminUser) {
        DynamicRegistrationForm form = formRepository.findByPublicId(formPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Form not found: " + formPublicId));

        if (documentRequirementRepository.findByFormIdAndDocumentCode(form.getId(), request.documentCode().trim()).isPresent()) {
            throw new IllegalArgumentException("Document requirement code already exists on this form: " + request.documentCode());
        }

        DynamicDocumentRequirement req = new DynamicDocumentRequirement();
        req.setForm(form);
        req.setDocumentCode(request.documentCode().trim());
        req.setTitle(request.title().trim());
        req.setDescription(request.description() != null ? request.description().trim() : null);
        req.setScope(request.scope());
        req.setMandatory(request.isMandatory());
        req.setRequiresExpiryDate(request.requiresExpiryDate());
        req.setAcceptedFormats(request.acceptedFormats() != null && !request.acceptedFormats().isBlank() ? request.acceptedFormats().trim() : "PDF,JPG,PNG");
        req.setMaxFileSizeBytes(request.maxFileSizeBytes() != null ? request.maxFileSizeBytes() : 10485760L);
        req.setDisplayOrder(request.displayOrder());

        DynamicDocumentRequirement saved = documentRequirementRepository.save(req);
        form.getDocumentRequirements().add(saved);

        auditLogService.record(
                adminUser != null ? adminUser.getId() : null,
                "ADD_DOC_REQUIREMENT",
                "DynamicDocumentRequirement",
                saved.getPublicId(),
                null,
                Map.of("formPublicId", formPublicId, "documentCode", saved.getDocumentCode(), "title", saved.getTitle())
        );

        return toDocReqDto(saved);
    }

    @Transactional
    public DynamicDocumentRequirementDto updateDocumentRequirement(String formPublicId, String reqPublicId, CreateDocumentRequirementRequest request, User adminUser) {
        DynamicDocumentRequirement req = documentRequirementRepository.findByPublicId(reqPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Document requirement not found: " + reqPublicId));

        if (!req.getForm().getPublicId().equals(formPublicId)) {
            throw new IllegalArgumentException("Requirement does not belong to specified form");
        }

        req.setTitle(request.title().trim());
        req.setDescription(request.description() != null ? request.description().trim() : null);
        req.setScope(request.scope());
        req.setMandatory(request.isMandatory());
        req.setRequiresExpiryDate(request.requiresExpiryDate());
        if (request.acceptedFormats() != null && !request.acceptedFormats().isBlank()) {
            req.setAcceptedFormats(request.acceptedFormats().trim());
        }
        if (request.maxFileSizeBytes() != null) {
            req.setMaxFileSizeBytes(request.maxFileSizeBytes());
        }
        req.setDisplayOrder(request.displayOrder());

        DynamicDocumentRequirement saved = documentRequirementRepository.save(req);
        return toDocReqDto(saved);
    }

    @Transactional
    public void deleteDocumentRequirement(String formPublicId, String reqPublicId, User adminUser) {
        DynamicDocumentRequirement req = documentRequirementRepository.findByPublicId(reqPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Document requirement not found: " + reqPublicId));

        if (!req.getForm().getPublicId().equals(formPublicId)) {
            throw new IllegalArgumentException("Requirement does not belong to specified form");
        }

        req.getForm().getDocumentRequirements().remove(req);
        documentRequirementRepository.delete(req);

        auditLogService.record(
                adminUser != null ? adminUser.getId() : null,
                "DELETE_DOC_REQUIREMENT",
                "DynamicDocumentRequirement",
                reqPublicId,
                Map.of("documentCode", req.getDocumentCode()),
                null
        );
    }

    @Transactional
    public DynamicRegistrationFormDto publishForm(String formPublicId, User adminUser) {
        DynamicRegistrationForm form = formRepository.findByPublicId(formPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Form not found: " + formPublicId));

        // De-publish existing published versions for this service type
        List<DynamicRegistrationForm> existing = formRepository.findByServiceTypeOrderByVersionDesc(form.getServiceType());
        for (DynamicRegistrationForm f : existing) {
            if (f.isPublished() && !f.getId().equals(form.getId())) {
                f.setPublished(false);
                formRepository.save(f);
            }
        }

        form.setPublished(true);
        form.setPublishedAt(Instant.now());
        form.setPublishedByUser(adminUser);
        DynamicRegistrationForm saved = formRepository.save(form);

        auditLogService.record(
                adminUser != null ? adminUser.getId() : null,
                "PUBLISH_REGISTRATION_FORM",
                "DynamicRegistrationForm",
                saved.getPublicId(),
                Map.of("previouslyPublished", false),
                Map.of("serviceType", saved.getServiceType().name(), "version", saved.getVersion(), "isPublished", true)
        );

        log.info("Published dynamic registration form {} for service {} version {}", saved.getPublicId(), saved.getServiceType(), saved.getVersion());
        return toFormDto(saved);
    }

    public DynamicRegistrationFormDto toFormDto(DynamicRegistrationForm form) {
        List<DynamicFormFieldDto> fields = form.getFields().stream()
                .sorted(Comparator.comparingInt(DynamicFormField::getDisplayOrder))
                .map(this::toFieldDto)
                .toList();

        List<DynamicDocumentRequirementDto> docs = form.getDocumentRequirements().stream()
                .sorted(Comparator.comparingInt(DynamicDocumentRequirement::getDisplayOrder))
                .map(this::toDocReqDto)
                .toList();

        String publisherName = form.getPublishedByUser() != null
                ? form.getPublishedByUser().getFullName()
                : null;

        return new DynamicRegistrationFormDto(
                form.getPublicId(),
                form.getServiceType(),
                form.getTitle(),
                form.getDescription(),
                form.getVersion(),
                form.isPublished(),
                form.getPublishedAt(),
                publisherName,
                fields,
                docs
        );
    }

    public DynamicFormFieldDto toFieldDto(DynamicFormField field) {
        List<String> options = deserializeOptions(field.getOptionsJson());
        return new DynamicFormFieldDto(
                field.getPublicId(),
                field.getFieldKey(),
                field.getLabel(),
                field.getFieldType(),
                field.getSection(),
                field.isMandatory(),
                field.getDisplayOrder(),
                field.getPlaceholder(),
                field.getHelpText(),
                options,
                field.getValidationRegex()
        );
    }

    public DynamicDocumentRequirementDto toDocReqDto(DynamicDocumentRequirement doc) {
        return new DynamicDocumentRequirementDto(
                doc.getPublicId(),
                doc.getDocumentCode(),
                doc.getTitle(),
                doc.getDescription(),
                doc.getScope(),
                doc.isMandatory(),
                doc.isRequiresExpiryDate(),
                doc.getAcceptedFormats(),
                doc.getMaxFileSizeBytes(),
                doc.getDisplayOrder()
        );
    }

    private String serializeOptions(List<String> options) {
        if (options == null || options.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(options);
        } catch (Exception e) {
            log.warn("Failed to serialize options list to JSON: {}", e.getMessage());
            return null;
        }
    }

    private List<String> deserializeOptions(String json) {
        if (json == null || json.isBlank()) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            log.warn("Failed to deserialize options JSON: {}", e.getMessage());
            return Collections.emptyList();
        }
    }
}
