package com.pt.PerformanceTracker.organization.designation.dto.responseDto;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class DesignationResponseDto
{

    private Long id;

    private String designationName;

    private String description;

    private Boolean active;

    private List<Long> departmentIds = new ArrayList<>();

    private List<Long> departmentDesignationIds = new ArrayList<>();

}