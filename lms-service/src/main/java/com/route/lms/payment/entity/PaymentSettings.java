package com.route.lms.payment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "payment_settings")
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class PaymentSettings {

    public static final Long ID = 1L;

    @Id
    private Long id;

    @Column(length = 1000)
    private String instructions;
}
