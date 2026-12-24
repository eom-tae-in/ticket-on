package com.ticketon.domain.organizer;

/** 비사업자 주최자의 정보를 관객에게 줄 수 있는 근거(docs/01 "판매자 정보"). 이것 말고는 주지 않는다. */
public enum InformationProvisionGround {

    /** 분쟁조정기구나 법원이 요청했다. */
    OFFICIAL_REQUEST("분쟁조정기구·법원의 요청"),

    /** 주최자가 동의했다. */
    ORGANIZER_CONSENT("주최자 동의");

    private final String label;

    InformationProvisionGround(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
