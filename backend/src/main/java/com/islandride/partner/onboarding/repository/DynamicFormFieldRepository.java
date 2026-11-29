package com.islandride.partner.onboarding.repository;

import com.islandride.partner.onboarding.domain.DynamicFormField;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DynamicFormFieldRepository extends JpaRepository<DynamicFormField, Long> {

    Optional<DynamicFormField> findByPublicId(String publicId);

    List<DynamicFormField> findByFormIdOrderByDisplayOrderAsc(Long formId);

    Optional<DynamicFormField> findByFormIdAndFieldKey(Long formId, String fieldKey);
}

