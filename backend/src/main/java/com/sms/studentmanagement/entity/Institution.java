package com.sms.studentmanagement.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "institutions")
@Getter
@Setter
@NoArgsConstructor
public class Institution extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 30)
    private String code;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(name = "name_en", length = 150)
    private String nameEn;

    @Column(length = 255)
    private String address;

    @Column(name = "address_en", length = 255)
    private String addressEn;

    @Column(length = 50)
    private String phone;

    @Column(length = 120)
    private String email;

    @Column(length = 150)
    private String website;

    @Column(length = 30)
    private String eiin;

    @Column(name = "estd_year", length = 20)
    private String estdYear;

    @Column(name = "institution_type", nullable = false, length = 30)
    private String institutionType = "SCHOOL";

    @Column(name = "default_medium", nullable = false, length = 40)
    private String defaultMedium = "বাংলা";

    @Column(name = "default_shift", nullable = false, length = 40)
    private String defaultShift = "দিবা";

    @Column(name = "head_title_bn", nullable = false, length = 80)
    private String headTitleBn = "প্রধান শিক্ষক / অধ্যক্ষ";

    @Column(name = "head_title_en", nullable = false, length = 80)
    private String headTitleEn = "Principal / Headmaster";

    /** CUS-02: অ্যাপের থিম রঙ (#RRGGBB); খালি হলে সিস্টেমের ডিফল্ট রঙ। */
    @Column(length = 7)
    private String themeColor;

    @Column(name = "logo_path", length = 255)
    private String logoPath;

    @Column(name = "watermark_path", length = 255)
    private String watermarkPath;

    @Column(name = "signature_path", length = 255)
    private String signaturePath;

    @Column(name = "seal_path", length = 255)
    private String sealPath;

    @Column(name = "is_default", nullable = false)
    private boolean defaultInstitution = false;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;
}
