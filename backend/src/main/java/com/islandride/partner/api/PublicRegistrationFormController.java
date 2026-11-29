package com.islandride.partner.api;

import com.islandride.partner.domain.ServiceType;
import com.islandride.partner.onboarding.dto.OnboardingDtos.DynamicRegistrationFormDto;
import com.islandride.partner.onboarding.service.DynamicFormBuilderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/registration-forms")
@Tag(name = "Public Dynamic Registration Forms", description = "Public retrieval of dynamic registration forms and document requirements")
public class PublicRegistrationFormController {

    private final DynamicFormBuilderService formBuilderService;

    public PublicRegistrationFormController(DynamicFormBuilderService formBuilderService) {
        this.formBuilderService = formBuilderService;
    }

    @GetMapping("/published")
    @Operation(summary = "Get published registration form definition by service type")
    public ResponseEntity<DynamicRegistrationFormDto> getPublishedForm(
            @RequestParam(required = false, defaultValue = "RENTAL") String serviceType) {
        ServiceType type = ServiceType.valueOf(serviceType.toUpperCase().trim());
        return ResponseEntity.ok(formBuilderService.getPublishedFormByService(type));
    }

    @GetMapping("/published/{serviceType}")
    @Operation(summary = "Get published registration form definition by service type path variable")
    public ResponseEntity<DynamicRegistrationFormDto> getPublishedFormByPath(
            @PathVariable String serviceType) {
        ServiceType type = ServiceType.valueOf(serviceType.toUpperCase().trim());
        return ResponseEntity.ok(formBuilderService.getPublishedFormByService(type));
    }
}

