package com.pt.PerformanceTracker.organization.designation.entity;

import com.pt.PerformanceTracker.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.*;
import lombok.experimental.SuperBuilder;

@Entity
@Table(
        name = "designations",
        indexes = {
                @jakarta.persistence.Index(
                        name = "idx_designation_name",
                        columnList = "designation_name"
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DesignationEntity extends BaseEntity
{
    @Column(name = "designation_name", nullable = false, unique = true, length = 150)
    private String designationName;

    @Column(name = "description", length = 500)
    private String description;

}