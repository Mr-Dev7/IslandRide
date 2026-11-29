package com.islandride.administration.service;

import com.islandride.administration.domain.SystemSetting;
import com.islandride.administration.dto.SystemSettingDtos.SystemSettingDto;
import com.islandride.administration.repository.SystemSettingRepository;
import com.islandride.core.exception.BusinessRuleException;
import com.islandride.core.exception.ResourceNotFoundException;
import com.islandride.identityaccess.domain.User;
import com.islandride.identityaccess.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class SystemSettingService {

    private final SystemSettingRepository systemSettingRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;

    public SystemSettingService(SystemSettingRepository systemSettingRepository,
                                UserRepository userRepository,
                                AuditLogService auditLogService) {
        this.systemSettingRepository = systemSettingRepository;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<SystemSettingDto> getAllSettings() {
        return systemSettingRepository.findAll().stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public SystemSettingDto getSetting(String key) {
        SystemSetting setting = systemSettingRepository.findBySettingKey(key)
                .orElseThrow(() -> new ResourceNotFoundException("SystemSetting", "key", key));
        return toDto(setting);
    }

    @Transactional
    public SystemSettingDto updateSetting(Long adminUserId, String key, String newValue) {
        SystemSetting setting = systemSettingRepository.findBySettingKey(key)
                .orElseThrow(() -> new ResourceNotFoundException("SystemSetting", "key", key));

        String trimmedValue = newValue.trim();
        validateDataType(setting.getDataType(), trimmedValue);

        String oldValue = setting.getSettingValue();
        setting.setSettingValue(trimmedValue);

        if (adminUserId != null) {
            User admin = userRepository.findById(adminUserId).orElse(null);
            setting.setUpdatedBy(admin);
        }

        SystemSetting saved = systemSettingRepository.save(setting);

        auditLogService.record(
                adminUserId,
                "UPDATE_SYSTEM_SETTING",
                "SystemSetting",
                key,
                Map.of("key", key, "oldValue", oldValue),
                Map.of("key", key, "newValue", trimmedValue)
        );

        return toDto(saved);
    }

    private void validateDataType(String dataType, String value) {
        if ("NUMBER".equalsIgnoreCase(dataType)) {
            try {
                new BigDecimal(value);
            } catch (Exception e) {
                throw new BusinessRuleException("Setting value must be a valid numeric value: " + value);
            }
        } else if ("BOOLEAN".equalsIgnoreCase(dataType)) {
            if (!"true".equalsIgnoreCase(value) && !"false".equalsIgnoreCase(value)) {
                throw new BusinessRuleException("Setting value must be either 'true' or 'false': " + value);
            }
        }
    }

    private SystemSettingDto toDto(SystemSetting s) {
        String updatedByEmail = (s.getUpdatedBy() != null) ? s.getUpdatedBy().getEmail() : "system";
        String keyLower = s.getSettingKey().toLowerCase(java.util.Locale.ROOT);
        String safeValue = (keyLower.contains("secret") || keyLower.contains("password") || keyLower.contains("private_key"))
                ? "••••••••"
                : s.getSettingValue();

        return new SystemSettingDto(
                s.getSettingKey(),
                safeValue,
                s.getDescription(),
                s.getDataType(),
                s.isPublic(),
                updatedByEmail,
                s.getUpdatedAt()
        );
    }
}

