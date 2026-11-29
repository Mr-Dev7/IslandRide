package com.islandride.administration.api;

import com.islandride.core.security.UserPrincipal;
import com.islandride.identityaccess.domain.User;
import com.islandride.identityaccess.repository.UserRepository;
import com.islandride.partner.onboarding.dto.OnboardingDtos.*;
import com.islandride.partner.onboarding.service.DynamicFormBuilderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/registration-forms")
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OPERATIONS_ADMIN')")
@Tag(name = "Admin Dynamic Registration Forms", description = "Admin Form Builder to manage dynamic partner registration fields and document requirements")
public class AdminRegistrationFormController {

    private final DynamicFormBuilderService formBuilderService;
    private final UserRepository userRepository;

    public AdminRegistrationFormController(DynamicFormBuilderService formBuilderService, UserRepository userRepository) {
        this.formBuilderService = formBuilderService;
        this.userRepository = userRepository;
    }

    @GetMapping
    @Operation(summary = "List all dynamic registration forms and versions")
    public ResponseEntity<List<DynamicRegistrationFormDto>> listForms() {
        return ResponseEntity.ok(formBuilderService.listAllForms());
    }

    @GetMapping("/{publicId}")
    @Operation(summary = "Get registration form detail by public ID")
    public ResponseEntity<DynamicRegistrationFormDto> getForm(@PathVariable String publicId) {
        return ResponseEntity.ok(formBuilderService.getFormByPublicId(publicId));
    }

    @PostMapping
    @Operation(summary = "Create a new form draft for a service type")
    public ResponseEntity<DynamicRegistrationFormDto> createFormDraft(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateFormDraftRequest request) {
        User adminUser = resolveAdmin(principal);
        return ResponseEntity.ok(formBuilderService.createFormDraft(request, adminUser));
    }

    @PostMapping("/{formPublicId}/fields")
    @Operation(summary = "Add a dynamic field to a registration form")
    public ResponseEntity<DynamicFormFieldDto> addField(
            @PathVariable String formPublicId,
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateFormFieldRequest request) {
        User adminUser = resolveAdmin(principal);
        return ResponseEntity.ok(formBuilderService.addFormField(formPublicId, request, adminUser));
    }

    @PutMapping("/{formPublicId}/fields/{fieldPublicId}")
    @Operation(summary = "Update an existing dynamic field on a registration form")
    public ResponseEntity<DynamicFormFieldDto> updateField(
            @PathVariable String formPublicId,
            @PathVariable String fieldPublicId,
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateFormFieldRequest request) {
        User adminUser = resolveAdmin(principal);
        return ResponseEntity.ok(formBuilderService.updateFormField(formPublicId, fieldPublicId, request, adminUser));
    }

    @DeleteMapping("/{formPublicId}/fields/{fieldPublicId}")
    @Operation(summary = "Delete a dynamic field from a registration form")
    public ResponseEntity<Void> deleteField(
            @PathVariable String formPublicId,
            @PathVariable String fieldPublicId,
            @AuthenticationPrincipal UserPrincipal principal) {
        User adminUser = resolveAdmin(principal);
        formBuilderService.deleteFormField(formPublicId, fieldPublicId, adminUser);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{formPublicId}/documents")
    @Operation(summary = "Add a document requirement to a registration form")
    public ResponseEntity<DynamicDocumentRequirementDto> addDocumentRequirement(
            @PathVariable String formPublicId,
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateDocumentRequirementRequest request) {
        User adminUser = resolveAdmin(principal);
        return ResponseEntity.ok(formBuilderService.addDocumentRequirement(formPublicId, request, adminUser));
    }

    @PutMapping("/{formPublicId}/documents/{docPublicId}")
    @Operation(summary = "Update an existing document requirement on a registration form")
    public ResponseEntity<DynamicDocumentRequirementDto> updateDocumentRequirement(
            @PathVariable String formPublicId,
            @PathVariable String docPublicId,
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateDocumentRequirementRequest request) {
        User adminUser = resolveAdmin(principal);
        return ResponseEntity.ok(formBuilderService.updateDocumentRequirement(formPublicId, docPublicId, request, adminUser));
    }

    @DeleteMapping("/{formPublicId}/documents/{docPublicId}")
    @Operation(summary = "Delete a document requirement from a registration form")
    public ResponseEntity<Void> deleteDocumentRequirement(
            @PathVariable String formPublicId,
            @PathVariable String docPublicId,
            @AuthenticationPrincipal UserPrincipal principal) {
        User adminUser = resolveAdmin(principal);
        formBuilderService.deleteDocumentRequirement(formPublicId, docPublicId, adminUser);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{formPublicId}/publish")
    @Operation(summary = "Publish a dynamic registration form version (activates it for new applicants)")
    public ResponseEntity<DynamicRegistrationFormDto> publishForm(
            @PathVariable String formPublicId,
            @AuthenticationPrincipal UserPrincipal principal) {
        User adminUser = resolveAdmin(principal);
        return ResponseEntity.ok(formBuilderService.publishForm(formPublicId, adminUser));
    }

    private User resolveAdmin(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            return null;
        }
        return userRepository.findById(principal.getId()).orElse(null);
    }
}

