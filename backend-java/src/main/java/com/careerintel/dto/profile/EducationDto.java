package com.careerintel.dto.profile;

public record EducationDto(
        Long id,
        String institution,
        String degree,
        String fieldOfStudy,
        Integer startYear,
        Integer endYear,
        boolean current,
        String gradeOrCgpa
) {}
