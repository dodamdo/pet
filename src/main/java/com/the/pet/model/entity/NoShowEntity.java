package com.the.pet.model.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.Date;

@Entity
@Table(name = "noshow")
@AllArgsConstructor
@NoArgsConstructor
@ToString
@Getter
@Setter
public class NoShowEntity {
    @org.hibernate.annotations.TenantId
    @Column(name = "tenant_id", nullable = false, updatable = false)
    @com.fasterxml.jackson.annotation.JsonIgnore
    @Setter(AccessLevel.NONE)
    private Long tenantId;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "noshow_id")
    private Long noshowId;

    @Column(name = "pet_id", nullable = false)
    private Long petId;

    @Column(name = "NOSHOWCANCELDATE", nullable = false)
    @Temporal(TemporalType.DATE)
    private Date noshowCancelDate;

    @Column(name = "NOSHOWCANCELINFO", nullable = false)
    private String noshowCancelInfo;


}
