package com.pt.PerformanceTracker.organization.employee.entity;

import com.pt.PerformanceTracker.common.entity.BaseEntity;
import com.pt.PerformanceTracker.organization.employee.photo.UnloggedBytesJavaType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JavaType;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/** Kept apart from employees, so that reading employees never loads image bytes. */
@Entity
@Table(name = "employee_photos")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmployeePhotoEntity extends BaseEntity {

    /* One photo per employee: one-to-one makes the column unique. The database removes the photo together with the employee. */
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false, foreignKey = @ForeignKey(name = "fk_employee_photo_employee"))
    @OnDelete(action = OnDeleteAction.CASCADE)
    private EmployeeEntity employee;

    @Column(name = "content_type", nullable = false, length = 20)
    private String contentType;

    /* No @Lob: on PostgreSQL that can become an oid instead of bytea. */
    @Column(name = "data", nullable = false)
    @JavaType(UnloggedBytesJavaType.class)
    private byte[] data;
}
