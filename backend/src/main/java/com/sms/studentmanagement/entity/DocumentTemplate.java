package com.sms.studentmanagement.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "document_templates")
@Getter
@Setter
@NoArgsConstructor
public class DocumentTemplate extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "institution_id", nullable = false)
    private Institution institution;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "doc_type", nullable = false, length = 40)
    private DocumentType docType;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "preset_key", nullable = false, length = 50)
    private String presetKey = "CUSTOM";

    @Column(name = "is_default", nullable = false)
    private boolean defaultTemplate = false;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "config_json", nullable = false, columnDefinition = "LONGTEXT")
    private String configJson;
}
