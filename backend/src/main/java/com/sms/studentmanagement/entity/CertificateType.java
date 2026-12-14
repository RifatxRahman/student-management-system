package com.sms.studentmanagement.entity;

public enum CertificateType {
    TESTIMONIAL("প্রশংসাপত্র", "TM"),
    TRANSFER_CERTIFICATE("ছাড়পত্র (TC)", "TC"),
    BONAFIDE_CERTIFICATE("প্রত্যয়নপত্র (Bonafide)", "BF");

    private final String banglaLabel;
    private final String serialPrefix;

    CertificateType(String banglaLabel, String serialPrefix) {
        this.banglaLabel = banglaLabel;
        this.serialPrefix = serialPrefix;
    }

    public String getBanglaLabel() {
        return banglaLabel;
    }

    public String getSerialPrefix() {
        return serialPrefix;
    }

    public DocumentType toDocumentType() {
        return switch (this) {
            case TESTIMONIAL -> DocumentType.TESTIMONIAL;
            case TRANSFER_CERTIFICATE -> DocumentType.TRANSFER_CERTIFICATE;
            case BONAFIDE_CERTIFICATE -> DocumentType.BONAFIDE_CERTIFICATE;
        };
    }
}
